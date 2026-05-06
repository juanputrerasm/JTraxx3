# Target Architecture

`JTraxx` uses a domain-first architecture under `com.mtm2.jtraxx.*`.

## Package Layout

- `com.mtm2.jtraxx.app`
  - bootstrap, lifecycle, CLI entry points, track-import registry, and UI-facing file services
- `com.mtm2.jtraxx.ui`
  - Swing presentation root, split by role:
    - `ui.window` for the desktop shell
    - `ui.dialog` for one-dialog-per-file classes
    - `ui.panel` for reusable Swing panels and image helpers
    - `ui.action` for menu, toolbar, keyboard, and context-menu action groups
    - `ui.controller` for future UI-to-editor coordinators
- `com.mtm2.jtraxx.editor`
  - document state, edit modes, selections, commands, undo, clipboard logic, and Swing-free edit services
    (including `TexturePaintService` for shared encoded-texture bits and terrain CLR paint/transform,
    `TerrainEditService` / `TerrainBrushTool` for height-brush math, and related ground-box/course helpers)
- `com.mtm2.jtraxx.domain.track`
  - track aggregate plus top-level terrain, texture, model, box, ground box, course,
    truck, sound, animated texture, palette, arena, tunnel-link, and palette-remapping concepts
- `com.mtm2.jtraxx.io.txx`
  - Traxx working-file format support
- `com.mtm2.jtraxx.io.pod`
  - POD archive container read/write/list/resolve only
- `com.mtm2.jtraxx.io.podtrack`
  - TRI POD track orchestration: MTM-family vs TV-family routing, track selection/catalog parsing,
    embedded Traxx-in-SIT loading, TV-family LVL loading, and cross-resource loading
- `com.mtm2.jtraxx.io.bin`
  - TRI {@code .BIN} model decoding (shared across MTM- and TV-family titles)
- `com.mtm2.jtraxx.io.def`
  - TRI {@code .DEF} object placement (TV-family titles)
- `com.mtm2.jtraxx.io.sit`
  - TrackEd SIT loading, origin detection, and POD-embedded SIT metadata parsing
- `com.mtm2.jtraxx.io.lvl`, `io.raw`, `io.tex`, `io.tty`, `io.trk`, `io.txp`
  - dedicated homes for each remaining legacy file family
- `com.mtm2.jtraxx.render.api`
  - stable renderer contracts and scene abstractions
- `com.mtm2.jtraxx.render.software`
  - pure Java software rendering backend; keep renderer orchestration separate from
    package-private helpers for color math, texture sampling/cache, rasterization, scene drawing,
    top-down cache stamp, perspective backdrop fill, and world grid lines (`SoftwareMapFrameSetup` and peers)
- `com.mtm2.jtraxx.prefs`
  - portable preferences replacing Win32 registry storage

Completed modularization checkpoints:

- domain track data classes have been extracted from `TrackDocument` into top-level domain types
- `TexturePaletteRemapper` lives in `domain.track`
- `SitTrackOriginDetector` lives in `io.sit`
- POD track semantics (`PodTrackLoader`, `PodTrackExporter`, track choice cataloging,
  embedded TXX-in-SIT loading, TV-family POD loading, and `TvFamilyPodOriginDetector`) live in `io.podtrack`
- TRI legacy file-family loaders (`TriDefLoader`, LVL/RAW/TEX/TTY/TRK/TXP, etc.) live in `io.bin`, `io.def`, `io.lvl`,
  `io.raw`, `io.tex`, `io.trk`, and `io.tty`
- synthetic regression tests cover terrain blobs, palette remapping, SIT origin detection,
  tunnel parser behavior, POD track choice parsing, minimal TXX round trips (including a terrain texture slot),
  POD archive write/read round-trip, TXP pattern file round-trip, and TRK-in-POD smoke (`RaceTrackLayerLoader` with zero surfaces)
- `JTraxxMainWindow` uses app/editor services for file operations, terrain height brushes, and terrain texture (CLR)
  paint/transform/copy/paste instead of embedding that logic or calling file-family writers/loaders directly
- `GroundBoxEditService` defers encoded-texture bit rules to `TexturePaintService` so terrain and ground-box tools share one implementation
- `SoftwareMapRenderer` delegates color math, texture palette/cache/sampling, terrain color sampling,
  top-down and perspective terrain drawing/cache state, model/backdrop/object drawing, race/course/truck/box
  overlays, ground-box drawing/fill, primitive rasterization, shared render geometry, and frame stamp/backdrop/grid
  setup to package-private renderer helpers
- JUnit architecture tests enforce the key package-boundary rules

Remaining work: `JTraxxMainWindow` is still the main Swing shell and can shed more orchestration into `app` / `editor`
or a future thin `ui.controller` as workflows are grouped; extend synthetic tests across the rest of `io.*`
(bin/def/raw/tex/tty with fixtures where needed); add POD-bytes or loader helpers in `io.pod` / `io.podtrack` only when
the same pattern appears at multiple call sites.

## Architectural Rules

1. `domain.track` must not depend on UI classes.
2. `io.*` may depend on `domain.track`, but not on `ui`.
3. `render.api` defines contracts consumed by `editor` and implemented by
   `render.software`.
4. `render.software` may depend on `render.api` and `domain.track` (and future shared `math` if split out).
5. `ui` should talk to `editor` services for edits and `app` services for loading, saving, export,
   and extraction, not directly to file parsers or file-family writers.
6. preferences must be portable and file or platform neutral.
7. `io.pod` should stay archive-focused; track semantics belong in `io.podtrack` or the file-family packages.
8. Keep architecture tests in sync with these rules whenever package boundaries move.

## Migration Sequence

1. continue file-format parity tests for each dedicated `io.*` package (pod, txp, trk, and TXX texture round-trip started; extend to bin/def/raw/tex/tty and richer TRK/TXX cases as needed)
2. move remaining desktop workflows into `app` and `editor` services (terrain CLR and height brushes are in `editor`; keep peeling menu-sized workflows)
3. shrink `JTraxxMainWindow` further toward Swing orchestration only (optional `ui.controller` when a coordinator measurably simplifies the shell)
4. continue small POD/renderer orchestration extractions when they reveal isolated helpers (renderer stamp/backdrop/grid extracted; prefer tests over new POD abstractions until duplication appears)
5. expand synthetic regression coverage before large behavior-sensitive extractions
