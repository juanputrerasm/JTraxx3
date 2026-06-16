# BinEdit vs JTraxx3 BIN Parser Notes

This document compares `BinEdit`'s legacy C++ BIN handling with the current JTraxx3
Java and `track-viewer` JavaScript decoders, with a focus on model geometry,
face-type semantics, UV decoding, and texture transparency behavior.

The goal is to identify format knowledge worth keeping in JTraxx3 first, then
later reusing in Three.js projects such as `JSTruckViewer` and
`track-viewer`.

## Scope

Compared sources:

- `BinEdit/source/BINModel.cpp`
- `BinEdit/source/HelperClasses.cpp`
- `BinEdit/source/HelperClasses.h`
- `BinEdit/source/Haus2.cpp`
- `BinEdit/source/Haus2View.cpp`
- `JTraxx3/src/main/java/com/mtm2/jtraxx/io/bin/TrackModelBinDecoder.java`
- `JTraxx3/src/main/java/com/mtm2/jtraxx/render/software/SoftwareModelRenderer.java`
- `JTraxx3/src/main/java/com/mtm2/jtraxx/render/software/SoftwareTextureSampler.java`
- `JTraxx3/track-viewer/src/worker/bin-decoder.js`
- `JTraxx3/track-viewer/src/worker/texture-decoder.js`
- `JTraxx3/track-viewer/src/scene.js`

## Executive Summary

JTraxx3 already has a broader low-level BIN token decoder than BinEdit in a few
areas: it recognizes more face tokens (`0x22`, `0x34`) and more non-face blocks
(`0x04`, `0x16`, `0x17`, `0x1F`, modern `0x1D` tails). That part should be kept.

The more important gap is semantic, not structural:

1. BinEdit preserves face type meaning. JTraxx3 mostly stores the face type but
   does not consistently use it to drive rendering behavior.
2. BinEdit treats transparent textured faces specially:
   - transparency is enabled only for face types `0x11` and `0x33`
   - texture alpha is derived from near-black texels, not from "all model
     textures always use palette index 0 as transparent"
3. BinEdit keeps extra per-face data that JTraxx3 drops:
   - solid-face color from `0x0A`
   - stored face normal
   - face magic / plane value
4. The Java software renderer and the JS Three.js renderer diverge from BinEdit
   in different ways:
   - Java currently applies cutout transparency too broadly to model textures
   - JS currently applies no model cutout transparency at all
   - JS also skips Java's origin-sensitive UV conversion rules

## What BinEdit Knows About BIN Faces

### Face type constants

BinEdit has explicit named meanings for these face types:

- `0x19` = ignore texture coordinates / solid-color face
- `0x0E` = Hellbender face type
- `0x18` = normal textured face
- `0x29` = shiny textured face
- `0x11` = transparent color #0 (MTM)
- `0x33` = transparent color #0 (MTM2)
- `0x00` = unknown face type placeholder in the editor

These names are wired into the UI and preserved as first-class face metadata,
not just opaque token values.

### Solid-color faces

BinEdit reads a preceding `0x0A` block as a face color and assigns it to the
next `0x19` face. Rendering then disables texturing and draws the polygon using
that stored RGB color.

JTraxx3 currently loses this information entirely. `TrackModelPolygon` has no
color field, and the Java/JS renderers fall back to generic fill colors when a
polygon has no texture.

### Stored face normal and magic

For each face, BinEdit keeps:

- the stored normal vector from the BIN record
- the "magic" integer that appears after the normal

It also recomputes a normal and can recompute the magic when saving.

JTraxx3 reads past these fields but discards them. Today it recomputes shading
from geometry only, which is fine for display, but it means format fidelity is
lower and round-trip editing would lose original face metadata.

### Duplicate-vertex cleanup inside a face

BinEdit removes duplicate vertex references while reading a face. If a corner
repeats a previous vertex, it shrinks the effective vertex count and can drop
degenerate faces.

