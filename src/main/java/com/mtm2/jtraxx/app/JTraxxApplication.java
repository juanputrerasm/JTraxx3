package com.mtm2.jtraxx.app;

import com.mtm2.jtraxx.domain.track.TrackModel;
import com.mtm2.jtraxx.domain.track.TrackDocument;
import com.mtm2.jtraxx.io.pod.PodArchiveTool;
import com.mtm2.jtraxx.io.pod.PodAssetExtractor;
import com.mtm2.jtraxx.io.podtrack.PodTrackExporter;
import com.mtm2.jtraxx.io.txp.TexturePattern;
import com.mtm2.jtraxx.io.txp.TexturePatternFile;
import com.mtm2.jtraxx.io.txp.TexturePatternFileCodec;
import com.mtm2.jtraxx.io.txx.TxxTrackWriter;
import com.mtm2.jtraxx.render.api.RenderFrame;
import com.mtm2.jtraxx.render.api.ViewportDefinition;
import com.mtm2.jtraxx.render.MapRenderers;
import com.mtm2.jtraxx.ui.TrackRaceTypeUi;
import com.mtm2.jtraxx.ui.window.JTraxxMainWindow;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import javax.imageio.ImageIO;

/**
 * Starts the editor, or runs one of the command-line tools.
 */
public final class JTraxxApplication {
    private static final TrackDocumentLoader TRACK_LOADER = new TrackDocumentLoader();

    private JTraxxApplication() {
    }

    public static void main(String[] args) {
        if (args.length < 1) {
            JTraxxMainWindow.launch(null);
            return;
        }

        try {
            if ("--help".equalsIgnoreCase(args[0]) || "-h".equalsIgnoreCase(args[0])) {
                printUsage();
                return;
            }
            if ("--ui".equalsIgnoreCase(args[0])) {
                JTraxxMainWindow.launch(args.length > 1 ? Path.of(args[1]) : null);
                return;
            }
            if ("--extract-assets".equalsIgnoreCase(args[0])) {
                if (args.length < 3) {
                    throw new IllegalArgumentException("Usage: --extract-assets <track.pod> <outputFolder>");
                }
                PodAssetExtractor.ExtractionResult result = new PodAssetExtractor()
                        .extractModelsAndArt(Path.of(args[1]), Path.of(args[2]));
                System.out.println("Extracted " + result.extractedEntries() + " ART/MODELS entries to "
                        + result.outputFolder());
                System.out.println("Skipped " + result.skippedEntries() + " entries; wrote "
                        + result.bytesWritten() + " bytes");
                return;
            }
            if ("--list-pod".equalsIgnoreCase(args[0])) {
                if (args.length < 2) {
                    throw new IllegalArgumentException("Usage: --list-pod <archive.pod>");
                }
                PodArchiveTool.PodListing listing = new PodArchiveTool().list(Path.of(args[1]));
                System.out.println("Comment: " + listing.comment());
                System.out.println("Entries: " + listing.entries().size() + ", bytes=" + listing.totalBytes());
                for (PodArchiveTool.ListingEntry entry : listing.entries()) {
                    System.out.println(entry.name() + "\t" + entry.length() + "\t@" + entry.offset());
                }
                return;
            }
            if ("--inspect-patterns".equalsIgnoreCase(args[0])) {
                if (args.length < 2) {
                    throw new IllegalArgumentException("Usage: --inspect-patterns <patterns.txp>");
                }
                TexturePatternFile patternFile = new TexturePatternFileCodec().read(Path.of(args[1]));
                System.out.println("Patterns: " + patternFile.getPatterns().size());
                for (int i = 0; i < Math.min(5, patternFile.getPatterns().size()); i++) {
                    TexturePattern pattern = patternFile.getPatterns().get(i);
                    System.out.println("#" + i + " " + pattern.getName() + " "
                            + pattern.getWidth() + "x" + pattern.getHeight()
                            + ", textures=" + pattern.getTextureNames().size());
                }
                return;
            }
            if ("--save-txx".equalsIgnoreCase(args[0])) {
                if (args.length < 3) {
                    throw new IllegalArgumentException("Usage: --save-txx <source.pod|source.txx|source.sit> <output.txx>");
                }
                TrackDocument document = TRACK_LOADER.load(Path.of(args[1]), 0);
                new TxxTrackWriter().write(document, Path.of(args[2]));
                System.out.println("Wrote " + args[2]);
                return;
            }
            if ("--write-pod".equalsIgnoreCase(args[0])) {
                if (args.length < 3) {
                    throw new IllegalArgumentException("Usage: --write-pod <source.pod|source.txx|source.sit> <output.pod>");
                }
                TrackDocument document = TRACK_LOADER.load(Path.of(args[1]), 0);
                new PodTrackExporter().write(document, Path.of(args[2])).forEach(System.err::println);
                System.out.println("Wrote " + args[2]);
                return;
            }
            CommandLineOptions options = CommandLineOptions.parse(args);
            Path source = options.source();
            TrackDocument document = TRACK_LOADER.load(source, options.trackIndex());

            if (options.renderOutput() != null) {
                ViewportDefinition viewport = createViewport(document, options);
                RenderFrame frame = MapRenderers.create()
                        .render(document, viewport);
                writePng(frame, options.renderOutput());
            }

            System.out.println(renderSummary(document, options.renderOutput()));
        } catch (Exception ex) {
            System.err.println("Import failed: " + ex.getMessage());
            ex.printStackTrace(System.err);
            System.exit(1);
        }
    }

