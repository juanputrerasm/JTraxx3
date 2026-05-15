# Missing Features Restoration Plan

This plan is written so another agent can resume the JTraxx3 migration without
needing the full conversation history. Treat the original C++ Traxx sources in
the repository root as the behavior reference, especially `TraxxView*.cpp`,
`TraxxTexturesDlg.cpp`, `TraxxPatternsDlg.cpp`, `TraxxComponentsDlg.cpp`,
`TrackPOD*.h`, and the option dialogs.

## Working Rules

1. Preserve the package boundaries in `docs/target-architecture.md`.
2. Prefer small vertical slices that compile and can be smoke-tested.
3. Keep file-format code in `io.*`, mutable editing state in `editor`, and Swing
   details in `ui`.
4. Every restored feature should name its C++ reference files in comments or docs
   when behavior is non-obvious.
5. Add smoke commands or manual test notes to this document as features land.

## Phase 1: Persistence and Asset Paths

- Store preferences in a portable JSON file.
  - Location: `%APPDATA%/JTraxx/preferences.json` on Windows, otherwise
    `~/.jtraxx/preferences.json`.
  - Data: ART, MODELS, POD, SIT, sound folders plus view/navigation defaults.
  - Wire the Preferences dialog to load at startup, save on Apply/OK, and use the
    saved folders as file chooser defaults.
- Use saved ART and MODELS folders when hydrating external assets for TXX files.
- Add a visible status or warning when companion assets are missing.

Current first slice: JSON-backed `ApplicationPreferences` plus UI and TXX loader
integration.

## Phase 2: Extract Models and Art

- Add POD extraction services in `io.pod` that can export selected or all ART and
  MODELS entries.
- Add a Swing command under File or Tools for "Extract Models and Art".
- Confirm extracted RAW/ACT/BIN assets load back into the TXX hydration path.

## Phase 3: Viewers Needed by Editors

- Rebuild the Texture viewer from `TraxxTexturesDlg.cpp`.
  - Load, cut, copy, paste, paste composite, animate, purge.
  - Type selector and grip depth selector.
  - Selection API for texture editor and ground box editor.
  - Current first slice: View > Textures opens a modal viewer for terrain/model
    texture lists with palette preview, load, cut/copy/paste, paste composite,
    animate reference creation, purge empty, and type/grip-depth editing.
- Rebuild the Model viewer from model/component code.
  - Load, cut, complete cut, purge.
  - Preview, vertex count, polygon count, texture transparency flags.
  - Selection API for model/object editor.
  - Current first slice: View > Models opens a modal viewer with wireframe
    preview, load/decode, cut/copy/paste, complete cut, purge empty, and
    vertex/polygon/format counts.
- Rebuild Patterns from `TraxxPatternsDlg.cpp` and `TexturePattern.*`.
  - Load/save pattern sets, labels, selection, and application to terrain.
  - Current first slice: View > Patterns opens a TXP viewer/editor with load,
    save, save-as, label editing, cut/copy/paste, thumbnail preview, autoload
    flag UI, and selection placeholder. Pattern application to terrain remains
    blocked on interactive texture-editor selection.

## Phase 4: Interactive Editors

- Introduce an `editor` command model with undo/redo for terrain, texture, model,
  ground box, and course edits.
- Add picking to the software renderer:
  - terrain cell, terrain texture layer, model box, ground box, course segment.
  - map picked screen point back into world/grid coordinates.
  - Current first slice: the Swing viewport converts mouse clicks into render
    frame coordinates. Top-down clicks map exactly to world/grid cells; 3D
    clicks use camera projection for scene-item selection and a ground-plane ray
    for terrain-cell picking.