JTraxx3 currently trusts the face payload as-is once indices validate. That is
usually fine, but BinEdit's cleanup logic is a useful guard against malformed or
editor-produced BIN data.

## Transparency: BinEdit's Real Behavior

This is the most useful finding for parity work.

### Texture alpha generation in BinEdit

BinEdit expands RAW palette pixels to RGBA and sets alpha to `0` when the texel
is nearly black:

- alpha `0` if `r < 9 && g < 9 && b < 9`
- alpha `255` otherwise

So the transparency test is not literally "palette index 0 only". It is a
render-time RGBA rule based on final palette color.

### When BinEdit actually uses that alpha

BinEdit only enables OpenGL alpha testing for face types:

- `0x11`
- `0x33`

That means transparent cutout behavior is face-type-gated, not global.

### Why this matters

Current JTraxx3 behavior differs in both renderers:

- Java `SoftwareTextureSampler` makes **all model textures** treat palette index
  `0` as transparent, regardless of face type.
- JS `texture-decoder.js` gives **all texels alpha 255**, and `scene.js` creates
  opaque materials, so transparent cutouts are not honored at all.

BinEdit's behavior sits between those two extremes and is likely the better
parity target:

- keep texture opaque by default
- only apply cutout rules on transparent face types
- use a color-based or designated-index rule proven against real assets

## UV Decoding Differences

### BinEdit

BinEdit converts raw face U/V values into normalized texture coordinates by
quantizing against the actual texture size:

- divisor `0x00FFFFFF`
- scale against `textureSize - 1`
- `floor(...)`
- clamp to `[0, 1]`

This effectively snaps BIN UVs onto discrete texel positions.

### JTraxx3 Java

Java keeps raw integer U/V values and converts them later in
`SoftwareModelRenderer`:

- TV / Hellbender paths use `u / 0xFF0000` and `v / 0xFF0000`
- legacy MTM-style paths use the upper 16 bits
- 64x64 textures get an extra texel bias adjustment

This is more nuanced than BinEdit and should be treated as the current
authoritative JTraxx3 render path.

### JTraxx3 JavaScript

`track-viewer/src/worker/bin-decoder.js` currently normalizes UVs with:

- `u / 0xFF0000`
- `v / 0xFF0000`

for every origin and every texture size.

That means JS is missing the Java renderer's:

- MTM high-16-bit path
- TV / Hellbender split behavior
- 64x64 texel bias handling

For future Three.js parity work, the JS viewer should copy the Java UV rules,
not the older BinEdit quantization.

## Animated Texture Handling

BinEdit fully interprets `0x1D` animated texture records:

- frame count
- frame delay converted to frame rate
- 32-byte frame names
- per-model animated texture identity

JTraxx3 Java preserves frame names from `0x1D` into
`animatedTextureNames` / `animatedTexturesSpec`, which is good, but it does not
currently expose the frame delay as model-level metadata.

The JS decoder only uses the first frame name as the current texture name and
collects referenced texture names for loading. It does not preserve timing or
animation structure in a reusable way.

## Non-Face Blocks

JTraxx3 is already ahead of BinEdit here.

### JTraxx3 decodes or safely skips more blocks

The Java and JS decoders explicitly handle:

- `0x02`
- `0x03`
- `0x04`
- `0x0D`
- `0x1D`
- `0x0A`
- `0x0C`
- `0x12`
- `0x14`
- `0x16`
- `0x17`
- `0x1F`
- mapped faces `0x11`, `0x18`, `0x22`, `0x29`, `0x33`, `0x34`, `0x0E`
- unmapped faces `0x05`, `0x19`, `0x06`, `0x0F`

BinEdit's main reader is more conservative and older:

- it knows the classic MTM-era tokens well
- it skips `0x03` and `0x17`
- it does not appear to parse newer mapped face tokens `0x22` / `0x34`
- it does not appear to parse unmapped `0x05` / `0x06` / `0x0F`
- it does not have JTraxx3's broader skip logic for `0x04`, `0x16`, `0x1F`

