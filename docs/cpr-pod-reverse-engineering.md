# CART Precision Racing POD Notes

> **Current implementation reference:** For the complete CPR `.TRK`/`.TTX` format,
> cross-section schema, road and wall construction, altitude precision, and MTM2 comparison,
> see [CART Precision Racing racetrack layer implementation guide](cpr-racetrack-layer-implementation-guide.md).
> This file records the earlier JTraxx3 investigation and first implementation slice.

## Laguna Seca sample

Sample inspected:
`D:\juegos\CART Presicion Racing\LAGUNA.POD`

The POD container itself uses the same legacy POD table layout already handled by
JTraxx3. The archive comment is `Laguna Seca`; it contains 453 entries and one
world SIT entry at `WORLD\LAGUNA.SIT`.

## SIT differences

`WORLD\LAGUNA.SIT` is still a text SIT file. It keeps the familiar TrackEd-style
sections (`!Race Track Name`, `Track Race Type`, vehicles, courses), but CART
Precision Racing adds race-car-specific state:

- `vehicleFile` instead of the MTM-oriented `truckFile` in the main player block.
- `*** More stuff ***` with `yourVehicleNumber`, `paceLaps`, brake bias, fuel,
  boost, anti-roll-bar, weight-jacker, and limiter values.
- Per-vehicle pit/driver/performance fields such as `ap.pitTimer`,
  `driverName`, `modelStatus`, `currentPitStop`, and `performanceScalar`.

JTraxx3 can import the MTM-compatible pieces of the sample today: terrain,
textures, decoded object models, object boxes, courses, and backdrop.

**Terrain grid size:** CPR heightfields may use a larger square than MTM’s 256×256
and/or **16-bit little-endian** samples (2 bytes per cell). The POD loader infers
side length and stride from the RAW byte size (8-bit square, else 16-bit square;
otherwise CLR/LTE), then samples heights through that layout for rendering and the
minimap (fixes vertical “bar” artifacts when 16-bit data was read as 8-bit).

**Height scale:** In CPR RAW, each uint16 is **64×** the legacy vertical integer
used in LVL `ipos` / course lines (middle float ≈ `uint16 / 32`, and
`z = (int)(middle / 2)` ⇒ `z ≈ uint16 / 64`). JTraxx maps uint16 → legacy Z as
`uint16 >>> 6` (high byte 0 → use low byte only), then applies the same
`ALTITUDE_SCALE` as boxes and course segments.

## Object/course alignment on 16-bit CPR tracks

During testing, boxes/trucks and courses were initially “floating” above the
terrain. Root cause was that CPR SIT uses a different vertical divisor for the
`ipos` middle component when the track RAW is 16-bit:

- For classic MTM (8-bit) we use `z = middle / 2`.
- For CPR 16-bit RAW we must use `z = middle / 4` (and apply the same divisor
  when decoding `zFraction`).

After updating `PodTrackLoader` for CPR 16-bit tracks, objects/course segments
sit on the terrain correctly in the 3D viewport.

## Black/gray “bar” stripes fix

The black/gray bar artifact in textured terrain was traced to applying MTM-style
`LTE` lighting modulation on CPR 16-bit terrains. In JTraxx3 we now *skip* LTE
color modulation when `rawBytesPerCell == 2` (CPR 16-bit), removing the bar
artifact while keeping MTM behavior unchanged.

## Main differences vs Monster Truck Madness 2 (MTM2)

For Laguna Seca specifically, CPR tracks diverge from MTM2 in three main areas:

1. **SIT metadata / per-vehicle state**
   - CPR uses `vehicleFile` (race-car vehicle selection) instead of MTM2’s
     `truckFile`.
   - CPR adds state like `yourVehicleNumber`, `paceLaps`, brake bias, fuel,
     anti-roll-bar/weight-jacker/limiter values, plus per-vehicle fields such as
     `ap.pitTimer` and `performanceScalar`.

2. **Terrain representation**
   - CPR can store heights in **16-bit little-endian RAW** (2 bytes per cell),
     with a different vertical encoding than MTM2’s 8-bit byte heights.
   - Correct rendering requires using CPR’s 16-bit decoding rules (`uint16 >>> 6`)
     and using a different vertical divisor when importing `ipos`/course
     lines (`middle / 4`).
   - LTE lighting interpretation differs: applying MTM2-style LTE modulation on
     CPR 16-bit produces visible bar artifacts, so JTraxx3 skips LTE color
     modulation for CPR 16-bit terrains.

3. **Extra road layer**
   - CPR includes a dedicated `DATA\<terrain basename>.TRK` / `.TTX` road layer.
     This visible road surface is not represented as MTM2-style ground boxes.

## 3D viewport visibility / far-clip

With corrected CPR elevations, the 3D terrain could be clipped away by the
renderer’s perspective `farClipWorld`. JTraxx3 now computes a larger far clip
based on track XY extent and the maximum CPR elevation, restoring terrain
visibility.

## Extra road layer

The visible CPR-only road surface is not encoded as MTM ground boxes. In the
original Laguna POD, the special layer is `DATA\LAGUNA.TRK`, referenced by
convention from the terrain basename rather than explicitly listed in the LVL.

`DATA\LAGUNA.TRK` is a text file with:

- `CRaceTrack.trackCount`: `331`
- `CRaceTrack.trackBackground`: `laguna.raw`
- `CRaceTrack.scale`: `0.999987`
- `CRaceTrack.length`: `11816.639648`
- 331 repeated surface records.

Each surface record contains:

- `pointCount`: always `20` in Laguna.
- `segmentCount`: always `19` in Laguna.
- `curveFlag`: `0` or `1`.
- `p`: an anchor point.
- `type`: 19 segment material/shape types, observed values `0`, `1`, `2`.
- `plist`: 20 3D points across the road section.
- `!texture`: 19 texture rows. The first value is a texture table index; the
  remaining four values look like fixed-point texture coordinate data.
- `wallType`: 20 wall/collision flags, observed values `0` through `6`.
- `wallTexture`: 20 rows of four wall texture values.
- `h`: section normal vector.
- `pointOffset`: 20 lateral offsets.
- `!altitude`, `grade`, `%interpGrade`, `$width,interpWidth`, and
  `^heightOffset`.

The texture table is `DATA\LAGUNA.TTX`. In the sample it has 115 rows of
`RAW,flags` entries and points into the regular `ART` textures.

## JTraxx3 first slice

JTraxx3 now has a parsed domain representation for this CPR road layer:

- `TrackDocument.getRaceTrackSurfaces()`
- `TrackDocument.getRaceTrackTextures()`

The POD loader detects `DATA\<terrain basename>.TRK`, parses the 331 surface
records, parses the matching `DATA\<terrain basename>.TTX`, and hydrates road
textures into the normal texture collection when the referenced ART entries are
present.

**Scene browser:** Parsed CPR road surfaces appear under **Objects** as
`Road` / `CPR road #…` entries (same list as model boxes).

## JTraxx3 road rendering (Laguna Seca)

In the 3D viewport, the CPR road layer is now rendered as an extra textured
mesh by stitching lane strips between adjacent surface records’ `plist`
points. The road is drawn slightly above terrain to avoid Z-fighting.

Remaining work is mostly editor/selection and round-trip export:

- Add a “show/hide CPR road” toggle and selection/inspection support.
- Preserve the `TRK` layer when writing TXX / exporting POD (not yet done).
