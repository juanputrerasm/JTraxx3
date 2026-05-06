# Hellbender Object Placement in JTraxx3

This document explains, step by step, how Hellbender object placement is currently calculated in `JTraxx3`, starting from reading the `.DEF` file and ending with the object's `(x, y, z)` position on the terrain grid.

It reflects the current simplified HB logic:
- fixed-point conversion: `world = raw / 65536`
- HB terrain scale: `cell = world / 8`
- wrapping with `floorMod`
- horizontal placement from `X` and `Z`
- height only from placement `Y`
- yaw rotated by `+32768`

Relevant code:
- `JTraxx3/src/main/java/com/mtm2/jtraxx/io/def/TvDefLoader.java`
- `JTraxx3/src/main/java/com/mtm2/jtraxx/io/def/HellbenderFlightTerrainDefMapper.java`

## 1. DEF file is loaded

`TvDefLoader.loadObjects(...)` is the entry point.

It:
1. Resolves the `.DEF` asset from the POD/archive group.
2. Reads the file bytes.
3. Splits the file into text lines.
4. Parses:
   - enemy definitions
   - placement rows

Code path:
- `TvDefLoader.loadObjects(...)`
- `TvDefLoader.toLines(...)`
- `TvDefLoader.parseDefStructure(...)`

## 2. DEF structure is parsed into definitions and placements

The DEF parser reads:
1. `numEnemyDefinitions`
2. each enemy definition block
3. `numPlacements`
4. each placement line

Placement rows are parsed as:

`defIndex, strength, x, y, z, pitch, roll, yaw`

For Hellbender:
- `x` = raw fixed-point horizontal X
- `y` = raw fixed-point vertical placement height
- `z` = raw fixed-point horizontal Z

Parsed into:

```java
private record Placement(int defIndex, int strength, int x, int y, int z, int pitch, int roll, int yaw)
```

Important:
- definition lines are not placements
- only valid placement rows with 8 integers are accepted

Code path:
- `TvDefLoader.parsePlacementLine(...)`
- `TvDefLoader.isPlacementLine(...)`

## 3. Placements that should spawn objects are turned into `TrackBox`

Inside `loadObjects(...)`, each parsed placement is processed.

It skips placements if:
- `strength == 0`
- `defIndex` is invalid
- the resolved model is blank or not a `.BIN`

For valid placements:
1. a `TrackBox` is created
2. its model name is set
3. default dimensions are assigned for HB/TV objects

Code path:
- `TvDefLoader.loadObjects(...)`

## 4. Hellbender uses the HB-specific coordinate mapper

For object position, `TvDefLoader` chooses between:
- TV/F3 mapping
- Hellbender mapping

For Hellbender, this line is used:

```java
hellbenderDefAnchorTriplet(document, wx, wy, wz)
```

Where:
- `wx = pl.x()` raw DEF X
- `wy = pl.y()` raw DEF Y
- `wz = pl.z()` raw DEF Z

Code path:
- `TvDefLoader.hellbenderDefAnchorTriplet(...)`

## 5. Horizontal X placement: raw DEF X -> world X

Hellbender horizontal X starts here:

```java
double worldX = defX / 65536.0;
```

This is 16.16 fixed-point conversion.

Code:
- `HellbenderFlightTerrainDefMapper.defXToWorldX(int defX)`

Meaning:
- DEF stores X in fixed-point units
- JTraxx3 converts it to world units by dividing by `65536`

Example:
- `rawX = 524288`
- `worldX = 524288 / 65536.0 = 8.0`

## 6. Horizontal Z placement: raw DEF Z -> world Z

Same idea for Z:

```java
double worldZ = defZ / 65536.0;
```

Code:
- `HellbenderFlightTerrainDefMapper.defZToWorldZ(int defZ)`

Example:
- `rawZ = 1048576`
- `worldZ = 1048576 / 65536.0 = 16.0`

## 7. World coordinates are converted to HB terrain cells

Hellbender terrain scale is:

```java
GROUND_XZ_SCALE = 8.0
```

So cell coordinates are computed as:

```java
cellX = worldX / 8.0
cellY = worldZ / 8.0
```

This means:
- every 8 world units = 1 terrain cell

Code path:
- `HellbenderFlightTerrainDefMapper.mapEditorCoordinate(...)`

## 8. Cell coordinates are wrapped to terrain size

The cell coordinates are wrapped into the terrain grid using `floorMod`-style math.

Current code:

```java
cellIdx - Math.floor(cellIdx / terrainCells) * terrainCells
```

This is equivalent to wrapping into:

`[0, terrainCells)`

So negative values and oversized values wrap around the map instead of clamping.

Code:
- `HellbenderFlightTerrainDefMapper.wrapTerrainCellIndex(...)`

Equivalent conceptual formula:

```text
cellX = floorMod((rawX / 65536.0) / 8.0, terrainWidth)
cellY = floorMod((rawZ / 65536.0) / 8.0, terrainHeight)
```

For a `128x128` heightmap:
- `terrainWidth = 128`
- `terrainHeight = 128`

So:

