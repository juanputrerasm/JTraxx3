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
- `com.mtm2.jtraxx.domain.track`
  - track aggregate plus top-level terrain, texture, model, box, ground box, course,
    truck, sound, animated texture, palette, arena, tunnel-link, and palette-remapping concepts
- `com.mtm2.jtraxx.io.txx`
  - Traxx working-file format support
- `com.mtm2.jtraxx.io.pod`
  - POD archive container read/write/list/resolve only
- `com.mtm2.jtraxx.io.podtrack`
  - POD track orchestration, track selection/catalog parsing, embedded Traxx-in-SIT loading,
    Terminal-Reality POD track loading, and cross-resource loading
- `com.mtm2.jtraxx.io.bin`
  - Terminal-Reality BIN model decoding
- `com.mtm2.jtraxx.io.def`
  - Terminal-Reality DEF object placement loading
- `com.mtm2.jtraxx.io.sit`
  - TrackEd SIT loading, origin detection, and POD-embedded SIT metadata parsing
- `com.mtm2.jtraxx.io.lvl`, `io.raw`, `io.tex`, `io.tty`, `io.trk`, `io.txp`
  - dedicated homes for each remaining legacy file family
- `com.mtm2.jtraxx.render.api`
  - stable renderer contracts and scene abstractions
- `com.mtm2.jtraxx.render.software`
  - pure Java software rendering backend; keep renderer orchestration separate from
    package-private helpers for color math, texture sampling/cache, rasterization, and scene drawing
- `com.mtm2.jtraxx.prefs`
  - portable preferences replacing Win32 registry storage

Completed modularization checkpoints:

- domain track data classes have been extracted from `TrackDocument` into top-level domain types
- `TexturePaletteRemapper` lives in `domain.track`
- `SitTrackOriginDetector` lives in `io.sit`
- POD track semantics (`PodTrackLoader`, `PodTrackExporter`, track choice cataloging,
  embedded TXX-in-SIT loading, Terminal-Reality POD loading, and flight POD origin detection)
  live in `io.podtrack`
- Terminal-Reality file-family loaders live in `io.bin`, `io.def`, `io.lvl`, `io.raw`, `io.tex`, `io.trk`, and `io.tty`
- synthetic regression tests cover terrain blobs, palette remapping, SIT origin detection,
  tunnel parser behavior, POD track choice parsing, and minimal TXX round trips
- `JTraxxMainWindow` uses app/editor services for file operations and edit helpers instead of direct file-family writers/loaders
- `SoftwareMapRenderer` delegates color math, texture palette/cache/sampling, terrain color sampling,
  top-down and perspective terrain drawing/cache state, model/backdrop/object drawing, race/course/truck/box
  overlays, ground-box drawing/fill, primitive rasterization, and shared render geometry to package-private renderer helpers
- JUnit architecture tests enforce the key package-boundary rules

The largest remaining extraction targets are `JTraxxMainWindow`, synthetic file-format regression
coverage, and any residual POD/renderer orchestration that can still move behind package-private
helpers without changing behavior.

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

1. continue file-format parity tests for each dedicated `io.*` package
2. move remaining desktop workflows into `app` and `editor` services
3. shrink `JTraxxMainWindow` toward Swing orchestration only
4. continue small POD/renderer orchestration extractions when they reveal isolated helpers
5. expand synthetic regression coverage before large behavior-sensitive extractions
