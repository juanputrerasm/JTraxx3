# JTraxx3 and Traxx 1.5.12

JTraxx3 follows Traxx 1.5.0.12 (`main` of the Traxx repository): the files it writes and the results of its tools are
the same. This page lists every place where it differs on purpose, and what still has to be checked by eye.

## Files

| Subject | JTraxx3 |
|---|---|
| TXX saved by JTraxx3 0.7 or older | These have the track name and the comment swapped. The switch `-Djtraxx.txx.swappedStrings=true` reads them right. |
| Sound names | Matched without regard to case. |
| Textures with no art file | Shown with the track's palette. |
| Pictures that cannot be found | Shown as a black tile instead of whatever was in memory. |
| MTM1 fog files | A track's own fog map is kept. |
| Incomplete Track list | Lists everything that is missing, without Traxx's limit. |
| Positions with half a foot | Kept when a track is loaded. Traxx rounds them. |
| A texture named twice in a TEX file | Each entry keeps its own slot, with its picture. |
| Tracks opened from a POD | Animated textures, sounds, crushed models and the MIX, FOG and LTE files are read too. |
| Models | The magnify value is applied, and the frames of animated models are loaded. |
| Clone | Ramps and top-crush objects are kept. |
| Writing a track that came from a POD | Models and textures that nothing uses are left out, and entries follow Traxx's order, not the first POD's. |

## Picture

| Subject | JTraxx3 |
|---|---|
| Drawing | On the graphics card, with smooth light, fog and animated textures. |
| Model faces | One-sided, as the game draws them. |
| Cell diagonals | Alternate from cell to cell as in the game, and do not change with the view. |
| Water | Its edge is exact to the pixel. |
| Map | Ground boxes have their textures. |
| Outlines of the tools | Drawn over the picture, also where the ground hides them. |

## Editing

| Subject | JTraxx3 |
|---|---|
| Undo | Any number of steps, with redo. One brush stroke or one drag is one step. |
| Bumps | Each point gets its own random height. |
| Pasting ground that is not square | Keeps its shape. Traxx mixes up width and height. |
| Amplitude 0 with a curvature | Leaves the ground alone. |
| Negative slope | Does nothing, as in Traxx. |
| Flood Fill | Extra tool: only the cells connected to the chosen one. Replace works on the whole map, as in Traxx. |
| Deleting a texture | A transition that used it gets an empty place. Traxx puts another texture there. |
| Moving objects with the keys | They follow the ground. In Traxx they sink or float. |
| Pasting a checkpoint | It becomes the last one. In Traxx two checkpoints share a number. |
| Ground boxes | The top always stays above the bottom. |
| Ground box limit | The 2049th is refused with a message, as Traxx's list holds 2048. |
| View-only tracks | Things can be chosen and looked at, not changed. |

## Windows

| Subject | JTraxx3 |
|---|---|
| Lighting | Very steep slopes stay dark. In Traxx the number overflows and they turn bright. |
| Random Terrain | The preview has north at the top. |
| Optimal palette | Counts the textures of models as often as the models are used, and keeps the colors that Windows reserves. |
| Palette | Single colors can be changed. |
| Pictures | Any color depth can be loaded and pasted. Traxx takes only 256-color pictures. |
| Track Components | Cancel takes back everything, also textures that were loaded with a backdrop. Backdrop and music can be set to none. |
| Truck angle | Not rounded when it is left alone. |
| Purge models | Keeps the crushed models of top-crush objects and the frames of animated models. |
| Models | The list has no Copy and Paste; Traxx's left the textures behind. |
| Texture Transitions | A track can hold several, with names. A right click empties a place. |
| Texture animation | One frame can be removed. |
| Patterns | Can be renamed. |
| Raise/Lower, Speed Limit, Print | As in Traxx. There is no print preview of its own; the print window of the system has one on most systems. |
| Help | The text of Traxx 1.5.12, corrected where JTraxx3 works in another way. The page about ordering Traxx is left out. |

## To check on screen

The tests cover the formulas, the files and undo. These need a person.

- [ ] Open an MTM2 POD, an MTM1 track, and one track each of CPR, Terminal Velocity, Fury3 and Hellbender.
- [ ] Move around with the keys. The picture follows without stutter, on a high-resolution screen too.
- [ ] Zoom, and show and hide each item of the View list.
- [ ] Fog and animated textures. Animation has only been tested by its data.
- [ ] Terrain: each brush, Direct Edit, copy and paste.
- [ ] Textures: paint, choose an area, rotate, mirror, patterns and a transition.
- [ ] Course: insert, drag, reverse, and drag the trucks.
- [ ] Objects: drag, Shift+drag, the keys and the properties.
- [ ] Ground boxes: paint one face, change the heights.
- [ ] Textures, Models, Patterns and Texture Transitions stay open and follow edits, undo and opening another track.
- [ ] Cut up a picture from a paint program, and animate a texture.
- [ ] Print the view.
- [ ] Hide and show the bars (View, Bars). F1 opens the help.
- [ ] Right-click menus act on the place that was clicked.
- [ ] Save a TXX and open it in Traxx 1.5.12.
- [ ] Write a POD and drive it, in MTM1 and in MTM2.
- [ ] The picture on Windows and Linux.
