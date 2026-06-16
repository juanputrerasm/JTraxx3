# JTraxx Track-Load Memory & Performance Measurement Manual

This manual is the source of truth for diagnosing the "first track loads in
seconds, second track loads slowly" symptom in `JTraxxApplication` /
`JTraxxMainWindow`. The goal is to **collect evidence before changing any
code**, so optimization work in `docs/missing-features-restoration-plan.md` and
the Tier 1/Tier 2 plan in chat is targeted instead of speculative.

It assumes macOS with the JDK already on `PATH` (verified: Java 26 HotSpot,
`jcmd`, `jmap`, `jstat` present). All commands work the same on a JDK 17
runtime if you point `JAVA_HOME` at it.

You only need three things to be useful:

1. A reproducible "open track A then track B" scenario.
2. One JVM run with detailed GC logging.
3. One JVM run with Java Flight Recorder (JFR) capturing allocation and
   method-time samples while you do the scenario.

Everything else (heap dumps, `jstat`, heap-cap A/B) is for confirming
hypotheses after you've looked at the JFR/GC output.

---

## 0. Decide once: which two tracks are the experiment

Pick a fixed pair you can re-load reliably. Record:

- File A path, size, family (MTM1 / MTM2 / Hellbender / CPR / TXX).
- File B path, size, family.
- Window size when the experiment runs (the viewport size influences first
  render cost).

Throughout this manual we will call them `TRACK_A` and `TRACK_B`. Always open
A first, then B, in the same JVM session, with the same window size, otherwise
results are not comparable.

```bash
export TRACK_A="/absolute/path/to/first.pod"
export TRACK_B="/absolute/path/to/second.pod"
```

> If A or B requires picking a sub-track inside a multi-SIT POD, always pick
> the same index. The picker dialog itself is part of what we're measuring.

---

## 1. Build a measurement-friendly jar

We want a jar that has the application code but no extra instrumentation, so
results match what users see.

```bash
cd /Users/juanpabloutreras/dev/JTraxx3
mvn -DskipTests package
ls -la target/jtraxx-*.jar
```

The runnable jar is `target/jtraxx-0.7.0.jar` (version may differ; adjust
below). Use the same jar for every measurement run in this section.

Create a working directory for measurement artifacts. Do **not** commit it.

```bash
mkdir -p measurements
cd measurements
```

---

## 2. The reproduction protocol

Use this exact protocol for every run. Same machine state, same wall-clock
gaps, same window size, no other heavy apps competing for memory.

1. Close other heavy apps (browsers, IDEs, video calls).
2. Cold-start: kill any leftover `java` process from previous runs:
   `pkill -f jtraxx-0.7.0.jar` (safe; only matches our jar).
3. Launch JTraxx with the run command appropriate for the current
   measurement section.
4. Wait until the main window paints "Open a POD, TXX, or SIT file to begin."
   and is idle for ~3 seconds.
5. Open `TRACK_A`. Wait until the status bar says "Loaded …" and the viewport
   is fully painted.
6. Idle ~5 seconds.
7. Open `TRACK_B`. Wait until the status bar says "Loaded …" and the viewport
   is fully painted.
8. Idle ~5 seconds.
9. Quit the app from the menu (`File → Exit`) so finalizers and the JVM exit
   path run cleanly.

This produces two distinct load events bracketed by stable idle periods, which
is what makes the GC log and JFR easy to read.

---

## 3. Run 1 — GC + safepoint log (always do this first)

This is the highest-signal, lowest-effort run. You almost always learn enough
here to skip the others.

### 3.1 Launch

```bash
java \
  -Xms256m -Xmx2g \
  '-Xlog:gc*,gc+heap=debug,safepoint:file=measurements/gc-default.log:time,uptime,level,tags:filecount=4,filesize=20m' \
  -XX:+UnlockDiagnosticVMOptions \
  -XX:+PrintFlagsFinal \
  -jar target/jtraxx-0.7.0.jar 2> measurements/jvm-flags.log
```

> **zsh note:** the single quotes around `-Xlog:gc*,…` are required. zsh
> treats unquoted `*` as a filename glob and expands it before the JVM sees
> the argument, producing the error `zsh: no matches found`. Single quotes
> suppress all shell expansion and pass the flag verbatim to the JVM.

Notes:

- `-Xms256m -Xmx2g` is deliberate. Java 26 picks a default heap of ~25% of
  RAM, which on a 16 GB Mac is ~4 GB. We want a deterministic 2 GB ceiling so
  GC pressure is reproducible across machines and so we can later re-run with
  `-Xmx4g` to test the GC hypothesis.
