# Hellbender DEF object placement — implementation analysis

Technical reference for how JTraxx3 maps Hellbender `.DEF` placements to `TrackBox` positions and how those appear in the software renderer. Paths are relative to `JTraxx3/src/main/java/com/mtm2/jtraxx/`.

---

## 1. Classes and files involved

| Role | File |
|------|------|
| DEF load, world bounds prep, anchor triplet, yaw tweak, debug logs | `io/def/TvDefLoader.java` |
| HB X/Z world → editor mapping, toroidal wrap, flip, pixel wrap; HB Y → legacy Z | `io/def/HellbenderFlightTerrainDefMapper.java` |
| HB world AABB for mapper (`hellbenderWorldMin*` / `Max*`) | `domain/track/TrackDocument.java` |
| Stores `position[]`, angles, flight DEF debug fields | `domain/track/TrackBox.java` |
| Invokes `TvDefLoader.loadObjects` from LVL | `io/lvl/LvlTrackLoader.java` |
| Sets `TrackOrigin.HELLBENDER` from POD | `io/podtrack/TvFamilyPodOriginDetector.java` |
| Perspective fill / wireframe for boxes | `render/software/SoftwareModelRenderer.java` |
| Top-down object dots + optional DEF labels | `render/software/SoftwareOverlayRenderer.java` |
| Schedules `modelRenderer.fillBoxesPerspective` / `drawBoxesPerspective` | `render/software/SoftwareMapRenderer.java` |

**Secondary** (HB track context, not DEF coordinate math): `LvlTrackLoader.parseTvFamilyLvlTrailers` (Hellbender LVL extras), `SoftwareTerrainSampler` / `ViewportDefinition` (flight-family rendering), `ui/window/JTraxxMainWindow` (UI).

**Removed (unwired experiment):** `HellbenderDefMapAffine`, `HellbenderDefPlacementAnchor`, and their unit test — not used by `TvDefLoader`.

---

## 2. Method call chain: HB DEF → rendered position

1. **Load:** `LvlTrackLoader.loadTvFamilyLvl` → `TvDefLoader.loadObjects(document, group, defTitle, …)`.
2. **HB prep:** `TvDefLoader.loadObjects` → `prepareHellbenderWorldOrigin` when `trackOrigin == HELLBENDER`.
3. **Per placement:** `parseDefStructure` / `Placement` → `hellbenderDefAnchorTriplet` → `TrackBox.setPosition(triplet)`; `setTheta` / `setPhi` / `setPsi` (HB yaw adjusted); optional `setFlightDefPlacementIndex` / `setFlightDefRawX` / `setFlightDefRawZ`; `hydrateModelLenient`.
4. **Frame render (perspective):** `SoftwareMapRenderer` → `SoftwareModelRenderer.fillBoxesPerspective` / `drawBoxesPerspective` → `fillModelBox` / `drawModelBoxWireframe` → `transformModelVertex` (and `buildBoxPrism` for bounds / fallback prisms) → `PerspectiveCamera.project` (inside rasterizer).

**Top-down:** `SoftwareOverlayRenderer.drawBoxesTopDown` uses `position[0]` / `[1]` for dots (and DEF labels when enabled).

---

## 3. Where HB X / Z (map plane) are transformed

- **Core:** `HellbenderFlightTerrainDefMapper.mapEditorX` (DEF **X** → editor **X**), `mapEditorY` (DEF **Z** → editor **Y**, i.e. map row).
- **Inside mapper:** `defXToWorldX` / `defZToWorldZ` → subtract `TrackDocument` hellbender world minima → divide by `GROUND_XZ_SCALE` → `wrapTerrainCellIndex` → `terrainFlipToEditorPixels` (`(g - 1 - wrappedCell) * GRID_CELL_SIZE`) → `hellbenderGameplayCellFlip` → `wrapEditorPixel`.
- **After mapper:** `TvDefLoader.hellbenderDefAnchorTriplet` converts pixel anchors to **cell indices**, applies **half-grid cell offset** (`floorMod(floorDiv(px, CELL) + g/2, g)` for both axes), then `cell * CELL` for corner pixels (`CELL == 64`).

---

## 4. Where HB Y / height is transformed

- **Loader:** `HellbenderFlightTerrainDefMapper.mapLegacyHeightFromDefY(rawY)` → `Math.round(rawY / DEF_FIXED_DIVISOR)` → stored in `TrackBox.position[2]`.
- **Renderer:** `SoftwareModelRenderer.transformModelVertex` and `buildBoxPrism`:  
  `worldZ = (position[2] + zFraction/256) * ALTITUDE_SCALE`, and **`model.getBaseZ()` is not added when `trackOrigin == HELLBENDER`**.

---

## 5. Where HB wrapping is applied

