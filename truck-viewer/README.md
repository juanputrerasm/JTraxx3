# MTM2 Truck Viewer

This is a browser-only viewer for Monster Truck Madness 2 truck POD files. It reads a POD from local disk or a CORS-enabled URL, copies it into browser temp storage with OPFS, extracts the truck manifest and referenced assets, decodes TRI BIN meshes and RAW/ACT textures, and renders the assembled truck with Three.js.

## Run

Serve this folder over `http://localhost` or HTTPS. OPFS and module workers do not work reliably from `file://`.

Examples:

```powershell
py -m http.server 8080
```

Then open:

```text
http://localhost:8080/JTraxx3/truck-viewer/
```

## Current scope

- Local `.POD` load
- URL `.POD` load when the remote server allows CORS
- OPFS-backed temp extraction per session
- `TRUCK/*.TRK` text manifest parsing
- TRI static BIN decoding ported from JTraxx3 behavior
- RAW/ACT texture decoding with fallback palette support
- Static truck assembly with body, axle, four wheel placements, scrape-point markers, and viewer toggles

## Known limitations

- This workspace does not have Node.js, so the app is implemented as native ES modules instead of a bundled TypeScript build.
- Wheel variant selection is heuristic for `exe2`-style prefixes. Extra matching BINs are reported as warnings.
- No truck animation, audio playback, or full physics reverse engineering yet.
- Open the app over `http://localhost` or HTTPS. Running it from `file://` is not supported because browsers commonly block module imports, workers, and OPFS there.