    private static void printUsage() {
        System.out.println("""
                JTraxx - a tool for viewing and analyzing TRI tracks/levels/maps
                By Kmaster, based on the work of GuitarBill and RBIII.
                
                Usage: java -jar jtraxx.jar [--ui [track.pod|track.txx]]
                       java -jar jtraxx.jar <track.pod|track.txx> [options]
                  --track <index>     Select track index inside a POD archive
                  --render <pngPath>  Write a rendered preview PNG
                  --view <mode>       topdown or perspective
                  --width <pixels>    Preview width (default 512)
                  --height <pixels>   Preview height (default 512)
                  --zoom <factor>     Perspective zoom multiplier (default 1.0)
                  --terrain-mesh-step Render every N terrain cells in perspective
                  --grid-span <cells> Focus on a centered editor window (e.g. 64)
                  --center-x <world>  Override focused viewport center X
                  --center-y <world>  Override focused viewport center Y
                  --camera-x <world>  Perspective camera X
                  --camera-y <world>  Perspective camera Y
                  --camera-z <world>  Perspective camera Z
                  --yaw <degrees>     Perspective yaw
                  --pitch <degrees>   Perspective pitch
                  --fov <degrees>     Perspective field of view
                  --far <world>       Perspective far clip
                  --show-grid         Draw grid lines over the preview
                  --extract-assets <track.pod> <outputFolder>
                                      Extract ART and MODELS entries from a POD archive
                  --list-pod <archive.pod>
                                      List embedded POD entries
                  --inspect-patterns <patterns.txp>
                                      Print a summary of a Traxx pattern file
                  --save-txx <source> <output.txx>
                                      Load a track and write a Traxx working file
                  --write-pod <source> <output.pod>
                                      Load a track and write a POD for the game
                """);
    }

    private static String renderSummary(TrackDocument document, Path renderOutput) {
        long decodedModels = document.getModels().stream().filter(TrackModel::isGeometryDecoded).count();
        long populatedTrucks = document.getTrucks().stream()
                .filter(truck -> truck.getName() != null && !truck.getName().isBlank())
                .count();

        StringBuilder summary = new StringBuilder();
        summary.append("Imported ").append(document.getSourceName()).append(System.lineSeparator());
        summary.append("Origin: ").append(document.getTrackOrigin()).append(System.lineSeparator());
        summary.append("Track: ").append(document.getTrackName())
                .append(" / ")
                .append(document.getLocaleName())
                .append(System.lineSeparator());
        summary.append("Type: ").append(TrackRaceTypeUi.displayName(document))
                .append(", boxes=")
                .append(document.getBoxes().size())
                .append(", primaryCourseSegments=")
                .append(document.getPrimaryCourse().getSegments().size())
                .append(", extendedCourses=")
                .append(document.getExtendedCourses().size())
                .append(System.lineSeparator());
        summary.append("Textures: terrain=")
                .append(document.getTextures().size())
                .append(", model=")
                .append(document.getModelTextures().size())
                .append(", animated=")
                .append(document.getAnimatedTextures().size())
                .append(System.lineSeparator());
        summary.append("Models: total=")
                .append(document.getModels().size())
                .append(", decodedGeometry=")
                .append(decodedModels)
                .append(", backdrop=")
                .append(document.getBackdrop() != null ? document.getBackdrop().getName() : "<none>")
                .append(System.lineSeparator());
        summary.append("Terrain payloads: raw=")
                .append(document.getTerrain().getRawData() != null)
                .append(", clr=")
                .append(document.getTerrain().getClrData() != null)
                .append(", lte=")
                .append(document.getTerrain().getLteData() != null)
                .append(", fogMap=")
                .append(document.getFogMap() != null)
                .append(System.lineSeparator());
        summary.append("Trucks=").append(populatedTrucks)
                .append(", sounds=")
                .append(document.getSounds().size())
                .append(", groundBoxes=")
                .append(document.getGroundBoxes().size())
                .append(", flightTunnels=")
                .append((document.getTunnel() == null ? 0 : document.getTunnel().segments().size()))
                .append(", raceTrackSurfaces=")
                .append(document.getRaceTrackSurfaces().size())
                .append(", raceTrackTextures=")
                .append(document.getRaceTrackTextures().size())
                .append(", arena=")
                .append(document.getArena().isArena());
        if (renderOutput != null) {
            summary.append(System.lineSeparator()).append("Preview: ").append(renderOutput);
        }
        return summary.toString();
    }