- **Cell-index torus (before terrain flip):** `HellbenderFlightTerrainDefMapper.wrapTerrainCellIndex` — `floorMod(floor(cellIdx), terrainCells)` with fractional part preserved.
- **Editor pixel torus:** `wrapEditorPixel` — `floorMod(editorPixel, trackWorldExtent)`.
- **Half-map anchor shift (modular, not the same as torus wrap):** `TvDefLoader.hellbenderDefAnchorTriplet` — `floorMod(cell + g/2, g)` on both axes.

---

## 6. HB-specific offsets, flips, and scales

| Location | Behavior |
|----------|----------|
| `TvDefLoader.prepareHellbenderWorldOrigin` | Axis-aligned world min/max in engine units from ground boxes + placements that spawn boxes, merged with world `(0,0)`; degenerate span padded with `GROUND_XZ_SCALE`. |
| `HellbenderFlightTerrainDefMapper.terrainFlipToEditorPixels` | RAW-style flip: `maxIdx - wrappedCell`, times `GRID_CELL_SIZE`. |
| `HellbenderFlightTerrainDefMapper.hellbenderGameplayCellFlip` | `flippedCell = (g - 1) - floorMod(cell, g)`, then `* CELL`. |
| `TvDefLoader.hellbenderDefAnchorTriplet` | **+g/2** cell offset on both axes, then corner pixels. |
| `TvDefLoader.loadObjects` | **Yaw:** `(yawRaw + 32768) & 0xFFFF` for `HELLBENDER` only. |
| `SoftwareModelRenderer.transformModelVertex` | Omits `(model.getBaseZ() / d) * 0.75f` when `HELLBENDER`. |
| `SoftwareModelRenderer.modelVertexGeometryDivisor` | `HELLBENDER` uses `FLIGHT_MODEL_VERTEX_GEOMETRY_DIVISOR` (128); TV uses 256; legacy MTM uses 64. |

Pitch and roll still use `TR_ANGLE_TO_RADIANS` (`2π / 65536`) for flight DEF.

---

## 7. Constants (HB placement–related)

| Name | Value | Location |
|------|--------|----------|
| `DEF_FIXED_DIVISOR` | `65536.0` | `HellbenderFlightTerrainDefMapper` — DEF X/Z (and Y→Z) fixed-point divisor |
| `GROUND_XZ_SCALE` | `8.0` | same — world units per terrain grid step on X/Z |
| `ViewportDefinition.GRID_CELL_SIZE` | `64` | map / cell pixel size |
| Terrain width/height | `TrackDocument.terrainGridCells()` → `TrackTerrain.getGridSize()` (default 256; validated 8–2048) | square grid |
| `trackWorldExtent()` | `terrainGridCells() * 64` | `TrackDocument` |
| `nominalWorldSpanTerrainCells` | `(cells - 1) * GROUND_XZ_SCALE` | `HellbenderFlightTerrainDefMapper` |
| Y → legacy Z | `round(rawY / 65536)` | `mapLegacyHeightFromDefY` |
| Angle scale | `2π / 65536` | `TvDefLoader.TR_ANGLE_TO_RADIANS` |
| HB yaw offset | `+32768` (half turn in raw units) | `TvDefLoader.loadObjects` |
| `ALTITUDE_SCALE` | `3.0f` | `SoftwareModelRenderer` (world Z from `position[2]`) |
| `FLIGHT_MODEL_VERTEX_GEOMETRY_DIVISOR` | `128.0f` | `SoftwareModelRenderer` (HB mesh scale) |

Terminal Velocity / Fury³ use `>> 20` / `>> 15` in `tvFamilyStandardWorldToLegacyTriplet`; that path is **not** used for HB anchor construction when origin is `HELLBENDER`.

---

## 8. Recent debugging-era HB code (current codebase)

- **`HellbenderFlightTerrainDefMapper`:** `wrapTerrainCellIndex`, full-grid `hellbenderGameplayCellFlip`, `wrapEditorPixel`, `mapLegacyHeightFromDefY`, default bounds in `ensureWorldBounds`.
- **`TvDefLoader`:** `hellbenderDefAnchorTriplet`, `prepareHellbenderWorldOrigin`, `DEBUG_DEF_*` system properties, HB yaw `+32768`, flight DEF metadata on `TrackBox`.
- **`SoftwareModelRenderer`:** `HELLBENDER` branch omitting `baseZ` in `transformModelVertex`; `trackOrigin` passed into `transformModelVertex` / `drawModelBoxWireframe`.

**Cleanup applied:** unwired affine experiment types and tests removed; `HELLBENDER_DEF_PLACEMENT_GRID_CELLS` deprecated constant removed; machine-local retail `FLOAT.DEF` integration test removed from `TvDefLoaderTest`.

---

## Revision

Document generated from codebase review; update this file if `TvDefLoader` or `HellbenderFlightTerrainDefMapper` behavior changes.