So the useful transfer from BinEdit is not "support more tokens"; JTraxx3
already has that. The useful transfer is preserving semantics for the tokens it
already reads.

## Metadata BinEdit Preserves That JTraxx3 Drops

Some of this comes from BinEdit's sidecar info system rather than the raw BIN
payload, but it is still relevant if JTraxx3 ever wants editor-grade parity.

### Preserved by BinEdit

- face groups
- vertex groups
- light metadata
- animated texture names in info files
- per-face solid color
- per-face stored normal
- per-face magic

### Missing in JTraxx3 model structures

Current `TrackModel` / `TrackModelPolygon` do not preserve:

- solid face color
- stored face normal
- face magic
- per-face transparency semantics beyond raw type integer
- vertex-normal block data from `0x03`

## Recommended JTraxx3-First Work

These are the format changes worth doing in JTraxx3 before touching Three.js
ports.

### 1. Extend `TrackModelPolygon`

Add fields for:

- `solidColorArgb` or `solidColorRgb`
- `storedNormalX`, `storedNormalY`, `storedNormalZ`
- `faceMagic`

Reason: this captures the missing format semantics without changing the existing
geometry pipeline yet.

### 2. Preserve face-type meaning in the Java renderer

Implement explicit face-type rendering rules in `SoftwareModelRenderer` and/or
`SoftwareTextureSampler`:

- `0x19`: render as solid color using the preceding `0x0A` block
- `0x11` / `0x33`: enable cutout transparency
- `0x18` / `0x29` / `0x0E` / others: keep opaque unless proven otherwise

Reason: this aligns JTraxx3 behavior more closely with BinEdit and avoids the
current "all model textures cut out on palette index 0" shortcut.

### 3. Replace global model-texture transparency shortcut

Current Java logic:

- model texture + palette index `0` => transparent

Suggested replacement:

- apply transparency only when the polygon face type calls for it
- evaluate whether the cutout test should be:
  - palette index `0`
  - near-black RGB like BinEdit
  - title-specific / game-specific rule

Reason: BinEdit strongly suggests transparency is a face semantic, not a
universal model-texture semantic.

### 4. Preserve animated texture timing metadata

Store `0x1D` timing fields in `TrackModel` or a dedicated animated-texture
record, not just the frame names.

Reason: later JS viewers will need that structure if model texture animation is
ever rendered properly.

### 5. Optionally preserve duplicate-corner cleanup

Port BinEdit's duplicate-vertex filtering during face decode or as a validation
pass.

Reason: safer handling of odd BINs and editor-authored models.

## Downstream Notes For `track-viewer` / Three.js

After JTraxx3 is updated, the JS path should copy Java's behavior, not invent a
third interpretation.

Planned parity targets:

- use the same face-type-driven transparency policy as Java
- preserve `solidColor` for `0x19` polygons
- port Java's origin-sensitive UV conversion rules
- preserve animated texture metadata instead of only texture names

## Suggested Implementation Order

1. Capture missing BIN semantics in Java data structures.
2. Update Java software rendering to use face types instead of global texture
   transparency.
3. Add a small model-viewer diagnostic panel showing face type counts, number of
   solid-color faces, and whether transparent-cutout faces are present.
4. Port the now-stable Java rules into `track-viewer` and `JSTruckViewer`.

## Bottom Line

BinEdit's most valuable contribution is not broader token coverage. JTraxx3
already has that. The valuable missing knowledge is:

- face types have real rendering semantics
- `0x19` carries a real solid color via `0x0A`
- transparent faces are gated by face type (`0x11` / `0x33`)
- BinEdit's texture alpha test is based on near-black texels, not a blanket
  transparency rule for every model texture

That is the part worth moving into JTraxx3 first, then reusing in the
Three.js-based viewers.
