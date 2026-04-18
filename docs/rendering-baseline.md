# Rendering Baseline

`JTraxx3` adopts a pure Java software renderer as its baseline.

## Why Software Rendering

The legacy editor is not a generic 3D app. Its viewport behavior is tightly
bound to:

- palette-based 8-bit rendering
- custom terrain and object overlays
- fixed-function editor highlighting
- custom depth ordering and clipping
- MTM-specific texture and model semantics

Using a modern 3D engine would likely introduce mismatches in palette handling,
overlay composition, and exact editing behavior. For migration parity, a
purpose-built software renderer is the safer baseline.

## Legacy Inputs

The old rendering behavior is described by:

- `TrigEngine.h`
- `TexturePolyobj.h`
- `TextureDatabase.h`
- `Bitmap256.h`
- the `TraxxView*.cpp` call sites

The binary `.lib` files in `..\\Lib` are reference artifacts only. They are not
usable runtime dependencies for `JTraxx3`.

## Required Java Capabilities

The first renderer implementation should support:

- camera transforms and perspective projection
- terrain mesh generation
- terrain texture mapping
- water overlay drawing
- object and ground-box overlay drawing
- course and truck start overlays
- palette-aware frame generation to an image buffer

## Internal Boundary

The editor should depend on `render.api` interfaces only. That keeps future
backend replacement possible while making the first implementation explicitly
optimize for parity with the original editor.

## Reverse Engineering Position

Binary reverse engineering is not the default strategy.

Preferred order:

1. infer behavior from headers
2. infer behavior from call sites
3. compare outputs with the legacy binaries if needed
4. reverse engineer only where behavior cannot be recovered cleanly