- Restore point-and-click insert/select/edit flows:
  - insert models, terrain textures, ground boxes, and courses from the 3D view.
  - inspect and edit properties for selected entities.
  - select texture/model from viewer dialogs and apply to the current tool.
  - Current first slice: clicking in Object/Ground Box modes selects nearby
    boxes, trucks, and ground boxes in the scene inspector. Clicking terrain
    records a picked cell. Edit > Insert Box at Pick and Edit > Insert Ground Box
    at Pick create editable objects at that cell. Textures mode paints clicked
    cells using the toolbar texture index. The original two-click course segment
    prototype has been replaced by the Traxx-style context menu flow below.
  - Current rework: removed menu/toolbar-driven texture paint flow. Texture mode
    now has a Traxx-style Paint side panel with Paint Mode, width, height, and
    selected texture filename. Hovering terrain in Paint Mode draws red
    terrain-following and purple flat area indicators. Right-clicking the 3D
    view opens a texture edit menu with single/area rotate, mirror, copy, paste,
    select, replace, and shortcuts to texture/pattern viewers. Right-clicking in
    Object or Ground Box mode inserts a default object at the closest terrain
    cell. Texture status text now prefers texture filenames and keeps mutable
    numeric indices as metadata only.
  - Current follow-up: Texture mode enables Paint Mode by default. Hover
    indicators now use renderer-consistent perspective math plus terrain-aware
    ray-march picking, so picked cell label and paint footprint align in 3D.
    Red terrain-following and purple flat overlays are both rendered with
    stable draw order (purple under red). The texture viewer now uses a normal
    scrollable track grid (vertical scrollbar), browser double-click add is
    reliable, and browser-added RAW textures are remapped from companion
    `.ACT` palettes into the active track palette so track thumbnails and
    terrain paint colors match runtime rendering. Crosshair graphics were
    removed from 3D view (mouse pointer is authoritative); only the coordinate
    label remains and is controlled from Preferences.
  - Current object/model rework: Object mode right-click now opens a Traxx-style
    context menu instead of immediately inserting. The menu supports Insert,
    Delete, Properties, Copy Object, Paste Object, and Display Models Box.
    Insert creates an empty box at the picked terrain cell; Copy/Paste clones
    boxes and places the clone at the picked cell. View > Models is now a
    compact Traxx-style model box with toolbar commands, list, preview, rotation
    sliders, vertex/polygon counts, and Apply. Applying a model while a box is
    selected assigns that model filename to the box.
  - Current object/model follow-up: placed boxes are the single "Model" concept
    in the Scene side panel; raw model assets are managed only in View > Models.
    Empty boxes display as "Model: Box #N". Object Properties no longer has a
    summary text box. View > Models Load
    adds or updates by model filename instead of overwriting the selected model,
    hydrates referenced model textures into `modelTextures`, and keeps those
    textures out of the terrain texture grid unless explicitly added there.
  - Current object keyboard slice: Object Properties is now a modal Traxx-style
    window opened from the object context menu or Enter. The sidebar properties
    panel has been removed. With a box/ground-box selected in the 3D viewport,
    keyboard edits move, raise/lower, rotate/tilt, resize collider boxes, and
    delete selected boxes/ground boxes using the Traxx key families.
  - Current course editor rework: Course mode right-click opens a Traxx-style
    context menu for inserting/deleting segments, reversing, setting speed
    limits, deleting all segments, and generating courses from Main (course 0).
    All five course slots are always exposed as radio buttons. Insert creates a
    short segment with distinct draggable start/end handles; hover highlights
    start handles red and end handles green, matching the legacy visual cue.
  - Current ground-box rework: Ground Box mode right-click opens a Traxx-style
    menu for insert, delete, rotate, mirror, cut, copy, paste, and Display
    Textures Box. A dedicated Ground Boxes side panel controls Paint Face, Paint
    Sides, Paint Top/Bottom, Paint All Faces, and Top/Bottom heights for the
    selected ground box.
  - Current scene/sidebar rework: Scene is visible only in Course, Objects, and
    Ground Box modes. Selection details are read-only summaries. Focus Selected
    switches to the corresponding editor mode before focusing: Background/Model
    to Objects, Groundbox to Ground Boxes, Truck to Course.
  - Current terrain editor rework: Terrain mode has the eight Traxx tools
    (Raise, Hill, Slope, Mound, Bumps, Smooth, Plane, Single-point direct edit)
    with width, height, altitude, orientation, and curvature controls. Hovering
    terrain displays the yellow projected result grid for multi-point tools;
    Plane previews the applied plane, Bumps/Smooth omit result-height text, and
    Single-point displays only the current pointer height. Clicking with Single
    arms that point for S/X raise/lower using the Altitude amount. The terrain
    context menu supports copy/paste area, raise/lower, and terrain bitmap
    copy/paste; bitmap copy/paste commands also exist in Edit.

