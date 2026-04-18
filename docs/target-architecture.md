# Target Architecture

`JTraxx3` uses a domain-first architecture under `com.guitarbill.jtraxx3.*`.

## Package Layout

- `com.guitarbill.jtraxx3.app`
  - bootstrap, menus, lifecycle, and top-level composition
- `com.guitarbill.jtraxx3.ui`
  - windows, dialogs, toolbars, panels, and future presentation adapters
- `com.guitarbill.jtraxx3.editor`
  - document state, edit modes, selections, commands, undo, and clipboard logic
- `com.guitarbill.jtraxx3.domain.track`
  - track, terrain, texture, model, box, ground box, course, truck, sound,
    animated texture, and palette concepts
- `com.guitarbill.jtraxx3.io.txx`
  - Traxx working-file format support
- `com.guitarbill.jtraxx3.io.pod`
  - POD container read/write
- `com.guitarbill.jtraxx3.io.mtm`
  - SIT, LVL, TEX, TTY, ANI, and MTM-specific structures
- `com.guitarbill.jtraxx3.assets`
  - asset lookup, validation, and path resolution
- `com.guitarbill.jtraxx3.render.api`
  - stable renderer contracts and scene abstractions
- `com.guitarbill.jtraxx3.render.software`
  - pure Java software rendering backend
- `com.guitarbill.jtraxx3.math`
  - fixed-point, vector, matrix, clipping, and geometry helpers
- `com.guitarbill.jtraxx3.prefs`
  - portable preferences replacing Win32 registry storage

## Architectural Rules

1. `domain.track` must not depend on UI classes.
2. `io.*` may depend on `domain.track`, but not on `ui`.
3. `render.api` defines contracts consumed by `editor` and implemented by
   `render.software`.
4. `render.software` may depend on `math`, `render.api`, and `domain.track`.
5. `ui` should talk to `editor` services, not directly to file parsers.
6. preferences must be portable and file or platform neutral.

## Migration Sequence

1. establish domain and file-format parity
2. stand up pure Java render contracts and the software renderer
3. move editor workflows into Java services
4. rebuild the desktop UI on top of those services
