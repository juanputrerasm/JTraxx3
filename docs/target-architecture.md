# Target Architecture

`JTraxx` uses a domain-first architecture under `com.mtm2.jtraxx.*`.

## Package Layout

- `com.mtm2.jtraxx.app`
  - bootstrap, menus, lifecycle, and top-level composition
- `com.mtm2.jtraxx.ui`
  - windows, dialogs, toolbars, panels, and future presentation adapters
- `com.mtm2.jtraxx.editor`
  - document state, edit modes, selections, commands, undo, and clipboard logic
- `com.mtm2.jtraxx.domain.track`
  - track, terrain, texture, model, box, ground box, course, truck, sound,
    animated texture, and palette concepts
- `com.mtm2.jtraxx.io.txx`
  - Traxx working-file format support
- `com.mtm2.jtraxx.io.pod`
  - POD container read/write
- `com.mtm2.jtraxx.render.api`
  - stable renderer contracts and scene abstractions
- `com.mtm2.jtraxx.render.software`
  - pure Java software rendering backend
- `com.mtm2.jtraxx.prefs`
  - portable preferences replacing Win32 registry storage

Additional `io.*` or `math` subpackages may be introduced as migration work expands.

## Architectural Rules

1. `domain.track` must not depend on UI classes.
2. `io.*` may depend on `domain.track`, but not on `ui`.
3. `render.api` defines contracts consumed by `editor` and implemented by
   `render.software`.
4. `render.software` may depend on `render.api` and `domain.track` (and future shared `math` if split out).
5. `ui` should talk to `editor` services, not directly to file parsers.
6. preferences must be portable and file or platform neutral.

## Migration Sequence

1. establish domain and file-format parity
2. stand up pure Java render contracts and the software renderer
3. move editor workflows into Java services
4. rebuild the desktop UI on top of those services
