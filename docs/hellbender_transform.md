# Hellbender DEF → Terrain / Minimap Transformation Guide

## Overview

Hellbender uses **three coordinate systems**:

1. **World space (DEF files)**
   - Large integer values (fixed-point style)
   - Example: X = -23,838,640
   - Horizontal axes are **world X** and **world Z**; **world Y** is up (height).

2. **Terrain grid**
   - 256 × 256 heightmap
   - Used for rendering terrain

3. **Coarse map / minimap grid**
   - ~32 × 32 (derived from terrain by factor 8)
   - **Map plane axes are X and Y** (same as JTraxx `TrackBox` horizontal position: `[0]` = map X, `[1]` = map Y).

---

## Naming: DEF vs map plane

| Source | Meaning |
|--------|--------|
| DEF **world X** | First horizontal axis → **map X** |
| DEF **world Z** | Second horizontal axis → **map Y** (not “Z” on the map) |
| DEF **world Y** | Vertical / height → legacy height (`>> 15`), not the map row index |

Older notes used names like `miniX` / `miniZ`. **`miniZ` was misleading:** it is **map Y** (north–south or “row” on the 2D map), because it comes from **DEF Z**, not from height.

---

## Key Insight

Object placement is **NOT tile-based**.

Objects are positioned in **continuous world coordinates** and projected onto terrain.

---

## Conversion Pipeline

### Step 1 — World → Terrain (256×256)

Assume:
- 1 tile = 262,144 world units (2^18)

```java
int tileMapX = (worldX + WORLD_OFFSET_X) >> 18;
int tileMapY = (worldZ + WORLD_OFFSET_Z) >> 18; // DEF Z → map Y
```

---

### Step 2 — Terrain → Minimap (~32×32)

```java
int mapX = tileMapX >> 3;  // divide by 8
int mapY = tileMapY >> 3;
```

---

### Alternative Direct Method (Recommended)

More accurate based on reverse-engineering:

```java
int mapX = (worldX >> 20) + OFFSET_X;
int mapY = (worldZ >> 20) + OFFSET_Z; // OFFSET for DEF Z / map Y
```

Where:
- 2^20 = 1,048,576 world units per minimap tile
- `OFFSET_X` / `OFFSET_Z` must be empirically determined per level (the second offset applies to **DEF Z**, i.e. **map Y**)

---

## Example (MCEILGUN)

```text
worldX = -23,838,640
worldZ = -2,360,560
```

```java
mapX ≈ 9
mapY ≈ 25   // minimap / editor row; comes from worldZ, not from DEF height
```

---

## Implementation Notes

- Do NOT snap objects to terrain grid
- Use DEF Y value directly (objects are not terrain-anchored)
- Expect negative Y values for ceiling-mounted objects
- Expect clustering (multiple objects in same minimap tile)

---

## Common Mistakes

❌ Assuming world origin is center  
❌ Using heightmap Y instead of DEF Y  
❌ Treating placement as tile-based  
❌ Ignoring scale mismatch  
❌ Reading **`miniZ` as “3D Z”** — on the map it is **Y** (from **DEF Z**)

---

## Recommended Approach for JTraxx3

1. Keep world coordinates as primary system
2. Render terrain as projection of world
3. Apply object transforms in world space
4. Use minimap only for debugging

---

## Next Steps

- Derive exact WORLD_OFFSET_X / Z from level bounds
- Validate with known object clusters
- Overlay debug markers on terrain