## Recent UI/Workflow Follow-ups

- File menu/toolbar parity updates toward Traxx shell behavior:
  - File menu now has disabled `New`, `Open Track...`, `Load recent tracks`,
    `Reload Track`, `Save TXX As...`, and spaced write/export commands.
  - Edit menu now places `Extract Models and Art...` between
    `Track Components...` and `Preferences...` with separators.
  - Toolbar now shows `New` (disabled), `Open`, `Save`, `Components`,
    `Write POD`; `Reload` remains menu-only.
- Preferences persistence now also stores:
  - recent track MRU (max 10 POD/TXX/SIT) in JSON with a File submenu loader,
  - sidebar expand/collapse states for `View` and `Camera`,
  - debounced auto-save snapshots for View/Camera sidebar controls.
- Sidebar order now pins `View` and `Camera` above mode-specific panels. Panel
  headers use the standard side-panel color treatment after the task-specific
  color experiment was reverted. Help > Keyboard Shortcuts opens a generated
  modal shortcut reference.

## Phase 5: File Output and Legacy Import

- Implement SIT reading for "Clone TrackEd track".
  - Current first slice: `.sit` files are accepted by the shared loader and
    File > Open. The loader handles TrackEd text SIT files that reference
    LEVELS and DATA folders, including RAW/CLR/LTE terrain, ACT palette,
    TEX/TTY texture metadata, trucks, boxes, courses, arena metadata, RA0/RA1/CL0
    ground boxes, and water level. Embedded Traxx-binary SIT payloads are
    detected but still rejected with a clear message.
- Implement TXX creation and saving.
  - First write MTM2-compatible TXX.
  - Then add MTM1 format option.
  - Current first slice: MTM2-style V2 TXX writer mirrors the current reader's
    field order and is exposed as File > Save TXX As plus
    `--save-txx <source> <output.txx>`. It writes document metadata, component
    lists, terrain payloads, trucks, ground boxes, sounds, animated texture
    references, fog map, and sun fields. External ART/MODELS payloads remain
    referenced by name, matching Traxx working-file behavior.
- Implement POD export.
  - Include generated TXX and all referenced assets.
  - Add embedded POD tools for listing, adding, replacing, deleting, extracting.
  - Current first slices: read-only POD listing service, `--list-pod` CLI hook,
    and Write POD export with one embedded SIT containing a Traxx V2 binary
    payload. Exported PODs can be reopened by JTraxx3. Full resource bundling
    into separate ART/MODELS/SOUND entries remains pending.
- Smoke test MTM1 POD support with:
  - `D:\juegos\Monster Truck Madness\sierra.pod`

## Phase 6: Special and Bitmap Tools

- Restore Palette, Weather mask, Random terrain, and Texture transitions.
  - Current first slice: Special > Weather Mask edits the nine legacy weather
    bits with Allow All / Only Clear shortcuts. Special > Random Terrain
    generates a 256x256 RAW height map with seed, ground level, range, smoothing,
    and preview. Palette and Texture transitions remain pending.
- Add terrain bitmap copy/paste using loss-aware conversion between terrain data
  and images.
- Add color selection for all editable grids.

## Phase 7: Rendering and Usability

- Profile the software renderer and optimize hot paths.
  - Current first slice: textured 3D terrain sampling now caches 64x64
    rotated/mirrored texture-coordinate lookup tables per texture/alignment,
    avoiding per-pixel coordinate object creation and repeated UV math. The
    Swing viewport also reuses its backing `BufferedImage` between same-size
    frames instead of allocating a new image every render.
  - Reverted experiment: coalesced background navigation rendering and
    incremental barycentric rasterization caused worse held-key feel and broke
    wire display on at least one track, so those changes were removed.
- Add configurable navigation and persisted key bindings.
  - Current navigation slice: Preferences > Camera persists movement step, turn
    step, and acceleration. Keyboard navigation uses smaller Traxx-like steps
    and batches spinner updates so a single key press causes one viewport
    rerender instead of several.
  - Current Traxx parity follow-up: viewport navigation now follows the original
    Traxx key-state/timer model instead of relying on OS key-repeat. Pressed
    navigation keys set held state, a coalesced Swing timer applies acceleration
    and batches all camera axis changes into one render tick, and release clears
    the held state.
