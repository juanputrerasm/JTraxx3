# Legacy Seams

This document freezes the major migration seams in the native Traxx codebase so
future work can move subsystem by subsystem instead of translating MFC classes
directly.

## 1. Native Shell

The Windows application shell is centered on:

- `Traxx.cpp`
- `Traxx.h`
- `TraxxFrame.cpp`
- `TraxxFrame.h`
- `StdAfx.h`
- `Traxx.rc`
- the many `*Dlg.cpp` and `*Dlg.h` files

Responsibilities in this seam:

- MFC app bootstrap and doc/view wiring
- menus, toolbars, dialog bars, and modeless windows
- Win32 registry persistence
- file dialogs, shell actions, timers, clipboard, and resources

This seam does not migrate directly. It is replaced by Java desktop UI and
portable preferences.

## 2. Document And Editor Orchestration

The editor state boundary is centered on:

- `TraxxDoc.cpp`
- `TraxxDoc.h`
- `TraxxView.cpp`
- `TraxxView.h`
- `TraxxViewDisplay.cpp`
- `TraxxViewEdit.cpp`
- `TraxxViewInteract.cpp`
- `TraxxViewUndo.cpp`

Responsibilities in this seam:

- active track document lifecycle
- edit mode state
- viewport interaction and overlays
- undo buffers
- rendering orchestration
- asset-loading coordination

This seam becomes the Java editor/application layer.

## 3. Track Domain And File Formats

The portable domain seam is already mostly isolated in the sibling `TrackPOD`
project and shared headers:

- `..\\TrackPOD\\TrackPOD*.cpp`
- `..\\Include\\TrackPOD*.h`
- `TrackPOD.h` mirrored in the app tree

Key domain types:

- track container
- terrain
- textures and palettes
- models
- boxes and ground boxes
- course segments
- trucks
- sounds
- animated textures

Responsibilities in this seam:

- POD read/write
- Traxx binary read/write
- SIT/LVL/TEX/TTY/ANI parsing
- asset naming and reference integrity
- track semantics and defaults

This seam is the primary source for Java domain and I/O packages.

## 4. Custom Rendering, Math, And Imaging

The binary-only rendering seam is exposed through these headers:

- `..\\Include\\TrigEngine.h`
- `..\\Include\\TexturePolyobj.h`
- `..\\Include\\TextureDatabase.h`
- `..\\Include\\Bitmap256.h`

Responsibilities in this seam:

- camera and transform math
- polygon preparation and depth ordering
- palette-aware texture lookup
- software rasterization
- 8-bit bitmap buffer handling

This seam must be reimplemented in pure Java. The existing binaries are useful
only as behavioral references.

## Migration Rule

The first implementation work in `JTraxx3` should preserve the seam boundaries:

- Java UI replaces the native shell
- Java editor code replaces document/view orchestration
- Java domain and I/O replace `TrackPOD`
- Java software rendering replaces the legacy render libraries
