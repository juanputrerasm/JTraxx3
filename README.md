# JTraxx

`JTraxx` is the planned Java 17 Maven rewrite inspired by the original Track editor for
Monster Truck Madness 1 and 2 called Traxx.

This project starts from a migration analysis of the legacy Visual C++ codebase
instead of a line-by-line translation. The goal is a 1:1 functional
replacement with:

- no native libraries
- no MFC or Win32 dependencies
- no pointer-driven design
- all Java code under `com.mtm2.jtraxx.*`

## Current Scope

The initial project skeleton captures the approved migration plan in code and
documentation:

- legacy architecture seams
- file classification rules
- target Java package structure
- software-renderer baseline for future implementation

## Project Layout

- `docs/legacy-seams.md`
- `docs/file-classification.md`
- `docs/target-architecture.md`
- `docs/rendering-baseline.md`
- `src/main/java/com/mtm2/jtraxx/...`

## Migration Principle

The old codebase is treated as a behavioral reference. `TrackPOD` and the
shared `Include` headers define the authoritative domain and file-format
semantics. Binary-only rendering libraries are treated as black-box reference
artifacts, not dependencies.