- Add drag track type support.
- Improve render lighting and model texture transparency.
- Replace numeric enum labels with proper names for music tracks, object types,
  sounds, and related lists.

## Verification Log

- Keep this section updated with commands and manual checks after each slice.
- 2026-04-25: `mvn -q -DskipTests package` passes after adding JSON-backed
  preferences and TXX companion asset folder integration.
- 2026-04-25: No `.pod` or `.txx` smoke fixture was found under `test_files` or
  `JTraxx3`; runtime import smoke remains pending.
- 2026-04-25: Added POD ART/MODELS extraction service, File menu command, and
  `--extract-assets <pod> <outputFolder>` CLI hook. Smoke-created a minimal POD
  under `JTraxx3/target/extractor-smoke`; extraction wrote `ART/TEX.RAW` and
  `MODELS/BOX.BIN`, skipped a non-asset entry, and reported 7 bytes written.
- 2026-04-25: Added first-pass View > Textures and View > Models dialogs.
  `mvn -q -DskipTests package` passes. Manual UI smoke remains pending because
  no local POD/TXX fixture is committed in `test_files` or `JTraxx3`.
- 2026-04-25: Added TXP pattern codec, View > Patterns dialog, and
  `--inspect-patterns <patterns.txp>` CLI hook. `java -cp JTraxx3/target/classes
  com.mtm2.jtraxx.app.JTraxxApplication --inspect-patterns Patterns.txp`
  reports 10 patterns and valid Voodoo entries. `mvn -q -DskipTests package`
  passes.
- 2026-04-25: Added read-only embedded POD listing service and `--list-pod`
  CLI hook. Smoke-created `JTraxx3/target/pod-tool-smoke/sample.pod`; listing
  reports comment `smoke`, 3 entries, and 9 payload bytes. `mvn -q -DskipTests
  package` passes.
- 2026-04-25: Added standalone TrackEd `.sit` loader and Open dialog support.
  Smoke-created `JTraxx3/target/sit-smoke` with LEVELS/DATA files; normal CLI
  import reports `Smoke Track2`, RAW/CLR/LTE terrain present, and no fatal
  warnings. `mvn -q -DskipTests package` passes.
- 2026-04-25: Added TXX V2 writer, File > Save TXX As, and `--save-txx`
  CLI hook. Round-tripped the generated SIT smoke track through
  `target/sit-smoke/TEST_OUT.txx`; re-import reports matching name, locale,
  type, and RAW/CLR/LTE terrain. `mvn -q -DskipTests package` passes.
- 2026-04-25: Added POD writer/exporter, File > Write POD File, and
  `--write-pod` CLI hook. Round-tripped the generated SIT smoke track through
  `target/sit-smoke/TEST_OUT.pod`; `--list-pod` reports one
  `SMOKE_TRACK2.SIT` entry and re-import reports matching metadata and terrain.
  `mvn -q -DskipTests package` passes.
- 2026-04-25: Added Special > Weather Mask and Special > Random Terrain dialogs.
  `mvn -q -DskipTests package` passes. Re-rendered the POD round-trip smoke
  fixture to `target/sit-smoke/pod-roundtrip.png` successfully.
- 2026-04-25: Started interactive editor phase. Added viewport click picking,
  object/ground-box/truck selection from clicks, terrain cell picking in top-down
  and 3D, insert box/ground-box at picked cell, texture-index painting in
  Textures mode, and two-click course segment creation in Course mode.
  `mvn -q -DskipTests package` passes. CLI render smoke wrote
  `target/sit-smoke/editor-phase-smoke.png`.
- 2026-04-25: Reworked texture editing toward Traxx behavior. Added Paint side
  panel, paint hover indicators, texture right-click edit menu, right-click
  object/ground-box insertion, and rebuilt View > Textures as a 4x4 track grid
  plus 4x6 ART-folder browser with search, Add Page, double-click add, and
  Apply-to-paint selection. Removed the toolbar texture spinner. `mvn -q
  -DskipTests package` passes; `java -cp target/classes
  com.mtm2.jtraxx.app.JTraxxApplication --help` runs.
