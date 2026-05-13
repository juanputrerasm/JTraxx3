# Traxx → JTraxx3 Gap Analysis

This document compares the original C++ Traxx codebase with the current JTraxx3 Java port
and records every confirmed gap: features present in Traxx that are absent or incomplete in
JTraxx3, plus behavioral mismatches discovered during direct source comparison.

Use this alongside `missing-features-restoration-plan.md` (which tracks phases and verification
logs). That file records *what has been done*; this file records *what remains and how to do it*.

## How to Read the Tables

**Priority:**
- `High` — blocks usability or correctness; should be fixed before shipping
- `Medium` — parity gap; noticeable to any user familiar with Traxx
- `Low` — polish or rarely-used feature

**C++ Ref** — the authoritative source file(s) to consult when implementing.
All paths relative to `Traxx\Traxx\` unless noted.

---

## Category 1 — Dialogs / UI Windows Not Yet Implemented

| Priority | Gap | C++ Ref | Implementation Approach |
|----------|-----|---------|------------------------|
| Medium | **Arena Properties** | `ArenaPropertiesDlg.cpp/.h` | New `ArenaPropertiesDialog` in `ui.dialog`. Binds to `TrackDocument.arenaParameters` (`ArenaParameters` already exists in `domain.track`). Fields: X position (0–255), Y position (0–255), X size (1–128), Y size (1–128). Expose via Edit menu or as a section inside `TrackComponentsDialog`. |
| High | **Truck Properties** | `TruckPropertiesDlg.cpp/.h` | New `TruckPropertiesDialog` in `ui.dialog`. Binds to `TrackTruck` in `domain.track`. Fields: truck name (string), XYZ position spinners, angle (0–360°, displayed in degrees, stored as radians via `psi`), course assignment (radio buttons 0–4). Open from Scene panel when a truck is focused, or from Course mode right-click on a truck marker. |
| Medium | **Palette Editor** | `TrackPaletteDlg.cpp/.h` | New `PaletteEditorDialog` in `ui.dialog`. Binds to `TrackPalette`. Shows a 16×16 grid of 256 palette entries; clicking a cell selects it and populates RGB spinners (0–255 each). Toolbar: New palette, Open `.ACT`, Save `.ACT`. Wire to Special > Palette (currently a placeholder in Phase 6). |
| Medium | **Texture Transitions** | `TraxxTransitionsDlg.cpp/.h` | New `TextureTransitionDialog` in `ui.dialog`. Add a `TrackTextureTransition` record to `domain.track` holding a 3×3 int array of texture indices, a base texture index, threshold (0–255), minAlt/maxAlt (0–255), and boolean flags (invert, fillToMax, fillToMin). Dialog: 3×3 texture grid (click cell → pick from Texture Viewer), base texture display, threshold slider, altitude range spinners, option checkboxes, 192×192 preview canvas. Wire to Special > Texture Transitions (Phase 6 placeholder). |
| Low | **Track Statistics** | `StatsDlg.cpp/.h` | New `TrackStatisticsDialog` in `ui.dialog`. Read-only counts derived from the current `TrackDocument`: course segments, ground boxes, models, model textures, objects (boxes), textures, moving objects (boxes with non-zero velocity), ramps (boxes with type 12). No domain change needed. Expose via a new Tools or Track menu item. |
| Low | **Stock Icons Picker** | `StockIconDlg.cpp/.h` | New `StockIconPickerDialog` in `ui.dialog`. Renders a 3×6 grid of 18 built-in icon images from a bundled resource. Mouse click maps to grid cell (column 0–2, row 0–5); dialog closes with the selected coordinates. Used by `ObjectPropertiesDialog` for the object icon field and by arena metadata (if applicable). |
| Medium | **Stock Music Picker** | `StockMusicDlg.cpp/.h` | New `StockMusicPickerDialog` in `ui.dialog` (or an inline named combo). Displays a two-column list: name and description. The 9 built-in tracks are: `AZTEC`, `BREAK`, `FARM`, `GRAVEX`, `ROCKX`, `SCRAP`, `SPLASH`, `SURF`, `VOODOO`. Add a `StockMusicNames` string array to `ui.TrackRaceTypeUi` (or a new `StockAssetNames` class). Replace the numeric music index field in `TrackComponentsDialog` with this named picker. |
| Medium | **Stock Sounds Picker** | `StockSoundsDlg.cpp/.h` | New `StockSoundsPickerDialog` in `ui.dialog`. Supports two modes: continuous sounds and discrete (impact) sounds, toggled by a boolean flag passed at construction. Names are loaded from embedded tab-separated resource tables (mirror the C++ `IDR_STOCK_SOUNDS` / `IDR_STOCK_CONTSOUNDS` resources as Java string arrays). Add `STOCK_SOUNDS_CONTINUOUS[]` and `STOCK_SOUNDS_DISCRETE[]` to `StockAssetNames`. Integrate into `ObjectPropertiesDialog` sound fields. |
| Low | **Clone Track Dialog** | `CloneTrackDlg.cpp/.h` | New `CloneTrackDialog` in `ui.dialog`. Fields: SIT file path (text + Browse button), "Convert to MTM2 format" checkbox. On OK, delegates to the existing `TrackEdSitLoader` through `TrackFileService`. Wire to File menu between Open and recent tracks. The underlying SIT loader already works; only the dedicated dialog and menu entry are missing. |

---

## Category 2 — Editor Workflow Features Missing

| Priority | Gap | C++ Ref | Implementation Approach |
|----------|-----|---------|------------------------|
| High | **Undo / Redo** | `TraxxViewUndo.cpp`, `TraxxViewEdit.cpp` | The C++ editor has single-level undo for terrain and textures only (full 256×256 altitude snapshot + rectangular CLR region). JTraxx3 has no undo at all. Implement a command pattern in `editor`: a `TrackCommand` interface with `execute()` and `undo()`; a `CommandHistory` deque (configurable depth) held by `TrackEditorContext`. Concrete commands: `TerrainHeightCommand` (full RAW snapshot), `TexturePaintCommand` (CLR region snapshot), `ObjectInsertCommand`, `ObjectDeleteCommand`, `GroundBoxCommand`, `CourseSegmentCommand`. Wire Edit > Undo (Ctrl+Z) and Edit > Redo (Ctrl+Y) in `MainMenuBuilder`; keep menu items disabled when history is empty. |
| Medium | **Texture Flood Fill** | `TraxxViewEdit.cpp` (`ID_TEXTURE_FLOOD`) | Add `floodFillTexture(int cellX, int cellY, int newTextureIndex)` to `TexturePaintService`. Algorithm: BFS/DFS over the terrain CLR grid, collecting all cells whose encoded texture index matches the seed cell, then painting them with `newTextureIndex`. UI: add "Flood Fill" entry to the Textures mode right-click context menu (fires at the last picked terrain cell with the currently selected texture). |
| Medium | **Raise/Lower All Terrain Dialog** | `RaiseLowerDlg.cpp/.h` | New `RaiseLowerDialog` in `ui.dialog`. Fields: signed increment spinner (range −255 to +255), "Avoid clipping" checkbox (prevents underflow/overflow at 0–255). Add `raiseAllTerrain(int delta, boolean clip)` to `TerrainEditService`: iterates all RAW height values, clamps when `clip` is true. Expose from Terrain mode context menu > "Raise / Lower All…". |
| Low | **Camera Bookmark (F2 / F3)** | `TraxxViewInteract.cpp` (`OnFunction2`, `OnFunction3`) | Add a `savedCameraBookmark` optional record to `ApplicationPreferences` (stores X, Y, Z, yaw, pitch, lockAltitude). F2 in the viewport writes current camera state to the bookmark and persists it. F3 restores from the bookmark. Bind in `RenderViewportPanel` key listener, guard F3 when no bookmark is saved. |
| Medium | **F-key Visibility Toggles (F4–F9)** | `TraxxViewInteract.cpp` (`OnFunction4`–`OnFunction9`) | Bind these keys in `RenderViewportPanel`: F4 toggle `lockViewAltitude`, F5 toggle `showCourses`, F6 toggle `showObjects`, F7 toggle `showGroundBoxes`, F8 toggle `showWater`, F9 toggle `showBackdrop`. Each toggle mutates the corresponding `ViewportDefinition` flag and schedules a repaint. Update Help > Keyboard Shortcuts to reflect these. |
| High | **New Track** | `TraxxDoc.cpp` (new document defaults) | Add `createNewTrack()` to `TrackFileService`. Returns a `TrackDocument` initialized with: 128×128 flat RAW terrain at altitude 128, a default MTM2 palette, no objects/courses/trucks/sounds. Enable the currently-disabled File > New menu item; prompt "Save current track?" when a dirty document is open. |
| Low | **Course Variant Generation** | `TraxxViewEdit.cpp` (`OnCourseGenerate`) | Add `generateVariantCourse(int sourceCourse, int targetCourse)` to `CourseEditService`. Copies all segments from the source course, then applies independent ±7-unit random jitter to each waypoint's X and Y. Wire to Course mode context menu > "Generate from Course 0". |
| Low | **Drag Track Type** | `TraxxView.h` (race type constants) | Expose the drag-strip race type variant in `ViewportDefinition` or the domain's race-type enum. Propagate to the renderer for any drag-specific layout hints. See Phase 7 in the restoration plan. |

---

## Category 3 — Preferences / Options Pages Missing

| Priority | Gap | C++ Ref | Implementation Approach |
|----------|-----|---------|------------------------|
| Low | **Autosave Settings** | `OptionsAutosave.cpp/.h` | Add three fields to `ApplicationPreferences`: `autosaveEnabled` (boolean), `autosaveIntervalMinutes` (int, 1–30), `autosaveOverwriteOriginal` (boolean — overwrite current file vs. write a `.bak`). Add an Autosave tab to the Preferences dialog. In `JTraxxMainWindow`, start a `javax.swing.Timer` on startup; when it fires and a dirty document is open, call `TrackFileService.autoSave(document, prefs)`. |
| Medium | **Viewport Color Customization** | `OptionsColors.cpp/.h` | Add six `java.awt.Color` fields to `ApplicationPreferences` with defaults matching C++ `OptionsColors::OnDefaultColors`: background (black), wireframe (green), wire-overlay (gray), object outline (white), altitude text (white), altitude grid (yellow). Add a Colors tab to the Preferences dialog (six color-picker buttons). Thread the colors through `ViewportDefinition` → `SoftwareMapFrameSetup` and the relevant renderer helpers (`SoftwareOverlayRenderer`, `SoftwareTerrainRenderer`). |

> `OptionsGeneral` display resolution and quality settings are intentionally excluded. Resolution
> is dynamic (tied to window size) and JTraxx3 always renders at maximum quality.

---

## Category 4 — Rendering Improvements Pending

| Priority | Gap | C++ Ref | Implementation Approach |
|----------|-----|---------|------------------------|
| Medium | **Improved Lighting** | `TrigEngine.h`, `TraxxViewDisplay.cpp` | Add per-polygon Lambertian diffuse shading to `SoftwareTerrainRenderer` and `SoftwareModelRenderer`. Compute a face normal from polygon vertices, dot with the light direction stored in `LightingDialog`'s metadata, and scale the palette color by the resulting factor (clamped to a configurable ambient floor). The `LightingDialog` already exists and stores direction and intensity; it just needs to be wired to the renderer. See Phase 7. |
| Medium | **Model Texture Transparency** | `TexturePolyobj.h` | Add alpha-cutout support in `SoftwareTextureSampler`: treat palette index 0 (or the designated transparent color index) as fully transparent, skipping those pixels during polygon fill. This makes foliage, fences, and other cutout models render correctly. See Phase 7. |

---

## Category 5 — File Format Gaps

| Priority | Gap | C++ Ref | Implementation Approach |
|----------|-----|---------|------------------------|
| Low | **MTM1 Format Output** | `TrackPOD\TrackPODBinary.cpp` | Add a `writeMtm1(TrackDocument doc, OutputStream out)` method to `TxxTrackWriter` (or a dedicated `TxxTrackWriterV1`). MTM1 uses a V1 field layout that differs from the V2 format already implemented; diff the header constants in `TrackPOD*.h` to identify the structural deltas. Expose as "Save as MTM1 TXX…" in the File menu. See Phase 5. |
| Medium | **Full POD Asset Bundling** | `TrackPOD\TrackPODFile.cpp` | Extend `PodTrackExporter` (in `io.podtrack`) to embed ART, MODELS, and SOUND entries as separate named POD groups alongside the embedded SIT payload, matching the MTM2 runtime POD structure. Currently only the SIT is embedded; referenced external assets are not bundled. See Phase 5. |

---

## Category 6 — Named Constants / Label Replacements

These are features where the domain or I/O layer is complete but the UI presents raw numbers
instead of human-readable names.

| Priority | Gap | C++ Ref | Implementation Approach |
|----------|-----|---------|------------------------|
| Medium | **Music track names** | `StockMusicDlg.cpp` | The 9 named tracks (`AZTEC`, `BREAK`, `FARM`, `GRAVEX`, `ROCKX`, `SCRAP`, `SPLASH`, `SURF`, `VOODOO`) map 1:1 to the numeric music index. Add a `StockMusicNames` string array (names + one-line descriptions matching C++ list columns) to `ui.TrackRaceTypeUi` or a new `StockAssetNames` class. Replace the current numeric combo in `TrackComponentsDialog` with a named dropdown or a "…" button that opens `StockMusicPickerDialog`. |
| Medium | **Object type names** | `TraxxView.h` (object type integer constants), `TraxxObjectsDlg.cpp` | Map the numeric object type values to human-readable labels (e.g., 0 → "Standard Box", 12 → "Ramp", 13 → "Crush Box"). Add an `ObjectTypeNames` enum or registry in `domain.track`. Use in `ObjectPropertiesDialog`'s type combo so users see names rather than indices. |
| Medium | **Sound effect names** | `StockSoundsDlg.cpp` | Extract the two tab-separated sound name tables from the C++ `IDR_STOCK_SOUNDS` and `IDR_STOCK_CONTSOUNDS` resources as Java string arrays in `StockAssetNames`. Wire into `ObjectPropertiesDialog`'s continuous-sound and impact-sound fields (currently show raw numeric indices). |

---

## Category 7 — Known Bugs / Behavioral Mismatches

These are confirmed differences between Traxx C++ behavior and the current JTraxx3 output,
found by direct source comparison.

### 7.1 Single-Point Terrain Tool — Height Label Placement

**Symptom:** JTraxx3 shows one height number at the center of the picked cell. Traxx shows
height values at the cell corners.

**C++ behavior (`TraxxViewDisplay.cpp`):**
The display loop renders two labels per cell in Single-point mode:
- `basealt` — the current (unedited) altitude, placed at `midbasept` (projected cell center)
- `editalt` — the live preview altitude after S/X key adjustments, placed at
  `terrainpt[halfheight][halfwidth]` offset upward by 10 px

The "corners" the user describes likely refer to the four projected **vertex** positions of the
cell quad (`terrainpt[row][col]` at each corner), where C++ may draw the current vertex
heights as a visual reference.

**Fix:** In the terrain overlay path (`SoftwareOverlayRenderer` or the Single-point branch of
`JTraxxMainWindow`'s terrain rendering), render:
1. The current (base) height at the projected cell center.
2. The pending/armed height (after S/X adjustment) offset slightly above it.
3. Optionally, investigate whether C++ also labels the four corner vertices and replicate if
   confirmed by visual comparison against the running Traxx binary.

**C++ ref:** `TraxxViewDisplay.cpp` — Single-point overlay section; `TraxxView.h` — `ALTITUDESCALE` constant.

---

### 7.2 Truck Facing Direction — Some Tracks Load Trucks in Reverse

**Symptom:** On certain tracks, trucks spawn pointing the wrong direction (180° off).

**Root cause (suspected):** Both codebases store the same three Euler angles (`theta`, `phi`,
`psi`) per truck. The discrepancy is likely a sign convention in how `psi` (heading/yaw) is
converted to a screen-space direction vector at render or camera-focus time.

**Investigation path:**
1. Read `TrackPOD\TrackPODTruck.cpp` — check how `psi` is applied to the truck heading vector
   (look for `sin`/`cos` of `psi` and its sign).
2. Read `SoftwareOverlayRenderer.java` — find the truck arrow or icon draw call; compare the
   `psi`-to-direction mapping.
3. Common culprits: negated `psi` (`-psi` vs `psi`), missing `+ Math.PI` offset, or a
   coordinate-system flip (Y-up vs. Z-up) that only manifests for non-zero heading tracks.

**Fix:** Align the `psi`-to-direction math in `SoftwareOverlayRenderer` to match the C++
convention. A targeted fix — do not change how `psi` is stored or written.

**C++ ref:** `TrackPOD\TrackPODTruck.cpp`, `TraxxViewDisplay.cpp` (truck drawing section).

---

### 7.3 Patterns Dialog — "Select For Paint" Is a Stub

**Symptom:** Clicking "Select For Paint" in the Patterns dialog shows a placeholder info
message and does nothing.

**Finding:** `PatternsDialog.selectForPaint()` (line ~297) displays a `JOptionPane` info dialog
reading "will be wired into interactive texture editor" and returns. The `autoloadCheckBox` is
also created but never synchronized with the `TexturePattern.autoload` field.

**Fix:**
- Wire `selectForPaint()` to store the selected pattern's index (or a reference to its
  `TexturePattern` object) in `TrackEditorContext` as the "active paint pattern."
- The Textures mode paint panel should then read the active pattern and apply its texture
  sequence during paint strokes.
- Persist the `autoload` flag: read `pattern.isAutoload()` on dialog open; write it back in
  `applyLabel()` or via a dedicated listener.

**C++ ref:** `TraxxPatternsDlg.cpp` (`OnAutoload`, pattern selection → texture-bar sync).

---

### 7.4 Texture Viewer — Paste Composite and Animate Actions Missing

**Symptom:** The Texture Viewer toolbar has Load, Cut, Copy, Paste, Purge — but Traxx also
had "Paste Composite" and "Animate."

**Finding confirmed by source comparison:**
- `TraxxTexturesDlg.h` defines `OnPasteComposite` and `OnAnimate` handlers that have no
  equivalent in `TextureViewerDialog.java`.
- **Paste Composite**: blends multiple copied texture images into the target slot using palette
  compositing rules.
- **Animate**: creates an `AnimatedTexture` entry in the track document that cycles through a
  selected sequence of texture indices. The `AnimatedTexture` domain class already exists in
  `domain.track`.

**Fix:**
- Add a "Paste Composite…" toolbar button to `TextureViewerDialog` with a
  `pasteCompositeTextures()` method. Behavior: takes the clipboard texture and the selected
  track texture, produces a composited output. Study `TraxxTexturesDlg.cpp` for the palette
  blending logic.
- Add an "Animate…" toolbar button with a `createAnimatedTextureRef()` method. Opens a small
  dialog to select frame indices and frame delay, then adds an `AnimatedTexture` to the
  document referencing those texture indices.

**C++ ref:** `TraxxTexturesDlg.cpp/.h`.

---

### 7.5 Preferences Dialog — Layout Too Wide

**Symptom:** The Preferences dialog is too wide for comfortable use.

**Root cause:** `ApplicationPreferences` holds 35 fields. If the dialog lays them out linearly
in a single panel it becomes very wide.

**Fix:** Reorganize the Preferences dialog into labeled tabs:
- **Folders** — artFolder, modelsFolder, podFolder, sitFolder, soundFolder
- **Camera** — cameraMoveStep, cameraTurnStep, cameraAcceleration, lockViewAltitude,
  savedCameraBookmark (once implemented)
- **Display** — zoom, show-flags, waterRenderStyle, terrainGridExtentMode, displayGamma,
  showViewportCoordinateLabel
- **Autosave** — autosaveEnabled, autosaveIntervalMinutes, autosaveOverwriteOriginal
  (once implemented)
- **Colors** — the 6 viewport color fields (once implemented)

No domain change to `ApplicationPreferences` is needed — only the Preferences dialog's
Swing layout changes.

---

## Cross-Cutting Notes

### Undo/Redo unlocks safe batch operations
Several features in Category 2 (Raise/Lower All Terrain, Texture Flood Fill, Course Variant
Generation) modify large amounts of data in a single operation. These should be implemented
*after* the undo command stack is in place so they can be fully reverted.

### Named constants unblock picker dialogs
The Stock Music Picker, Stock Sounds Picker, and Object Type Names entries in Category 6 are
prerequisites for the correspondingly improved pickers in Category 1. Implement the constant
arrays first; the dialogs are thin wrappers around them.

### Patterns "Select For Paint" needs TrackEditorContext integration
The Patterns dialog stub (§7.3) requires `TrackEditorContext` to carry an "active paint
pattern" field. This is also needed by the Textures mode paint panel. Design both together.

---

## Suggested Implementation Order

This maps the gaps above to the phase structure in `missing-features-restoration-plan.md`.

### Immediate (high-priority bugs)
1. **§7.2 Truck facing** — small targeted fix in `SoftwareOverlayRenderer`, no API change.
2. **§7.1 Single-point terrain labels** — extend terrain overlay rendering; verify against binary.
3. **§7.5 Preferences width** — pure layout refactor, no logic change.

### Phase 4 completion
4. **§2.1 Undo / Redo** — command stack in `editor`; gates safe batch ops.
5. **§7.3 Patterns Select For Paint + autoload** — unblocks pattern-based painting.
6. **§2.2 Texture Flood Fill** — add to `TexturePaintService` + context menu.
7. **§2.3 Raise/Lower All Terrain dialog** — add to `TerrainEditService` + new dialog.
8. **§2.5 F-key visibility toggles (F4–F9)** — key bindings in `RenderViewportPanel`.
9. **§2.4 Camera Bookmark (F2/F3)** — extend `ApplicationPreferences`.
10. **§2.6 New Track** — `TrackFileService.createNewTrack()`, enable File > New.

### Phase 5 completion
11. **§5.2 Full POD asset bundling** — extend `PodTrackExporter`.
12. **§5.1 MTM1 format output** — add V1 writer variant.

### Phase 6 completion
13. **§6.* Named constants** — `StockMusicNames`, `StockSoundNames`, `ObjectTypeNames`.
14. **§1.7 Stock Music Picker** + wire into `TrackComponentsDialog`.
15. **§1.8 Stock Sounds Picker** + wire into `ObjectPropertiesDialog`.
16. **§1.6 Stock Icons Picker** — simple grid picker.
17. **§1.5 Track Statistics dialog**.
18. **§1.1 Arena Properties dialog**.
19. **§1.2 Truck Properties dialog** — depends on §7.2 truck facing fix.
20. **§1.3 Palette Editor dialog** — binds existing `TrackPalette`.
21. **§1.4 Texture Transitions dialog** — requires new `TrackTextureTransition` domain type.
22. **§7.4 Paste Composite + Animate in Texture Viewer**.
23. **§3.2 Viewport Color Customization** — extend prefs + renderer.
24. **§3.1 Autosave Settings** — extend prefs + `JTraxxMainWindow` timer.
25. **§1.9 Clone Track dialog** — dialog wrapper around existing SIT loader.

### Phase 7 completion
26. **§4.1 Improved Lighting** — Lambertian shading in renderer.
27. **§4.2 Model Texture Transparency** — alpha cutout in `SoftwareTextureSampler`.
28. **§2.7 Course Variant Generation**.
29. **§2.8 Drag Track Type**.