    private static void writePng(RenderFrame frame, Path output) throws IOException {
        if (output.getParent() != null) {
            Files.createDirectories(output.getParent());
        }
        BufferedImage image = new BufferedImage(frame.pixelWidth(), frame.pixelHeight(), BufferedImage.TYPE_INT_ARGB);
        image.setRGB(0, 0, frame.pixelWidth(), frame.pixelHeight(), frame.argbPixels(), 0, frame.pixelWidth());
        ImageIO.write(image, "png", output.toFile());
    }

    private static ViewportDefinition createViewport(TrackDocument document, CommandLineOptions options) {
        if ("perspective".equalsIgnoreCase(options.viewMode())) {
            TrackViewSupport.PerspectiveDefaults defaults = TrackViewSupport.computePerspectiveDefaults(document);
            float baseFov = options.fovDegrees() != null ? options.fovDegrees() : defaults.fovDegrees();
            float zoomFactor = options.zoomFactor() != null ? options.zoomFactor() : 1.0f;
            float effectiveFov = clamp(baseFov / Math.max(0.1f, zoomFactor), 12.0f, 120.0f);
            return ViewportDefinition.perspective(
                    options.renderWidth(),
                    options.renderHeight(),
                    options.cameraX() != null ? options.cameraX() : defaults.cameraX(),
                    options.cameraY() != null ? options.cameraY() : defaults.cameraY(),
                    options.cameraZ() != null ? options.cameraZ() : defaults.cameraZ(),
                    options.yawDegrees() != null ? options.yawDegrees() : defaults.yawDegrees(),
                    options.pitchDegrees() != null ? options.pitchDegrees() : defaults.pitchDegrees(),
                    effectiveFov,
                    options.farClipWorld() != null ? options.farClipWorld() : defaults.farClipWorld(),
                    options.showGrid(),
                    options.terrainMeshStep() != null ? Math.max(1, options.terrainMeshStep()) : 1);
        }

        if (options.gridSpan() == null) {
            return options.showGrid()
                    ? ViewportDefinition.focusedOnGridSpan(
                            options.renderWidth(),
                            options.renderHeight(),
                            document.trackWorldExtent() / 2,
                            document.trackWorldExtent() / 2,
                            document.terrainGridCells(),
                            ViewportDefinition.TerrainDisplayMode.GRID_TEXTURED,
                            ViewportDefinition.EditorMode.FULL,
                            true,
                            true,
                            0,
                            true,
                            true,
                            true,
                            true,
                            true,
                            true,
                            true,
                            true,
                            ViewportDefinition.WaterRenderStyle.TEXTURED_TINT,
                            true,
                            -1,
                            ViewportDefinition.TerrainGridExtentMode.SQUARE_WORLD_AABB,
                            true,
                            false,
                            1.0f,
                            0)
                    : ViewportDefinition.fullTrack(options.renderWidth(), options.renderHeight());
        }

        int[] center = TrackViewSupport.computeSuggestedCenter(document);
        int centerX = options.centerX() != null ? options.centerX() : center[0];
        int centerY = options.centerY() != null ? options.centerY() : center[1];
        return ViewportDefinition.focusedOnGridSpan(
                options.renderWidth(),
                options.renderHeight(),
                centerX,
                centerY,
                options.gridSpan(),
                options.showGrid());
    }

