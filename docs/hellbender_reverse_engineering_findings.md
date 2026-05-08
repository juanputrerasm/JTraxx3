# Hellbender DEF/BIN Placement Reverse Engineering Findings

## Scope

This document summarizes the reverse engineering findings for object placement and rendering in the Hellbender branch of the TRI engine family.

The goal was to correctly reproduce:
- DEF object placement
- BIN model scaling
- HB-specific terrain/world positioning
- Height behavior
- Hidden/underground objects

---

# 1. Terrain Size

Unlike TV/Fury3, Hellbender maps are effectively:
- 128x128 terrain cells

This was confirmed by:
- RAW heightmap size
- Developer confirmation
- Placement behavior

Important:
- Do not hardcode 128x128
- Terrain dimensions should be inferred from RAW filesize
- Future implementations may support other sizes

---

# 2. DEF Coordinates

DEF placement coordinates are fixed-point values.

Typical values:

x=-23838640
y=4259840
z=-2360560

The coordinates are not directly usable world coordinates.

---

# 3. HB Ground Scale Difference

HB scale difference:

if (HELLBENDER)
    groundXZScale = 8;
else
    groundXZScale = 16;

Meaning:
- Hellbender world X/Z scale is half the TV/F3 scale

---

# 4. Coordinate Wrapping

HB placement coordinates can be negative.

Correct behavior requires:
- wrapping into terrain dimensions
- not clamping
- not converting negatives to positives incorrectly

This fixed:
- TV/F3 object clustering
- border stacking
- quadrant errors

---


# 5. DEF Y Is Fixed Point

DEF Y is fixed-point.

The correct raw conversion was ultimately found to be:

finalRawY = DEF_Y * 2

Then:

finalRenderedY = finalRawY * altitudeScale

This was the critical missing HB height rule.

Without the x2 conversion:
- visible objects appeared buried
- higher terrain made objects appear deeper underground

---

# 6. ALTITUDE SCALE

#define ALT_SCALE 128

groundYScale = (256 * ALT_SCALE)
groundY = (groundYScale / ALT_SCALE)

Effective render scaling observed:

renderedHeight = rawHeight * 3

The x3 render scale was already correct.

The missing part was:
- DEF_Y needing x2 before render scaling

---

# 7. Ground Box Findings

Ground boxes contain:
- lower
- upper
- midZ

Interpretation:
- lower = floor/base
- upper = top surface
- midZ = center

Important discovery:
Visible HB objects visually sit near groundBox upper values

However:
- adding groundBox heights directly was incorrect
- terrain snapping was incorrect
- fixed offsets were incorrect

Ground boxes were useful only for validating the missing Y scale.

---

# 8. Correct HB Height Formula

Final correct behavior:

finalRawY = DEF_Y * 2
finalRenderedY = finalRawY * altitudeScale

No:
- terrain snapping
- groundbox snapping
- arbitrary offsets

---

# 9. Model Anchor Findings

The model anchor/origin was investigated.

Findings:
- local model minZ = 0
- rendered bottom relative to anchor = 0

Meaning:
- models are authored correctly
- the anchor is already at the model bottom

Therefore:
- model anchors were NOT the source of burial issues

---

# 10. HB BaseZ Correction

TV/F3-style baseZ correction should NOT be applied to Hellbender.

Applying it caused:
- artificial burial
- incorrect vertical positioning

HB models should render without TV/F3 baseZ adjustments.

---

# 11. BIN Scaling issue

Initial symptom:
- some HB models appeared too large
- some too small

The issue was NOT:
- geometry divisor alone
- MRGL_MAGNIFY blocks alone

---

# 12. MRGL_MAGNIFY

typedef struct {
    int type;
    int power;
} magnifyStruct;

Type:
20

The scaling formula:

scale = (0x7fffffff / power) * 2;

The result is treated as:
- q16 fixed point

Vertex scaling is applied during decode.

---

# 13. BIN Parser Mistake

A major issue existed in BIN parsing (possible jtrfp bug).

The parser incorrectly:
- skipped the top-level magnify structure
- ignored the magnify power field

Correct behavior:
- detect top-level type 20
- read magnify power
- apply scaling during decode

This was the primary cause of incorrect HB model sizes.

---

# 14. Geometry Divisor

After fixing magnify parsing:
- models became enormous

The correct HB geometry divisor was ultimately:
4096

This produced correct overall object scale.

---

# 15. Underground Objects

Many HB DEF objects still appeared underground even after all transforms were fixed.

Examples:
- raw heights around -70
- -80
- -90
- -100

These grouped consistently by DEF definitions.

Important:
This behavior looked intentional.

---

# 16. Underground Objects Are Likely Intentional

Evidence suggests many underground placements are:
- hidden objects
- alternate states
- spawn-only entities
- tunnel/interior objects
- gameplay logic entities
- unused placements

NOT transform errors.

---

# 17. Strength Field

Observed loader behavior:
- only strength==0 was skipped

No additional parsed visibility flag was found.

Meaning:
- hidden/internal HB placements may use semantics not yet decoded

---

# 18. Recommended Editor Behavior

Recommended behavior for editors:

if finalRawY < 0:
    hide by default

But:
- keep the object loaded
- keep coordinates intact
- expose via debug/show-hidden toggle

This best matches visible in-game behavior.

---


# 19. Final HB Placement Summary

Correct HB behavior appears to be:

## X/Z

- fixed-point coordinates
- HB ground scale = 8
- proper wrapping
- no affine transforms
- no clamping

## Y

finalRawY = DEF_Y * 2
finalRenderedY = finalRawY * altitudeScale

## BIN Scale

- parse top-level magnify block
- apply q16 magnify scaling during decode
- geometry divisor = 4096

## Hidden Objects

- many negative-Y placements are intentional
- hide by default
- expose with debug toggle

---

# 20. Key Lessons

The biggest discoveries were:

1. HB terrain scale differs from TV/F3
2. DEF Y needed x2 conversion
3. HB does not use TV/F3 baseZ correction
4. The BIN parser was skipping the magnify structure
5. Negative underground placements are likely intentional data
