# JTraxx

JTraxx is a Java-based track viewer and editor for games and level formats built on the Terminal Reality Incl. engine family. 

It is designed as a modern desktop tool for exploring, inspecting, converting, and editing TRI track and level content, with hardware rendering, asset extraction, and conversion tooling. Game files are read and written with [OpenPhotex](https://github.com/juanputrerasm/OpenPhotex).

JTraxx is based on an 3D MTM2 track editor called Traxx, the work of GuitarBill from SoftParts and RBIII. The files it writes and the results of its tools match Traxx 1.5.12; [docs/PARITY.md](docs/PARITY.md) lists every deliberate difference.

![JTraxx 0.7.5 showing the Monster Truck Madness 2 track Crazy '98 in 3D](docs/jtraxx_v075.jpg)

## Why this repository is public

JTraxx is published mainly for historical reasons. It began as a Java port of Traxx, then grew to read the levels of other Terminal Reality games, and what was learned here became the base of a family of later tools:

- [JSTrackViewer](https://github.com/juanputrerasm/JSTrackViewer): a track viewer for the browser
- [JSPod](https://github.com/juanputrerasm/JSPod): a POD archive editor for the browser
- [KPodman](https://github.com/juanputrerasm/KPodman): a `pod.ini` mounting utility for Windows
- The OpenMTM2 project: [OpenMTM2](https://github.com/juanputrerasm/OpenMTM2), an open-source Monster Truck Madness 2 for the web, and [OpenMetalCrush](https://github.com/juanputrerasm/OpenMetalCrush), its native version for Windows, Mac and Linux

The code is here so that anyone can see where those projects come from. JTraxx still works as a track editor, and version 0.7.5 completes the port of Traxx 1.5.12.

## Highlights

- Desktop UI for loading, viewing, and editing TRI-family track content
- Dual viewport workflow with perspective 3D and top-down map views
- OpenGL renderer with smooth light, fog, animated textures, water, sky, backdrops and arenas
- Track editing tools for terrain, textures, courses, objects, and ground boxes
- Import support for `.pod`, `.txx`, and `.sit` track sources
- Export flows for `.txx`, `.pod` files that the games load, viewport PNG, and extracted art/model assets
- Command-line utilities for rendering previews, listing POD contents, converting track sources, and inspecting pattern files
- Track viewing support across Monster Truck Madness 1 & 2, CART Precision Racing, Hellbender, Terminal Velocity, and Fury3 content families

## Main Features

### Desktop track viewer and editor

- Open track archives and working files directly in the desktop app
- Switch between 3D perspective and top-down map rendering
- Navigate with camera controls, zoom, saved locations, altitude lock, and grid controls
- Inspect track statistics, summary data, models, textures, patterns, palette data, and lighting
- Export the active viewport to PNG, or print it
- Help pages and a keyboard summary (F1)

### Editing workflows

- Create new blank tracks
- Edit terrain shape with brush tools, dimensions, curvature, orientation, and altitude controls
- Paint terrain textures with configurable paint width and height
- Edit race courses and extended course layouts
- Edit objects, track metadata, ground boxes, and arena-related settings
- Copy terrain as a bitmap and paste terrain back from the clipboard
- Undo and redo every edit
- Bake lighting with shadows, and generate terrain
- Cut pictures into textures, animate textures, and paint texture patterns and transitions
- Make an optimal palette for the track
- Optional autosave and recent-track support through persisted preferences
- Track editing is currently available for MTM1 and MTM2 tracks
- CART Precision Racing, Hellbender, Terminal Velocity, and Fury3 levels are currently view only

### Asset and packaging support

- Load tracks from `.pod`, `.txx`, and `.sit`
- Save editable work back to `.txx`
- `.txx` files are the binary track format used by Traxx
- Write a complete MTM1 or MTM2 `.pod`, after a check for missing parts
- Clone TrackEd `.sit` tracks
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
- Maven 3.9+ to build it
- A graphics card with OpenGL 3.3

### Build

```bash
mvn package
```

This makes one jar that runs on macOS, Windows and Linux. OpenPhotex for Java comes from `vendor/`; `scripts/vendor-openphotex.sh` refreshes it.

### Run the desktop app

```bash
java -jar target/jtraxx-0.7.5.jar
```

Open directly into the UI with an optional starting track:

```bash
java -jar target/jtraxx-0.7.5.jar --ui
java -jar target/jtraxx-0.7.5.jar --ui /path/to/track.pod
```

## Command-Line Usage

```text
java -jar target/jtraxx-0.7.5.jar [--ui [track.pod|track.txx]]
java -jar target/jtraxx-0.7.5.jar <track.pod|track.txx> [options]
```

Useful commands:

- `--track <index>`: select a track inside a POD archive
- `--render <pngPath>`: render a preview image to PNG
- `--view topdown|perspective`: choose render mode
- `--extract-assets <track.pod> <outputFolder>`: extract `ART` and `MODELS`
- `--list-pod <archive.pod>`: list archive entries
- `--inspect-patterns <patterns.txp>`: summarize pattern files
- `--save-txx <source> <output.txx>`: convert a supported source to `.txx`
- `--write-pod <source> <output.pod>`: write a supported source as a `.pod` for the game

## Project Layout

- `src/main/java/`: desktop app, renderers, editors, loaders, writers, and domain model
- `src/test/java/`: format, domain, and architecture tests
- `docs/`: reverse-engineering notes, architecture docs, format analysis, and performance investigations

## Community and References

- Main site: [mtm2.com](https://mtm2.com)
- Main reference page: [MTMG](https://www.mtm2.com/~mtmg/)
- Questions and community discussion: [forum.mtm2.com](https://forum.mtm2.com/)

## Development Notes

- Preferences are stored in `APPDATA/JTraxx/preferences.json` on Windows or `~/.jtraxx/preferences.json` elsewhere
- The renderer uses OpenGL 3.3 through LWJGL. It draws off screen and the picture is copied into the window

## Missing Features

- CART Precision Racing, Hellbender, Terminal Velocity, and Fury3 can be viewed, not edited
- Some Hellbender palette colors may still be incorrect
- The editors need broader testing; `docs/PARITY.md` has a list of what to check on screen
- Rendering has not been tested on Windows and Linux

## Status

JTraxx is already a substantial TRI track tooling project with desktop viewing, editing, conversion, extraction, and analysis in one workspace. The `docs/` directory captures deeper format research, architecture decisions, and ongoing restoration and performance work.