    private record CommandLineOptions(
            Path source,
            int trackIndex,
            Path renderOutput,
            String viewMode,
            int renderWidth,
            int renderHeight,
            Integer gridSpan,
            Integer centerX,
            Integer centerY,
            Integer cameraX,
            Integer cameraY,
            Integer cameraZ,
            Float zoomFactor,
            Float yawDegrees,
            Float pitchDegrees,
            Float fovDegrees,
            Integer farClipWorld,
            Integer terrainMeshStep,
            boolean showGrid) {

        private static CommandLineOptions parse(String[] args) {
            Path source = null;
            int trackIndex = 0;
            Path renderOutput = null;
            String viewMode = "topdown";
            int renderWidth = 512;
            int renderHeight = 512;
            Integer gridSpan = null;
            Integer centerX = null;
            Integer centerY = null;
            Integer cameraX = null;
            Integer cameraY = null;
            Integer cameraZ = null;
            Float zoomFactor = null;
            Float yawDegrees = null;
            Float pitchDegrees = null;
            Float fovDegrees = null;
            Integer farClipWorld = null;
            Integer terrainMeshStep = null;
            boolean showGrid = false;

            for (int i = 0; i < args.length; i++) {
                switch (args[i]) {
                    case "--track" -> {
                        i++;
                        ensureValue(args, i, "--track");
                        trackIndex = Integer.parseInt(args[i]);
                    }
                    case "--render" -> {
                        i++;
                        ensureValue(args, i, "--render");
                        renderOutput = Path.of(args[i]);
                    }
                    case "--view" -> {
                        i++;
                        ensureValue(args, i, "--view");
                        viewMode = args[i];
                    }
                    case "--width" -> {
                        i++;
                        ensureValue(args, i, "--width");
                        renderWidth = Integer.parseInt(args[i]);
                    }
                    case "--height" -> {
                        i++;
                        ensureValue(args, i, "--height");
                        renderHeight = Integer.parseInt(args[i]);
                    }
                    case "--grid-span" -> {
                        i++;
                        ensureValue(args, i, "--grid-span");
                        gridSpan = Integer.parseInt(args[i]);
                    }
                    case "--center-x" -> {
                        i++;
                        ensureValue(args, i, "--center-x");
                        centerX = Integer.parseInt(args[i]);
                    }
                    case "--center-y" -> {
                        i++;
                        ensureValue(args, i, "--center-y");
                        centerY = Integer.parseInt(args[i]);
                    }
                    case "--camera-x" -> {
                        i++;
                        ensureValue(args, i, "--camera-x");
                        cameraX = Integer.parseInt(args[i]);
                    }
                    case "--camera-y" -> {
                        i++;
                        ensureValue(args, i, "--camera-y");
                        cameraY = Integer.parseInt(args[i]);
                    }
                    case "--camera-z" -> {
                        i++;
                        ensureValue(args, i, "--camera-z");
                        cameraZ = Integer.parseInt(args[i]);
                    }
                    case "--zoom" -> {
                        i++;
                        ensureValue(args, i, "--zoom");
                        zoomFactor = Float.parseFloat(args[i]);
                    }
                    case "--yaw" -> {
                        i++;
                        ensureValue(args, i, "--yaw");
                        yawDegrees = Float.parseFloat(args[i]);
                    }
                    case "--pitch" -> {
                        i++;
                        ensureValue(args, i, "--pitch");
                        pitchDegrees = Float.parseFloat(args[i]);
                    }
                    case "--fov" -> {
                        i++;
                        ensureValue(args, i, "--fov");
                        fovDegrees = Float.parseFloat(args[i]);
                    }
                    case "--far" -> {
                        i++;
                        ensureValue(args, i, "--far");
                        farClipWorld = Integer.parseInt(args[i]);
                    }
                    case "--terrain-mesh-step" -> {
                        i++;
                        ensureValue(args, i, "--terrain-mesh-step");
                        terrainMeshStep = Integer.parseInt(args[i]);
                    }
                    case "--show-grid" -> showGrid = true;
                    default -> {
                        if (source == null) {
                            source = Path.of(args[i]);
                        } else {
                            throw new IllegalArgumentException("Unexpected argument: " + args[i]);
                        }
                    }
                }
            }

            if (source == null) {
                throw new IllegalArgumentException("Missing import source file");
            }
            return new CommandLineOptions(
                    source,
                    trackIndex,
                    renderOutput,
                    viewMode,
                    renderWidth,
                    renderHeight,
                    gridSpan,
                    centerX,
                    centerY,
                    cameraX,
                    cameraY,
                    cameraZ,
                    zoomFactor,
                    yawDegrees,
                    pitchDegrees,
                    fovDegrees,
                    farClipWorld,
                    terrainMeshStep,
                    showGrid);
        }

        private static void ensureValue(String[] args, int index, String option) {
            if (index >= args.length) {
                throw new IllegalArgumentException("Missing value for " + option);
            }
        }
    }

    private static float clamp(float value, float min, float max) {
        if (value < min) {
            return min;
        }
        if (value > max) {
            return max;
        }
        return value;
    }
}