- `-Xlog:gc*,gc+heap=debug,safepoint:file=…` writes a structured GC log that
  records every collection, heap region change, and safepoint stall.
- `-XX:+PrintFlagsFinal` lets us read the effective heap and GC selection in
  `jvm-flags.log` later.
- `2> measurements/jvm-flags.log` captures the flag dump without polluting
  the GC log.

Run the protocol from §2.

### 3.2 What to look at in the GC log

Open `measurements/gc-default.log` in any editor. Search for these patterns:

- `GC(<n>) Pause Young (Concurrent Start)` and
  `GC(<n>) Pause Full (System.gc())` blocks. Note the wall-clock timestamp,
  duration (`xx.xxx ms`), heap before/after.
- The total time spent in pauses **between TRACK_A finishing and TRACK_B
  finishing**. This is the "GC tax" of the second load.
- Any `Pause Full` event during the second load. A Full GC during loading
  almost certainly means the heap couldn't keep up with allocation churn.
- Heap-after-GC values during the second load: if they keep climbing across
  consecutive young pauses, retention from the first track is leaking forward.

Quick aggregation:

```bash
grep -E "Pause (Young|Full)" measurements/gc-default.log | wc -l
awk '/Pause (Young|Full)/ { s += 1 } END { print s, "pauses" }' measurements/gc-default.log
grep "Pause Full" measurements/gc-default.log
```

### 3.3 Decision rule after Run 1

- **If second load has many more pauses or any `Pause Full`** → primary cause
  is allocator pressure / GC. Skip ahead to §6 (heap-cap A/B test) before
  doing anything else.
- **If pause counts and durations are similar across both loads** → cause is
  algorithmic, not GC. Move on to §4 (JFR profile).

---

## 4. Run 2 — JFR allocation and CPU profile

JDK 17+ ships JFR for free. We capture a profile that covers the whole
session, then slice it by load event in JDK Mission Control (JMC). If you
don't have JMC installed yet, see §4.4.

### 4.1 Launch

```bash
java \
  -Xms256m -Xmx2g \
  -XX:StartFlightRecording=filename=measurements/jtraxx.jfr,settings=profile,duration=180s,disk=true,maxsize=512m \
  '-Xlog:gc*:file=measurements/gc-jfr.log:time,uptime,level,tags:filecount=2,filesize=20m' \
  -jar target/jtraxx-0.7.0.jar
```

Use `settings=profile` (not `default`). The `profile` template raises method
sampling to 10 ms, captures every allocation site, every monitor contention
event, and every GC. `disk=true` plus `maxsize=512m` means the recording is
streamed to disk so it cannot grow unbounded.

Run the protocol from §2. The 180 s duration is enough for an open-A,
open-B, idle session. If you need more time, increase `duration=`.

When you exit the app, JFR finalizes `measurements/jtraxx.jfr` automatically.

### 4.2 Tag the load events

Knowing which JFR samples belong to "load A" vs "load B" matters. The cheap
way: while the run is going, in another terminal, watch the wall clock:

```bash
date '+%H:%M:%S' ; echo "about to open TRACK_A"
# … click File → Open A …
date '+%H:%M:%S' ; echo "TRACK_A reported loaded"
# wait 5 s
date '+%H:%M:%S' ; echo "about to open TRACK_B"
# … click File → Open B …
date '+%H:%M:%S' ; echo "TRACK_B reported loaded"
```

JFR timestamps are absolute, so these markers let you scope a JMC view to
"only events between 21:43:11 and 21:43:24". Save the timestamps next to the
.jfr file, e.g. `measurements/events.txt`.

### 4.3 Sanity-check the recording without JMC

If you only need a quick look:

```bash
java -XX:+UnlockDiagnosticVMOptions \
     -XX:StartFlightRecording=disk=false,duration=0s \
     -version  # forces JFR engine to load, then exits
```

Then dump a textual summary of the recorded file using the JDK's built-in
`jfr` command — Java 17+ ships it, but if your `which jfr` says "not found"
fall back to `jcmd`:

```bash
# Preferred, if jfr is on PATH:
jfr summary measurements/jtraxx.jfr | head -n 80
jfr print --events jdk.GarbageCollection,jdk.GCPhasePause measurements/jtraxx.jfr | head -n 200
jfr print --events jdk.ObjectAllocationInNewTLAB,jdk.ObjectAllocationOutsideTLAB measurements/jtraxx.jfr | head -n 200

# If jfr is not on PATH, locate it inside the JDK:
"$JAVA_HOME/bin/jfr" summary measurements/jtraxx.jfr | head -n 80
```

What you're looking for:

