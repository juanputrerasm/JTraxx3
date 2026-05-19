# JTraxx

JTraxx is a Java-based track viewer and editor for games and level formats built on the Terminal Reality Incl. engine family. 

It is designed as a modern desktop tool for exploring, inspecting, converting, and editing TRI track and level content, backed by in-repo format parsers, software rendering, asset extraction, and conversion tooling.

JTraxx is based on an 3D MTM2 track editor called Traxx, the work of GuitarBill from SoftParts and RBIII.

## Highlights

- Desktop UI for loading, viewing, and editing TRI-family track content
- Dual viewport workflow with perspective 3D and top-down map views
- Software renderer with terrain, object, course, water, shadow, and ground-box overlays
- Track editing tools for terrain, textures, courses, objects, and ground boxes
- Import support for `.pod`, `.txx`, and `.sit` track sources
- Export flows for `.txx`, single-track `.pod`, viewport PNG, and extracted art/model assets
- Command-line utilities for rendering previews, listing POD contents, converting track sources, and inspecting pattern files
- Track viewing support across Monster Truck Madness 1 & 2, CART Precision Racing, Hellbender, Terminal Velocity, and Fury3 content families

## Main Features

### Desktop track viewer and editor

- Open track archives and working files directly in the desktop app
- Switch between 3D perspective and top-down map rendering
- Navigate with camera controls, zoom, saved locations, altitude lock, and grid controls
- Inspect track statistics, summary data, models, textures, patterns, palette data, and lighting
- Export the active viewport to PNG

### Editing workflows

- Create new blank tracks
- Edit terrain shape with brush tools, dimensions, curvature, orientation, and altitude controls
- Paint terrain textures with configurable paint width and height
- Edit race courses and extended course layouts
- Edit objects, track metadata, ground boxes, and arena-related settings
- Copy terrain as a bitmap and paste terrain back from the clipboard
- Undo and redo editing operations
- Optional autosave and recent-track support through persisted preferences
- Track editing is currently available for MTM1 and MTM2 tracks
- CART Precision Racing, Hellbender, Terminal Velocity, and Fury3 levels are currently view only

### Asset and packaging support

- Load tracks from `.pod`, `.txx`, and `.sit`
- Save editable work back to `.txx`
- `.txx` files are the binary track format used by Traxx
- Package a track into a generated single-entry `.pod`
- Extract `ART` and `MODELS` content from POD archives
- Inspect and work with texture pattern (`.txp`) data
- Handle terrain, texture, palette, sound, model, backdrop, weather-mask, and ground-box data inside a unified track document

### Supported games and level families

- Racing games family
    - Monster Truck Madness
    - Monster Truck Madness 2
    - CART Precision Racing
- Flight games family
    - Hellbender
    - Terminal Velocity
    - Fury3

### TrackEd and Traxx compatibility

- Full compatibility with Traxx files.
- Compatible with TrackEd `.sit` files

## Getting Started

### Requirements

- Java 17+
- Maven 3.9+ recommended

### Build

```bash
mvn package
```

### Run the desktop app

```bash
java -jar target/jtraxx-0.7.0.jar
```

Open directly into the UI with an optional starting track:

```bash
java -jar target/jtraxx-0.7.0.jar --ui
java -jar target/jtraxx-0.7.0.jar --ui /path/to/track.pod
```

## Command-Line Usage

```text
java -jar target/jtraxx-0.7.0.jar [--ui [track.pod|track.txx]]
java -jar target/jtraxx-0.7.0.jar <track.pod|track.txx> [options]
```

Useful commands:

- `--track <index>`: select a track inside a POD archive
- `--render <pngPath>`: render a preview image to PNG
- `--view topdown|perspective`: choose render mode
- `--extract-assets <track.pod> <outputFolder>`: extract `ART` and `MODELS`
- `--list-pod <archive.pod>`: list archive entries
- `--inspect-patterns <patterns.txp>`: summarize pattern files
- `--save-txx <source> <output.txx>`: convert a supported source to `.txx`
- `--write-pod <source> <output.pod>`: package a supported source as a `.pod`

## Project Layout

- `src/main/java/`: desktop app, renderers, editors, loaders, writers, and domain model
- `src/test/java/`: format, domain, and architecture tests
- `docs/`: reverse-engineering notes, architecture docs, format analysis, and performance investigations
- `measurements/`: local profiling and GC/JFR artifacts

## Community and References

- Main site: [mtm2.com](https://mtm2.com)
- Main reference page: [MTMG](https://www.mtm2.com/~mtmg/)
- Questions and community discussion: [forum.mtm2.com](https://forum.mtm2.com/)

## Development Notes

- Preferences are stored in `APPDATA/JTraxx/preferences.json` on Windows or `~/.jtraxx/preferences.json` elsewhere
- The desktop renderer is implemented in software, not through a native graphics dependency

```bash
mvn -Pnative -DskipTests package
```

## Missing Features

- Authoring support for CART Precision Racing, Hellbender, Terminal Velocity, and Fury3 is still missing
- CART Precision Racing track walls are still missing
- Terminal Velocity, Fury3, and Hellbender tunnel support is still missing
- Some Hellbender palette colors are still incorrect
- The editors need broader testing
- Track viewing across the supported game families is done

## Status

JTraxx3 is already a substantial TRI track tooling project with desktop viewing, editing, conversion, extraction, and analysis in one workspace. The `docs/` directory captures deeper format research, architecture decisions, and ongoing restoration and performance work.