- 2026-04-25: Refined texture-editor interaction. Texture mode now starts with
  Paint Mode checked, hover paint outlines are scaled to terrain render height
  and clear on rerender/camera movement, View > Textures can page through more
  than 16 track textures with a vertical slider, browser thumbnails prefer each
  RAW file's companion ACT palette, and Preferences includes a Crosshair toggle
  for the smaller viewport crosshair. Direct `javac --release 17` compile into
  `target/sandbox-classes` passes; Maven package was blocked by sandbox local
  repository access in this session.
- 2026-04-25: Fixed texture-editor regressions and aligned shell UX. 3D hover
  picking/projection now matches renderer camera math and terrain height, red
  terrain + purple flat paint overlays both display correctly, and hover/cell
  labels align with cursor location. Texture viewer switched from paged slider
  to scrollable track grid; browser double-click add was fixed; browser-added
  RAW textures are remapped from companion ACT palettes into the active track
  palette and renderer caches are invalidated so paint/runtime colors update
  immediately. Sidebar scroll content now fills to the scrollbar edge. File/Edit
  menus and toolbar were updated per Traxx layout (disabled New, moved Extract
  Models and Art, removed toolbar Reload, added Components/Write POD). 3D
  crosshair graphic was removed and renamed to coordinate-label toggle in
  Preferences. Preferences now also persist recent tracks (max 10) and View/
  Camera panel state with auto-save. `mvn -q -DskipTests compile` passes.
- 2026-04-25: Reworked Object/Model editing toward Traxx behavior. Object mode
  right-click opens a context menu with Insert/Delete/Properties/Copy/Paste and
  Display Models Box. Empty boxes can be inserted at the picked terrain cell,
  copied boxes can be pasted at a picked cell, and applying a model from View >
  Models assigns the selected model filename to the selected box. Model viewer
  was compacted to a Traxx-style list/preview/counts/apply layout with preview
  rotation sliders. Direct `javac --release 17` compile into
  `target/sandbox-classes` passes.
- 2026-04-25: Fixed object/model editor regressions. Focus Selected orbits much
  closer to boxes. Model
  viewer Load no longer replaces the currently selected model asset; it adds or
  updates the named model and hydrates referenced ART textures into the separate
  model texture list. The model preview uses filled texture-color polygons plus
  wireframe edges and a vertical pitch slider. Scene now lists placed boxes as
  Models only, names modeled boxes by filename and empty boxes as Box #N, and
  Object Properties no longer includes the summary textbox. Texture viewer
  filters out model textures from the terrain texture grid unless explicitly
  added as terrain textures. Direct `javac --release 17` compile into
  `target/sandbox-classes` passes.
- 2026-04-25: Added Traxx-style object properties modal and viewport object
  keyboard editing. Properties opens from the object context menu or Enter;
  the Object Properties sidebar panel was removed. Selected boxes and ground
  boxes support raise/lower, XY movement, box tilt/rotation, collider-box
  resizing with 1-6, and Delete removal. The default box label now projects to
  the box center and default box colors were shifted to a clearer purple.
  Direct `javac --release 17` compile into `target/sandbox-classes` passes.
- 2026-04-25: Moved persistent `View` and `Camera` side panels above contextual
  mode panels, tinted contextual panel headers blue, and added Help > Keyboard
  Shortcuts with the current viewport/object/texture/course bindings. Direct
  `javac --release 17` compile into `target/sandbox-classes` passes.
- 2026-04-28: Reworked Course, Ground Box, Scene, and Terrain editor slices
  toward Traxx behavior. Course insertion is context-menu-only with draggable
  endpoint handles and five always-visible course slots. Ground boxes have a
  dedicated paint/height side panel and viewport context menu. Scene is
  read-only and mode-switches on Focus Selected. Terrain tools now include
  Traxx-style controls, projected previews, terrain area/bitmap context
  commands, and Single-point click-to-arm S/X editing. `mvn -q -DskipTests
  compile` passes.
- 2026-04-28: Added smoother configurable 3D viewport navigation. Preferences >
  Camera now stores Move step, Turn step, and Acceleration; defaults are lower
  than the earlier hardcoded values, and keyboard camera updates are batched so
  X/Y/Z or yaw/pitch spinner changes repaint once per key press. `mvn -q
  -DskipTests compile` passes.