- Top allocator stacks. Expect to see frames from
  `com.mtm2.jtraxx.io.pod.PodArchive.getEntryBytes`,
  `com.mtm2.jtraxx.io.txx.LegacyBinaryReader.<init>`,
  `com.mtm2.jtraxx.domain.track.TexturePaletteRemapper.remapTexturePixelsToTrackPalette`,
  `com.mtm2.jtraxx.render.software.SoftwareTextureSampler.cacheTextureArgb`.
- Whether the worst allocator is the same in load A and load B. If load B's
  hot allocator is `cacheTextureArgb` but load A's is the model decoder, the
  texture cache rebuild is dominating second loads — exactly the asymmetry we
  hypothesized.
- Method-sample CPU hotspots during the post-load `rerender`. Expect
  `SoftwareRasterizer.rasterizeTexturedTriangle`,
  `SoftwareTerrainRenderer.renderTopDown`,
  `JTraxxMainWindow.createMiniMapFrame`.

### 4.4 (Optional) Open the recording in JMC

JDK Mission Control gives flame graphs and timeline views, which are far
easier than `jfr print`.

- Download the latest JMC build from
  <https://jdk.java.net/jmc/> (Adoptium also ships builds). Drop the
  `JDK Mission Control.app` into `/Applications/`.
- Open `measurements/jtraxx.jfr`.
- Look at: **Memory → Allocations** (group by stack), **Java Application →
  Method Profiling** (top time-consuming stacks), **GC → Garbage Collections**
  (per-event durations on the timeline). Slice by the timestamps from
  §4.2 to compare load A vs load B.

---

## 5. Run 3 — heap-dump diff (do this only if §3 or §4 hint at retention)

This run answers: "after track B is loaded, is anything from track A still on
the heap?"

### 5.1 Launch

```bash
java \
  -Xms256m -Xmx2g \
  -XX:+HeapDumpOnOutOfMemoryError \
  -XX:HeapDumpPath=measurements/ \
  -jar target/jtraxx-0.7.0.jar
```

In a second terminal find the PID:

```bash
jcmd | grep jtraxx
# example output:
# 47812 target/jtraxx-0.7.0.jar
PID=47812
```

### 5.2 Take three dumps

Follow the protocol from §2 with these inserted dumps:

1. After "main window idle" (step 4):
   `jcmd $PID GC.heap_dump -all=true measurements/heap-0-baseline.hprof`
2. After "TRACK_A reported loaded" idle (step 6):
   `jcmd $PID GC.heap_dump -all=true measurements/heap-1-after-A.hprof`
3. After "TRACK_B reported loaded" idle (step 8):
   `jcmd $PID GC.heap_dump -all=true measurements/heap-2-after-B.hprof`

`-all=true` triggers a full GC before the dump, so what you see is what's
actually retained — not floating garbage. Each dump pauses the JVM for as
long as the GC takes. Expect a few hundred ms to a few seconds.

### 5.3 Inspect the dumps

Two acceptable tools:

- **VisualVM** (download from <https://visualvm.github.io/>; on macOS, drop
  `VisualVM.app` into `/Applications/`). Open all three .hprof files. For
  each, run **Find … by class name** for `TrackDocument`. After loading B,
  there must be exactly one `TrackDocument` reachable, and the retained size
  of that single instance should be roughly the size of B's data, not A+B.
- **Eclipse Memory Analyzer (MAT)** if you prefer histograms and dominator
  trees: <https://eclipse.dev/mat/>. Use **Histogram → group by class →
  retained size**. Look at top entries: `byte[]`, `int[]`, `TrackTexture`,
  `TrackModel`. The total retained `byte[]` after B should not include the
  POD bytes of A. If it does, something pinned the old `OpenedTrackPod` /
  `PodArchive`.

### 5.4 Diff signal

Concrete things that mean we have a leak forward into the second load:

- Two live `TrackDocument` instances after step 3.
- Two live `PodArchive` instances after step 3.
- A long `byte[]` in `OpenedTrackPod` that has the size of `TRACK_A` after
  step 3.
- Cached `int[]` arrays in `SoftwareTextureSampler.textureArgbByTexture`
  whose `TrackTexture` keys belong to A.

Any of those puts retention back on the optimization list, ahead of
algorithmic work.

---

## 6. Run 4 — heap-cap A/B test (the GC hypothesis sanity check)

Re-run the same protocol with a much larger heap. If the second-load
slowness disappears, the dominant cause is GC pressure and Tier 1
allocation-reduction work in the optimization plan should pay off
disproportionately.