```text
cellX = floorMod((rawX / 65536.0) / 8.0, 128)
cellY = floorMod((rawZ / 65536.0) / 8.0, 128)
```

## 9. Wrapped HB cells are converted to JTraxx editor coordinates

After wrapping, JTraxx3 converts cell coordinates to editor-space map coordinates using the grid cell size:

```java
GRID_CELL_SIZE = 64
```

So:

```text
editorX = cellX * 64
editorY = cellY * 64
```

Current code rounds the final value:

```java
(int) Math.round(cellIdx * CELL)
```

Code:
- `HellbenderFlightTerrainDefMapper.mapEditorCoordinate(...)`
- `HellbenderFlightTerrainDefMapper.mapEditorX(...)`
- `HellbenderFlightTerrainDefMapper.mapEditorY(...)`

For a `128x128` terrain:
- valid wrapped cell range is `0..127.x`
- editor range is approximately `0..8128`

## 10. DEF placement Y is used only for height

HB does not use DEF `Y` for horizontal placement.

Instead, placement `Y` becomes the object's vertical value:

```java
height = rawDefY / 65536.0;
```

Stored as:

```java
(int) Math.round(rawDefY / 65536.0)
```

Code:
- `HellbenderFlightTerrainDefMapper.mapLegacyHeightFromDefY(...)`

Important:
- no terrain sampling
- no object-definition offset
- no extra normalization
- just placement Y only

## 11. Final `(x, y, z)` triplet is assembled for the `TrackBox`

`TvDefLoader.hellbenderDefAnchorTriplet(...)` returns:

```java
new int[] { px, py, pz };
```

Where:
- `px` = wrapped horizontal editor X from raw DEF X
- `py` = wrapped horizontal editor Y from raw DEF Z
- `pz` = vertical height from raw DEF Y

So in JTraxx3 object space:

```text
position[0] = editorX
position[1] = editorY
position[2] = heightFromDefY
```

This is the final object position assigned to the box:

```java
box.setPosition(triplet);
```

## 12. Rotation is applied after position

Pitch and roll are used directly from DEF angle units.

Yaw for Hellbender is adjusted by `+32768` before converting to radians:

```java
yawRaw = (yawRaw + 32768) & 0xFFFF;
```

Then:

```java
psi = yawRaw * (2 * PI / 65536)
```

Code:
- `TvDefLoader.loadObjects(...)`

This affects orientation only, not placement.

## 13. Final formula summary

For Hellbender object placement, the effective mapping is:

```text
worldX = rawX / 65536.0
worldZ = rawZ / 65536.0
worldY = rawY / 65536.0

cellX = floorMod(worldX / 8.0, terrainWidth)
cellY = floorMod(worldZ / 8.0, terrainHeight)

editorX = cellX * 64
editorY = cellY * 64
editorZ = round(worldY)
```

For a `128x128` heightmap:

```text
cellX = floorMod((rawX / 65536.0) / 8.0, 128)
cellY = floorMod((rawZ / 65536.0) / 8.0, 128)

editorX = cellX * 64
editorY = cellY * 64
editorZ = round(rawY / 65536.0)
```

## 14. What was intentionally removed from HB placement

The current code no longer uses:
- gameplay cell flip
- terrain flip to editor pixels
- half-grid `+g/2` anchor offset
- object-derived world bounds/origin prep
- affine normalization logic
- clamping for horizontal placement

So the HB path is now direct and minimal:
- fixed-point
- scale by 8
- wrap
- multiply by 64
- use Y only for height

## 15. Practical interpretation for another agent

If another agent needs to reproduce current Hellbender placement behavior, it should do exactly this:

1. Parse placement row: `(x, y, z, pitch, roll, yaw)`
2. Convert:
   - `worldX = x / 65536.0`
   - `worldZ = z / 65536.0`
   - `worldY = y / 65536.0`
3. Convert horizontal world to terrain cells:
   - `cellX = floorMod(worldX / 8.0, terrainGridCells)`
   - `cellY = floorMod(worldZ / 8.0, terrainGridCells)`
4. Convert cells to JTraxx editor coordinates:
   - `editorX = round(cellX * 64)`
   - `editorY = round(cellY * 64)`
5. Convert height:
   - `editorZ = round(worldY)`
6. Store final position:
   - `position = [editorX, editorY, editorZ]`
7. Adjust yaw:
   - `yaw = (yaw + 32768) & 0xFFFF`

## 16. Key methods to inspect

Main flow:
- `TvDefLoader.loadObjects(...)`
- `TvDefLoader.hellbenderDefAnchorTriplet(...)`

HB mapping:
- `HellbenderFlightTerrainDefMapper.defXToWorldX(...)`
- `HellbenderFlightTerrainDefMapper.defZToWorldZ(...)`
- `HellbenderFlightTerrainDefMapper.mapEditorX(...)`
- `HellbenderFlightTerrainDefMapper.mapEditorY(...)`
- `HellbenderFlightTerrainDefMapper.mapLegacyHeightFromDefY(...)`

Wrapping:
- `HellbenderFlightTerrainDefMapper.wrapTerrainCellIndex(...)`
