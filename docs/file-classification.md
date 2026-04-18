# File Classification

Use this classification when selecting migration sources from the legacy tree.

## A. Native App Shell

Examples:

- `Traxx.*`
- `TraxxFrame.*`
- `StdAfx.*`
- `resource.h`
- `Traxx.rc`

Action:

- treat as behavioral reference only
- rebuild in Java UI, not by translation

## B. Editor Interaction And Viewport

Examples:

- `TraxxView*.cpp`
- `TraxxView.h`
- `TerrainAI.*`

Action:

- port concepts and workflows into `com.guitarbill.jtraxx3.editor`
- separate input handling from rendering

## C. Domain Model And File Formats

Examples:

- sibling `TrackPOD*.cpp/.h`
- shared `Include\\TrackPOD*.h`

Action:

- use as the authoritative domain and file-format source
- migrate into `domain.track` and `io.*`

## D. Rendering, Math, And Imaging Infrastructure

Examples:

- `TrigEngine`
- `TexturePolyobj`
- `TextureDatabase`
- `Bitmap256`

Action:

- reimplement in pure Java
- do not depend on legacy `.lib` binaries

## E. Dialog-Level Editor Features

Examples:

- `*Dlg.cpp`
- `*Dlg.h`
- `Options*.cpp`
- `Options*.h`

Action:

- mine for workflows, settings, and field semantics
- rebuild in Java UI only after domain and editor services exist

## F. Embedded Reference Data And Specs

Examples:

- `Standard\\*.h`
- `res\\*.bin`
- non-help notes under the sibling `TrackPOD` project

Action:

- preserve as reference inputs and format notes
- convert into documented fixtures or embedded resources later

## G. Excluded Content

Examples:

- `Help`
- `TRAXX.HLP`
- `JTraxx`
- `JTraxx2`

Action:

- exclude from migration source selection
- only consult when comparing behavior, never as the target architecture