```bash
# Same protocol as §2, but with 4 GB heap and parallel GC noise reduced.
java \
  -Xms4g -Xmx4g \
  -XX:+UseG1GC \
  '-Xlog:gc*:file=measurements/gc-4g.log:time,uptime,level,tags:filecount=2,filesize=20m' \
  -jar target/jtraxx-0.7.0.jar
```

Compare:

- Wall-clock time from "click Open B" to "Loaded TRACK_B" between the 2 GB
  run (§3) and the 4 GB run (this section). Use the timestamps you wrote to
  `measurements/events.txt`.
- Pause count and total pause time in `gc-4g.log` vs `gc-default.log`.

Expected outcomes:

- **4 GB run is significantly faster on the second load and has near-zero
  Full GCs** → GC pressure dominates. Prioritize Tier 1 allocator hygiene.
- **4 GB run is the same speed** → algorithmic cost dominates. Prioritize
  Tier 1 indexing/dedup and Tier 2 render changes.

---

## 7. Optional — `jstat` live monitor

Useful if you want a real-time view of heap and GC during the run. Open this
in a third terminal **after** launching JTraxx with the GC log flags from §3:

```bash
PID=$(jcmd | awk '/jtraxx/ {print $1; exit}')
jstat -gcutil $PID 1000
```

Columns to watch as you do the protocol:

- `S0`/`S1` survivor utilisation (%).
- `E` Eden utilisation. Repeated 0→100→0 sweeps during a load are normal.
- `O` Old gen utilisation. If `O` jumps each time you open a track and
  doesn't come back down, that's promotion of long-lived state — often the
  texture caches. Confirm with §5.
- `YGC`, `YGCT`, `FGC`, `FGCT` counters. The deltas during second load tell
  you exactly how much GC time the second load paid.

`Ctrl+C` to stop. There is no instrumentation cost on the running JVM.

---

## 8. Where to put the artifacts

Keep everything per-experiment in a dated folder so you can compare runs
across days:

```
measurements/
  2026-05-18-1/
    notes.md             # which TRACK_A, TRACK_B, window size, machine state
    gc-default.log       # §3
    jvm-flags.log
    jtraxx.jfr           # §4
    events.txt           # §4.2 timestamps
    heap-0-baseline.hprof
    heap-1-after-A.hprof
    heap-2-after-B.hprof
    gc-4g.log            # §6
```

These files can be large (hundreds of MB for `.hprof`). They are **not**
committed; the existing `.gitignore` already excludes `measurements/` if you
add a top-level entry, otherwise add one:

```
measurements/
*.hprof
*.jfr
```

---

## 9. Reading list — what each artifact answers

| Question                                                       | Artifact            | Where in the file                         |
| -------------------------------------------------------------- | ------------------- | ----------------------------------------- |
| Did the second load do more GC work than the first?            | `gc-default.log`    | `Pause Young/Full` lines per timestamp     |
| Was there a Full GC during the second load?                    | `gc-default.log`    | search `Pause Full`                       |
| Which call sites allocate the most during the second load?    | `jtraxx.jfr` (JMC)  | Memory → Allocations, sliced by timestamp |
| Which methods burn the most CPU during navigation?             | `jtraxx.jfr` (JMC)  | Method Profiling                          |
| Is `TrackDocument` from A still alive after loading B?         | `heap-2-after-B.hprof` | Class histogram filter `TrackDocument` |
| Is the asymmetry GC-driven or algorithmic?                     | §6 A/B comparison   | Wall-clock + `Pause` counts                |

---

## 10. After measurements: what to do next

Use the rule below to pick the next code change. Do **not** start changing
code until at least §3 and §4 are complete.

- §3 says many GC pauses on second load **and** §6 says 4 GB run is fast →
  Implement Tier 1 #1 (`PodArchive` indexing), #2 (model-texture dedup),
  #3 (palette remap memoization), #4 (drop `LegacyBinaryReader.clone`),
  #5 (no `copyOfRange` for read-only entry access).
- §3 GC pauses are similar both loads **and** §4 hot allocator is
  `cacheTextureArgb` →
  Implement Tier 2 #9 (per-document render maps), #10 (texture id array),
  and the on-load decision to pre-build the renderer cache *before*
  `applyLoadedTrack` returns.
- §5 finds A still alive after B → fix retention first (typically a stale
  reference inside `RenderViewportPanel`, scene browser model, or
  `SoftwareTextureSampler`); rerun §3 to confirm.
- §4 method profile dominates rendering, not loading → skip Tier 1 #6/#7
  and go straight to Tier 2 #11 (reusable buffers), #14 (off-EDT render),
  #15 (half-space rasterizer), #16 (skip alpha blend on opaque).

When in doubt, do §3 + §6 first. They give you a yes/no answer in under
ten minutes total.
