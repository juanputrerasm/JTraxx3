package com.mtm2.jtraxx.render.software;

import com.mtm2.jtraxx.domain.track.TrackDocument;
import com.mtm2.jtraxx.domain.track.TrackDocument.TrackOrigin;
import com.mtm2.jtraxx.domain.track.TrackDocument.TrackBox;
import com.mtm2.jtraxx.domain.track.TrackDocument.TrackCourse;
import com.mtm2.jtraxx.domain.track.TrackDocument.TrackCourseSegment;
import com.mtm2.jtraxx.domain.track.TrackDocument.TrackGroundBox;
import com.mtm2.jtraxx.domain.track.TrackDocument.TrackModel;
import com.mtm2.jtraxx.domain.track.TrackDocument.TrackTexture;
import com.mtm2.jtraxx.domain.track.TrackDocument.TrackTruck;
import com.mtm2.jtraxx.domain.track.TrackModelPolygon;
import com.mtm2.jtraxx.domain.track.TrackModelVertex;
import com.mtm2.jtraxx.io.pod.TrackModelBinDecoder;
import com.mtm2.jtraxx.render.api.MapRenderer;
import com.mtm2.jtraxx.render.api.RenderFrame;
import com.mtm2.jtraxx.render.api.ViewportDefinition;
import java.util.Arrays;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * First-pass software renderer that supports both top-down preview mode and
 * a navigable perspective wireframe viewport.
 */
public final class SoftwareMapRenderer implements MapRenderer {
    private static final int LTE_STRIDE = 7;
    private static final float ALTITUDE_SCALE = 3.0f;
    /**
     * MTM/TXX POD meshes use {@code /64} from decoded vertex integers; Terminal-Reality flight POD models match
     * in-world scale when using {@code /128} (BIN vertices are effectively 16.16-style fixed point vs. the map).
     */
    private static final float FLIGHT_MODEL_VERTEX_GEOMETRY_DIVISOR = 128.0f;
    private static final float LEGACY_MODEL_VERTEX_GEOMETRY_DIVISOR = 64.0f;
    private static final float NEAR_CLIP = 32.0f;
    private static final int TOPDOWN_BACKGROUND_COLOR = 0xFF5A2A1A;
    private static final int GRID_COLOR = 0xA0FFFFFF;
    private static final int TRAXX_WIRE_GRID = 0xFF00CC44;
    private static final int TRAXX_WIRE_FILL = 0xFF000000;
    private static final int PRIMARY_COURSE_COLOR = 0xFFFF4040;
    private static final int EXTENDED_COURSE_COLOR = 0xFFFF66CC;
    private static final int BOX_COLOR = 0xFFFFFFFF;
    private static final int TRUCK_FILL = 0xFFFFFFFF;
    private static final int TRUCK_OUTLINE = 0xFFFF3030;
    private static final int TRUCK_TEXT = 0xFF000000;
    private static final int WATER_TINT = 0xFF2C6DFF;
    /** Flat-water grid line color (alpha blended over terrain at cell edges only; map / top-down). */
    private static final int FLAT_WATER_GRID_LINE = 0xFF4A8FD0;
    /** Bright horizontal water-plane grid (classic Traxx perspective). */
    private static final int FLAT_WATER_PLANE_GRID = 0xFF00CCFF;
    private static final int SKY_TOP = 0xFF24384D;
    private static final int SKY_BOTTOM = 0xFF62708A;
    private static final int TERRAIN_FILL_FALLBACK = 0xFF555555;
    private static final int TERRAIN_GRID_SUBTLE = 0x6090A0B0;
    private static final int MODEL_FILL = 0xFF444444;
    private static final int MODEL_WIREFRAME = 0xFFF5E287;
    private static final int MODEL_WIREFRAME_SELECTED = 0xFFFFFF5A;
    private static final int BUILDING_FILL = 0xFF54506A;
    private static final int BUILDING_WIREFRAME = 0xFFB8A2FF;
    private static final int DEFAULT_BOX_TOP = 0xFF8D42FF;
    private static final int DEFAULT_BOX_SIDE = 0xFF6A20C8;
    private static final int DEFAULT_BOX_BOTTOM = 0xFF3F0A80;
    private static final int DEFAULT_BOX_GRID = 0xFF9A4DFF;
    private static final int DEFAULT_BOX_GRID_SELECTED = 0xFFFFFF66;
    private static final int[] LEGACY_SYSTEM_COLORS = {
        0xFFE0E0E0, 0xFFA0A0A4, 0xFF808080, 0xFFFF0000, 0xFF00FF00,
        0xFFFFFF00, 0xFF0000FF, 0xFFFF00FF, 0xFF00FFFF, 0xFFFFFFFF
    };
    private static final Vec3 LIGHT_DIRECTION = new Vec3(-0.55f, 0.45f, 0.70f).normalize();
    private static final int[][] PRISM_FACES = {
        {0, 1, 2, 3},
        {4, 5, 6, 7},
        {0, 1, 5, 4},
        {1, 2, 6, 5},
        {2, 3, 7, 6},
        {3, 0, 4, 7}
    };
    private static final int[][] GROUND_BOX_SIDE_TRIANGLES = {
        {4, 5, 0}, {6, 7, 2}, {5, 6, 1}, {7, 4, 3},
        {5, 1, 0}, {7, 3, 2}, {6, 2, 1}, {4, 0, 3}
    };
    private static final int[] TEXTURE_ARGB_MISS = new int[0];
    private static final int VIEW_CULL_MARGIN = 48;
    private static final int TERRAIN_FRUSTUM_MARGIN = 8;
    /**
     * Perspective far clip is {@code gridSpan * GRID_CELL_SIZE} (grid-size slider 8–128), so
     * {@code diameterCells = 2 * farClip / GRID_CELL_SIZE} is at most 256. A threshold below that
     * (e.g. 88) made {@code ceil(diameterCells / threshold)} jump to 2 at grid span 45, merging 2×2
     * terrain cells into one quad. Keep coarsening for genuinely large draw distances only.
     */
    private static final float ADAPTIVE_TERRAIN_MESH_DIAMETER_THRESHOLD_CELLS = 256.0f;
    /** Camera-space Z slack so edge lines still pass depth test against rasterized triangles (interpolation mismatch). */
    private static final float GRID_LINE_DEPTH_EPSILON = 20.0f;

    private int[] topDownTerrainCachePixels;
    private long topDownTerrainCacheContentStamp;
    private int topDownTerrainCacheCenterX;
    private int topDownTerrainCacheCenterY;
    private int topDownTerrainCacheVisibleW;
    private int topDownTerrainCacheVisibleH;
    private int topDownTerrainCacheW = -1;
    private int topDownTerrainCacheH = -1;
    private ViewportDefinition.TerrainDisplayMode topDownTerrainCacheMode;
    private boolean topDownTerrainCacheShowWater;
    private ViewportDefinition.WaterRenderStyle topDownTerrainCacheWaterStyle;
    private float topDownTerrainCacheGamma = 1.0f;

    /** Set at the start of each {@link #render}; replaces the old fixed 256×256 assumption. */
    private int renderTerrainGridCells = 256;
    private int renderTrackWorldExtent = 256 * 64;

    private TrackDocument textureArgbDocument;
    private int textureArgbPaletteFingerprint;
    private final IdentityHashMap<TrackTexture, int[]> textureArgbByTexture = new IdentityHashMap<>();
    private final IdentityHashMap<TrackTexture, int[][]> terrainTexturePixelTablesByTexture = new IdentityHashMap<>();

    @Override
    public RenderFrame render(TrackDocument document, ViewportDefinition viewport) {
        int g = document.getTerrain().getGridSize();
        if (g < 8 || g > 2048) {
            g = 256;
        }
        renderTerrainGridCells = g;
        renderTrackWorldExtent = g * ViewportDefinition.GRID_CELL_SIZE;

        int width = Math.max(1, viewport.width());
        int height = Math.max(1, viewport.height());
        int[] pixels = new int[width * height];
        int[] palette = buildPalette(document);
        ensureTextureArgbCaches(document, palette);

        if (viewport.projectionMode() == ViewportDefinition.ProjectionMode.PERSPECTIVE) {
            renderPerspective(document, viewport, pixels, width, height, palette);
        } else {
            renderTopDown(document, viewport, palette, pixels, width, height);
        }

        applyDisplayGamma(pixels, viewport.displayGamma());
        return new RenderFrame(width, height, pixels);
    }

    /**
     * Clears cached per-texture ARGB tiles. Call after mutating {@link TrackTexture#getData()} in place
     * (e.g. palette remapping) so the next render recomputes samples.
     */
    public void invalidateTextureArgbCaches() {
        textureArgbByTexture.clear();
        terrainTexturePixelTablesByTexture.clear();
        textureArgbDocument = null;
        textureArgbPaletteFingerprint = 0;
        topDownTerrainCachePixels = null;
        topDownTerrainCacheContentStamp = 0L;
    }

    private static void applyDisplayGamma(int[] pixels, float gamma) {
        if (gamma <= 0.01f || Math.abs(gamma - 1.0f) < 0.001f) {
            return;
        }
        double invGamma = 1.0 / gamma;
        for (int i = 0; i < pixels.length; i++) {
            int p = pixels[i];
            int a = (p >>> 24) & 0xFF;
            int r = (p >> 16) & 0xFF;
            int g = (p >> 8) & 0xFF;
            int b = p & 0xFF;
            r = clamp255((int) Math.round(255.0 * Math.pow(r / 255.0, invGamma)));
            g = clamp255((int) Math.round(255.0 * Math.pow(g / 255.0, invGamma)));
            b = clamp255((int) Math.round(255.0 * Math.pow(b / 255.0, invGamma)));
            pixels[i] = (a << 24) | (r << 16) | (g << 8) | b;
        }
    }

    private static int clamp255(int v) {
        return Math.min(255, Math.max(0, v));
    }

    private void renderTopDown(
            TrackDocument document,
            ViewportDefinition viewport,
            int[] palette,
            int[] pixels,
            int width,
            int height) {
        Projection projection = Projection.fromViewport(viewport, width, height);
        long contentStamp = computeTrackVisualStamp(document);
        if (topDownTerrainCacheMatches(width, height, viewport, contentStamp)) {
            System.arraycopy(topDownTerrainCachePixels, 0, pixels, 0, pixels.length);
        } else {
            renderTerrainTopDown(document, viewport, palette, pixels, width, height, projection);
            if (topDownTerrainCachePixels == null || topDownTerrainCachePixels.length != pixels.length) {
                topDownTerrainCachePixels = new int[pixels.length];
            }
            System.arraycopy(pixels, 0, topDownTerrainCachePixels, 0, pixels.length);
            topDownTerrainCacheContentStamp = contentStamp;
            topDownTerrainCacheCenterX = viewport.centerWorldX();
            topDownTerrainCacheCenterY = viewport.centerWorldY();
            topDownTerrainCacheVisibleW = viewport.visibleWorldWidth();
            topDownTerrainCacheVisibleH = viewport.visibleWorldHeight();
            topDownTerrainCacheW = width;
            topDownTerrainCacheH = height;
            topDownTerrainCacheMode = viewport.terrainDisplayMode();
            topDownTerrainCacheShowWater = viewport.showWater();
            topDownTerrainCacheWaterStyle = viewport.waterRenderStyle();
            topDownTerrainCacheGamma = viewport.displayGamma();
        }
        if (showTerrainGrid(viewport)) {
            drawGridTopDown(pixels, width, height, projection);
        }
        renderRaceTrackLayerTopDown(document, viewport, palette, pixels, width, height, projection);
        renderCoursesTopDown(document, viewport, pixels, width, height, projection);
        if (viewport.showObjects()) {
            drawBoxesTopDown(document.getBoxes(), pixels, width, height, projection, viewport.selectedBoxIndex());
            drawTrucksTopDown(document.getTrucks(), pixels, width, height, projection);
        }
        if (viewport.showGroundBoxes()) {
            drawGroundBoxesTopDown(document.getGroundBoxes(), viewport, pixels, width, height, projection);
        }
    }

    private void renderPerspective(
            TrackDocument document,
            ViewportDefinition viewport,
            int[] pixels,
            int width,
            int height,
            int[] palette) {
        fillPerspectiveBackground(pixels, width, height);
        float[] depthBuffer = new float[width * height];
        Arrays.fill(depthBuffer, Float.POSITIVE_INFINITY);

        PerspectiveCamera camera = PerspectiveCamera.fromViewport(viewport, width, height);
        Map<String, Integer> modelTextureColors = buildRepresentativeTextureColors(document.getModelTextures(), palette);
        Map<String, TrackTexture> modelTexturesByName = indexTextures(document.getModelTextures());
        Map<String, Integer> terrainTextureColors = buildRepresentativeTextureColors(document.getTextures(), palette);

        if (viewport.showBackdrop()) {
            fillBackdropPerspective(
                    document,
                    pixels,
                    width,
                    height,
                    camera,
                    modelTextureColors,
                    modelTexturesByName,
                    palette,
                    modelVertexGeometryDivisor(document));
        }
        renderTerrainPerspective(document, viewport, pixels, depthBuffer, width, height, camera, palette);
        renderRaceTrackLayerPerspective(document, viewport, pixels, depthBuffer, width, height, camera, terrainTextureColors);
        if (viewport.showWater()
                && viewport.waterRenderStyle() == ViewportDefinition.WaterRenderStyle.FLAT_BLUE_GRID
                && document.getWaterLevel() > 0) {
            drawFlatWaterPlaneGridPerspective(document, viewport, pixels, depthBuffer, width, height, camera);
        }
        if (viewport.showObjects()) {
            fillBoxesPerspective(document, viewport, pixels, depthBuffer, width, height, camera, modelTextureColors, modelTexturesByName, palette);
        }
        if (viewport.showGroundBoxes()) {
            fillGroundBoxesPerspective(document, pixels, depthBuffer, width, height, camera, palette);
        }

        renderCoursesPerspective(document, viewport, pixels, width, height, camera);
        if (viewport.showObjects()) {
            drawBoxesPerspective(document, viewport, pixels, width, height, camera);
            drawTrucksPerspective(document.getTrucks(), pixels, width, height, camera);
        }
        if (viewport.showGroundBoxes()) {
            drawGroundBoxesPerspective(document.getGroundBoxes(), viewport, pixels, width, height, camera);
        }
    }

    private void fillBackdropPerspective(
            TrackDocument document,
            int[] pixels,
            int width,
            int height,
            PerspectiveCamera camera,
            Map<String, Integer> modelTextureColors,
            Map<String, TrackTexture> modelTexturesByName,
            int[] palette,
            float modelGeometryDivisor) {
        TrackModel backdrop = document.getBackdrop();
        if (backdrop == null || !backdrop.isGeometryDecoded() || backdrop.getPolygons().isEmpty()) {
            return;
        }

        Vec3[] transformed = new Vec3[backdrop.getVertices().size()];
        for (int i = 0; i < backdrop.getVertices().size(); i++) {
            transformed[i] = transformBackdropVertex(camera, backdrop.getVertices().get(i), modelGeometryDivisor);
        }
        float[] backdropDepth = new float[width * height];
        Arrays.fill(backdropDepth, Float.POSITIVE_INFINITY);

        for (TrackModelPolygon polygon : backdrop.getPolygons()) {
            int[] indices = polygon.vertexIndices();
            if (indices.length < 3) {
                continue;
            }

            Vec3[] world = new Vec3[indices.length];
            boolean valid = true;
            for (int i = 0; i < indices.length; i++) {
                int index = indices[i];
                if (index < 0 || index >= transformed.length) {
                    valid = false;
                    break;
                }
                world[i] = transformed[index];
            }
            if (!valid) {
                continue;
            }

            int baseColor = MODEL_FILL;
            TrackTexture texture = null;
            if (polygon.textureName() != null && !polygon.textureName().isBlank()) {
                baseColor = modelTextureColors.getOrDefault(normalizeName(polygon.textureName()), MODEL_FILL);
                texture = modelTexturesByName.get(normalizeName(polygon.textureName()));
            }
            int shaded = shadeFace(baseColor, world[0], world[1], world[2]);
            TextureCoordinate[] uv = polygonTextureCoordinates(polygon, texture);
            for (int i = 1; i < world.length - 1; i++) {
                if (texture != null && texture.getData() != null && uv != null && uv.length == world.length) {
                    fillWorldTexturedTriangle(
                            pixels,
                            backdropDepth,
                            width,
                            height,
                            camera,
                            world[0],
                            world[i],
                            world[i + 1],
                            uv[0],
                            uv[i],
                            uv[i + 1],
                            texture,
                            palette,
                            faceBrightness(world[0], world[1], world[2]),
                            false);
                } else {
                    fillWorldTriangle(pixels, backdropDepth, width, height, camera, world[0], world[i], world[i + 1], shaded);
                }
            }
        }
    }

    private void renderTerrainTopDown(
            TrackDocument document,
            ViewportDefinition viewport,
            int[] palette,
            int[] pixels,
            int width,
            int height,
            Projection projection) {
        byte[] raw = document.getTerrain().getRawData();
        byte[] clr = document.getTerrain().getClrData();
        byte[] lte = document.getTerrain().getLteData();

        for (int py = 0; py < height; py++) {
            int worldY = projection.pixelToWorldY(py);

            for (int px = 0; px < width; px++) {
                int worldX = projection.pixelToWorldX(px);
                if (!isTrackWorldCoordinate(worldX, worldY)) {
                    pixels[py * width + px] = TOPDOWN_BACKGROUND_COLOR;
                    continue;
                }

                int gx = clamp(worldX / ViewportDefinition.GRID_CELL_SIZE, 0, renderTerrainGridCells - 1);
                int gy = clamp(worldY / ViewportDefinition.GRID_CELL_SIZE, 0, renderTerrainGridCells - 1);
                int localX = worldX & (ViewportDefinition.GRID_CELL_SIZE - 1);
                int localY = worldY & (ViewportDefinition.GRID_CELL_SIZE - 1);

                int terrainIndex = gx + gy * renderTerrainGridCells;
                pixels[py * width + px] = usesTerrainTextures(viewport)
                        ? sampleTerrainColor(document, viewport, palette, raw, clr, lte, terrainIndex, localX, localY)
                        : terrainFillColor(document, viewport, palette, raw, clr, lte, terrainIndex);
            }
        }
    }

    private void renderTerrainPerspective(
            TrackDocument document,
            ViewportDefinition viewport,
            int[] pixels,
            float[] depthBuffer,
            int width,
            int height,
            PerspectiveCamera camera,
            int[] palette) {
        byte[] raw = document.getTerrain().getRawData();
        if (raw == null) {
            return;
        }

        byte[] clr = document.getTerrain().getClrData();
        byte[] lte = document.getTerrain().getLteData();
        int farClip = Math.max(ViewportDefinition.GRID_CELL_SIZE * 8, viewport.farClipWorld());
        int maxCell = renderTerrainGridCells - 1;
        int minGridX = clamp((viewport.cameraWorldX() - farClip) / ViewportDefinition.GRID_CELL_SIZE, 0, Math.max(0, maxCell - 1));
        int maxGridX = clamp((viewport.cameraWorldX() + farClip) / ViewportDefinition.GRID_CELL_SIZE, 1, maxCell);
        int minGridY = clamp((viewport.cameraWorldY() - farClip) / ViewportDefinition.GRID_CELL_SIZE, 0, Math.max(0, maxCell - 1));
        int maxGridY = clamp((viewport.cameraWorldY() + farClip) / ViewportDefinition.GRID_CELL_SIZE, 1, maxCell);
        boolean texturedTerrainQuads =
                usesTerrainTextures(viewport) && !document.getTextures().isEmpty() && clr != null;
        boolean drawGrid = showTerrainGrid(viewport);
        boolean needsPerCellTerrainMesh =
                texturedTerrainQuads || drawGrid;
        int meshStep = effectivePerspectiveTerrainMeshStep(viewport, farClip, needsPerCellTerrainMesh);
        int edgeColor = viewport.terrainDisplayMode() == ViewportDefinition.TerrainDisplayMode.GRID_ONLY
                ? TRAXX_WIRE_GRID
                : TERRAIN_GRID_SUBTLE;

        float camWorldX = viewport.cameraWorldX();
        float camWorldY = viewport.cameraWorldY();
        double farClipSq = (double) farClip * (double) farClip;

        for (int gy = minGridY; gy <= maxGridY; gy += meshStep) {
            for (int gx = minGridX; gx <= maxGridX; gx += meshStep) {
                if (viewport.terrainGridExtentMode() == ViewportDefinition.TerrainGridExtentMode.CIRCULAR_XY_RADIUS) {
                    float qx = (gx + meshStep * 0.5f) * ViewportDefinition.GRID_CELL_SIZE;
                    float qy = (gy + meshStep * 0.5f) * ViewportDefinition.GRID_CELL_SIZE;
                    float dx = qx - camWorldX;
                    float dy = qy - camWorldY;
                    if ((double) dx * dx + (double) dy * dy > farClipSq) {
                        continue;
                    }
                }
                Vec3 a = terrainPoint(document, raw, gx, gy);
                Vec3 b = terrainPoint(document, raw, Math.min(maxCell, gx + meshStep), gy);
                Vec3 c = terrainPoint(document, raw, gx, Math.min(maxCell, gy + meshStep));
                Vec3 d = terrainPoint(document, raw, Math.min(maxCell, gx + meshStep), Math.min(maxCell, gy + meshStep));
                if (!terrainQuadMayBeVisible(camera, a, b, c, d, width, height)) {
                    continue;
                }

                int terrainIndex = clamp(gx, 0, maxCell) + clamp(gy, 0, maxCell) * renderTerrainGridCells;
                int fillColor = viewport.terrainDisplayMode() == ViewportDefinition.TerrainDisplayMode.GRID_ONLY
                        ? TRAXX_WIRE_FILL
                        : terrainFillColor(document, viewport, palette, raw, clr, lte, terrainIndex);
                if (!usesTerrainTextures(viewport) || document.getTextures().isEmpty() || clr == null) {
                    fillWorldTriangle(pixels, depthBuffer, width, height, camera, a, b, d, fillColor);
                    fillWorldTriangle(pixels, depthBuffer, width, height, camera, a, d, c, fillColor);
                } else {
                    fillWorldTerrainTriangle(
                            pixels,
                            depthBuffer,
                            width,
                            height,
                            camera,
                            a,
                            b,
                            d,
                            document,
                            viewport,
                            palette,
                            raw,
                            clr,
                            lte);
                    fillWorldTerrainTriangle(
                            pixels,
                            depthBuffer,
                            width,
                            height,
                            camera,
                            a,
                            d,
                            c,
                            document,
                            viewport,
                            palette,
                            raw,
                            clr,
                            lte);
                }
                if (drawGrid) {
                    drawWorldLineDepthTested(pixels, depthBuffer, width, height, camera, a, b, edgeColor);
                    drawWorldLineDepthTested(pixels, depthBuffer, width, height, camera, b, d, edgeColor);
                    drawWorldLineDepthTested(pixels, depthBuffer, width, height, camera, d, c, edgeColor);
                    drawWorldLineDepthTested(pixels, depthBuffer, width, height, camera, c, a, edgeColor);
                }
            }
        }
    }

    /**
     * Classic Traxx-style water: a horizontal plane at the water altitude with a bright blue 64 WU grid,
     * depth-tested so terrain above the water occludes it.
     */
    private void drawFlatWaterPlaneGridPerspective(
            TrackDocument document,
            ViewportDefinition viewport,
            int[] pixels,
            float[] depthBuffer,
            int width,
            int height,
            PerspectiveCamera camera) {
        byte[] raw = document.getTerrain().getRawData();
        if (raw == null) {
            return;
        }
        int waterLevel = document.getWaterLevel();
        if (waterLevel <= 0) {
            return;
        }
        float waterZ = waterLevel * ALTITUDE_SCALE;
        int farClip = Math.max(ViewportDefinition.GRID_CELL_SIZE * 8, viewport.farClipWorld());
        int maxCell = renderTerrainGridCells - 1;
        int minGridX = clamp((viewport.cameraWorldX() - farClip) / ViewportDefinition.GRID_CELL_SIZE, 0, Math.max(0, maxCell - 1));
        int maxGridX = clamp((viewport.cameraWorldX() + farClip) / ViewportDefinition.GRID_CELL_SIZE, 1, maxCell);
        int minGridY = clamp((viewport.cameraWorldY() - farClip) / ViewportDefinition.GRID_CELL_SIZE, 0, Math.max(0, maxCell - 1));
        int maxGridY = clamp((viewport.cameraWorldY() + farClip) / ViewportDefinition.GRID_CELL_SIZE, 1, maxCell);
        float worldMax = renderTrackWorldExtent;
        float y0 = Math.max(0, minGridY * (float) ViewportDefinition.GRID_CELL_SIZE);
        float y1 = Math.min(worldMax, (maxGridY + 1) * (float) ViewportDefinition.GRID_CELL_SIZE);
        float x0 = Math.max(0, minGridX * (float) ViewportDefinition.GRID_CELL_SIZE);
        float x1 = Math.min(worldMax, (maxGridX + 1) * (float) ViewportDefinition.GRID_CELL_SIZE);

        for (int gx = minGridX; gx <= maxGridX + 1 && gx <= maxCell; gx++) {
            float wx = gx * (float) ViewportDefinition.GRID_CELL_SIZE;
            drawWorldLineDepthTested(
                    pixels, depthBuffer, width, height, camera,
                    new Vec3(wx, y0, waterZ), new Vec3(wx, y1, waterZ), FLAT_WATER_PLANE_GRID);
        }
        for (int gy = minGridY; gy <= maxGridY + 1 && gy <= maxCell; gy++) {
            float wy = gy * (float) ViewportDefinition.GRID_CELL_SIZE;
            drawWorldLineDepthTested(
                    pixels, depthBuffer, width, height, camera,
                    new Vec3(x0, wy, waterZ), new Vec3(x1, wy, waterZ), FLAT_WATER_PLANE_GRID);
        }
    }

    private int effectivePerspectiveTerrainMeshStep(
            ViewportDefinition viewport, int farClipWorld, boolean needsPerCellTerrainMesh) {
        int user = Math.max(1, viewport.terrainMeshStep());
        if (needsPerCellTerrainMesh && user <= 1) {
            // Adaptive coarsening merged multiple terrain cells into one quad. That breaks textured fills
            // (one CLR cell stretched) and wireframe / grid-overlay modes (grid lines only on merged bounds).
            return 1;
        }
        int farEff = Math.max(ViewportDefinition.GRID_CELL_SIZE * 8, farClipWorld);
        float diameterCells = (2.0f * farEff) / ViewportDefinition.GRID_CELL_SIZE;
        int adaptive = Math.max(1, (int) Math.ceil(diameterCells / ADAPTIVE_TERRAIN_MESH_DIAMETER_THRESHOLD_CELLS));
        float fovFactor = viewport.fovDegrees() / 60.0f;
        fovFactor = Math.min(1.35f, Math.max(0.5f, fovFactor));
        adaptive = Math.max(1, Math.round(adaptive * fovFactor));
        adaptive = Math.min(adaptive, 32);
        if (user <= 1) {
            return adaptive;
        }
        return Math.min(Math.max(user, adaptive), 32);
    }

    private boolean terrainQuadMayBeVisible(
            PerspectiveCamera camera,
            Vec3 a,
            Vec3 b,
            Vec3 c,
            Vec3 d,
            int screenWidth,
            int screenHeight) {
        float minX = Float.POSITIVE_INFINITY;
        float maxX = Float.NEGATIVE_INFINITY;
        float minY = Float.POSITIVE_INFINITY;
        float maxY = Float.NEGATIVE_INFINITY;
        int visibleCorners = 0;
        ProjectedVertex pa = camera.project(a);
        if (pa != null) {
            visibleCorners++;
            minX = Math.min(minX, pa.screenX());
            maxX = Math.max(maxX, pa.screenX());
            minY = Math.min(minY, pa.screenY());
            maxY = Math.max(maxY, pa.screenY());
        }
        ProjectedVertex pb = camera.project(b);
        if (pb != null) {
            visibleCorners++;
            minX = Math.min(minX, pb.screenX());
            maxX = Math.max(maxX, pb.screenX());
            minY = Math.min(minY, pb.screenY());
            maxY = Math.max(maxY, pb.screenY());
        }
        ProjectedVertex pc = camera.project(c);
        if (pc != null) {
            visibleCorners++;
            minX = Math.min(minX, pc.screenX());
            maxX = Math.max(maxX, pc.screenX());
            minY = Math.min(minY, pc.screenY());
            maxY = Math.max(maxY, pc.screenY());
        }
        ProjectedVertex pd = camera.project(d);
        if (pd != null) {
            visibleCorners++;
            minX = Math.min(minX, pd.screenX());
            maxX = Math.max(maxX, pd.screenX());
            minY = Math.min(minY, pd.screenY());
            maxY = Math.max(maxY, pd.screenY());
        }
        if (visibleCorners == 0) {
            return false;
        }
        if (visibleCorners < 4) {
            return true;
        }
        int m = TERRAIN_FRUSTUM_MARGIN;
        return !(maxX < -m || minX > screenWidth + m || maxY < -m || minY > screenHeight + m);
    }

    private boolean topDownTerrainCacheMatches(int width, int height, ViewportDefinition viewport, long contentStamp) {
        if (topDownTerrainCachePixels == null || topDownTerrainCachePixels.length != width * height) {
            return false;
        }
        if (topDownTerrainCacheW != width || topDownTerrainCacheH != height) {
            return false;
        }
        if (topDownTerrainCacheCenterX != viewport.centerWorldX() || topDownTerrainCacheCenterY != viewport.centerWorldY()) {
            return false;
        }
        if (topDownTerrainCacheVisibleW != viewport.visibleWorldWidth() || topDownTerrainCacheVisibleH != viewport.visibleWorldHeight()) {
            return false;
        }
        if (topDownTerrainCacheMode != viewport.terrainDisplayMode()) {
            return false;
        }
        if (topDownTerrainCacheShowWater != viewport.showWater()) {
            return false;
        }
        if (topDownTerrainCacheWaterStyle != viewport.waterRenderStyle()) {
            return false;
        }
        if (Float.compare(topDownTerrainCacheGamma, viewport.displayGamma()) != 0) {
            return false;
        }
        return topDownTerrainCacheContentStamp == contentStamp;
    }

    private long computeTrackVisualStamp(TrackDocument document) {
        long h = 1;
        h = h * 31 + document.getWaterLevel();
        byte[] act = document.getPalette().getActData();
        h = h * 31 + (act == null ? 0 : Arrays.hashCode(act));
        byte[] raw = document.getTerrain().getRawData();
        h = h * 31 + (raw == null ? 0 : Arrays.hashCode(raw));
        byte[] clr = document.getTerrain().getClrData();
        h = h * 31 + (clr == null ? 0 : Arrays.hashCode(clr));
        byte[] lte = document.getTerrain().getLteData();
        h = h * 31 + (lte == null ? 0 : Arrays.hashCode(lte));
        h = h * 31 + document.getTerrain().getGridSize();
        h = h * 31 + document.getTerrain().getRawBytesPerCell();
        h = h * 31 + document.getTerrain().getClrBytesPerCell();
        h = h * 31 + document.getTextures().size();
        for (TrackTexture texture : document.getTextures()) {
            h = h * 31 + System.identityHashCode(texture);
            byte[] data = texture.getData();
            h = h * 31 + (data == null ? 0 : data.length);
        }
        h = h * 31 + document.getModelTextures().size();
        for (TrackTexture texture : document.getModelTextures()) {
            h = h * 31 + System.identityHashCode(texture);
            byte[] data = texture.getData();
            h = h * 31 + (data == null ? 0 : data.length);
        }
        return h;
    }

    private void ensureTextureArgbCaches(TrackDocument document, int[] palette) {
        int fingerprint = texturePaletteFingerprint(document.getPalette().getActData(), palette);
        if (document != textureArgbDocument || fingerprint != textureArgbPaletteFingerprint) {
            textureArgbByTexture.clear();
            terrainTexturePixelTablesByTexture.clear();
            textureArgbDocument = document;
            textureArgbPaletteFingerprint = fingerprint;
        }
        for (TrackTexture texture : document.getTextures()) {
            cacheTextureArgb(texture, palette);
        }
        for (TrackTexture texture : document.getModelTextures()) {
            cacheTextureArgb(texture, palette);
        }
    }

    private static int texturePaletteFingerprint(byte[] actData, int[] palette) {
        if (actData != null) {
            return Arrays.hashCode(actData);
        }
        return Arrays.hashCode(palette);
    }

    private void cacheTextureArgb(TrackTexture texture, int[] palette) {
        if (texture == null || textureArgbByTexture.containsKey(texture)) {
            return;
        }
        byte[] data = texture.getData();
        int width = texture.getWidth();
        int height = texture.getHeight();
        if (data == null || width < 1 || height < 1 || data.length < width * height) {
            textureArgbByTexture.put(texture, TEXTURE_ARGB_MISS);
            return;
        }
        int[] argb = new int[width * height];
        for (int i = 0; i < width * height; i++) {
            int paletteIndex = Byte.toUnsignedInt(data[i]);
            argb[i] = palette[clamp(paletteIndex, 0, palette.length - 1)];
        }
        textureArgbByTexture.put(texture, argb);
    }

    private int[] getCachedTextureArgb(TrackTexture texture) {
        int[] argb = textureArgbByTexture.get(texture);
        if (argb == null || argb == TEXTURE_ARGB_MISS) {
            return null;
        }
        return argb;
    }

    private void renderCoursesTopDown(
            TrackDocument document,
            ViewportDefinition viewport,
            int[] pixels,
            int width,
            int height,
            Projection projection) {
        if (!viewport.showCourses()) {
            return;
        }
        if (shouldDrawCourse(viewport, 0)) {
            drawCourseTopDown(document.getPrimaryCourse(), pixels, width, height, projection, PRIMARY_COURSE_COLOR, 0);
        }
        for (int i = 0; i < document.getExtendedCourses().size(); i++) {
            int courseNumber = i + 1;
            if (shouldDrawCourse(viewport, courseNumber)) {
                drawCourseTopDown(document.getExtendedCourses().get(i), pixels, width, height, projection, EXTENDED_COURSE_COLOR, courseNumber);
            }
        }
    }

    private void renderCoursesPerspective(
            TrackDocument document,
            ViewportDefinition viewport,
            int[] pixels,
            int width,
            int height,
            PerspectiveCamera camera) {
        if (!viewport.showCourses()) {
            return;
        }
        if (shouldDrawCourse(viewport, 0)) {
            drawCoursePerspective(document.getPrimaryCourse(), pixels, width, height, camera, PRIMARY_COURSE_COLOR, 0);
        }
        for (int i = 0; i < document.getExtendedCourses().size(); i++) {
            int courseNumber = i + 1;
            if (shouldDrawCourse(viewport, courseNumber)) {
                drawCoursePerspective(document.getExtendedCourses().get(i), pixels, width, height, camera, EXTENDED_COURSE_COLOR, courseNumber);
            }
        }
    }

    private boolean shouldDrawCourse(ViewportDefinition viewport, int courseNumber) {
        if (!viewport.showCourses()) {
            return false;
        }
        if (viewport.editorMode() == ViewportDefinition.EditorMode.COURSE) {
            return courseNumber == viewport.selectedCourseIndex()
                    || (courseNumber == 0 && viewport.alwaysShowMainCourse());
        }
        return courseNumber == 0 && viewport.alwaysShowMainCourse();
    }

    private void drawCourseTopDown(
            TrackCourse course,
            int[] pixels,
            int width,
            int height,
            Projection projection,
            int color,
            int courseNumber) {
        int segmentNumber = 1;
        for (TrackCourseSegment segment : course.getSegments()) {
            drawLine(
                    pixels,
                    width,
                    height,
                    projection.worldToPixelX(segment.getStart()[0]),
                    projection.worldToPixelY(segment.getStart()[1]),
                    projection.worldToPixelX(segment.getEnd()[0]),
                    projection.worldToPixelY(segment.getEnd()[1]),
                    color);
            drawDisc(
                    pixels,
                    width,
                    height,
                    projection.worldToPixelX(segment.getStart()[0]),
                    projection.worldToPixelY(segment.getStart()[1]),
                    2,
                    color);
            int endX = projection.worldToPixelX(segment.getEnd()[0]);
            int endY = projection.worldToPixelY(segment.getEnd()[1]);
            drawDisc(pixels, width, height, endX, endY, 5, 0xC0000000);
            drawCenteredText(
                    pixels,
                    width,
                    height,
                    endX,
                    endY,
                    Integer.toString(segmentNumber),
                    0xFFFFFFFF);
            segmentNumber++;
        }
    }

    private void drawCoursePerspective(
            TrackCourse course,
            int[] pixels,
            int width,
            int height,
            PerspectiveCamera camera,
            int color,
            int courseNumber) {
        int segmentNumber = 1;
        for (TrackCourseSegment segment : course.getSegments()) {
            Vec3 a = new Vec3(segment.getStart()[0], segment.getStart()[1], ALTITUDE_SCALE * segment.getStart()[2] + 6.0f);
            Vec3 b = new Vec3(segment.getEnd()[0], segment.getEnd()[1], ALTITUDE_SCALE * segment.getEnd()[2] + 6.0f);
            drawWorldLine(pixels, width, height, camera, a, b, color);
            Vec3 end = new Vec3(segment.getEnd()[0], segment.getEnd()[1], ALTITUDE_SCALE * segment.getEnd()[2] + 12.0f);
            drawWorldText(pixels, width, height, camera, end, Integer.toString(segmentNumber), 0xFFFFFFFF);
            segmentNumber++;
        }
    }

    private void drawBoxesTopDown(List<TrackBox> boxes, int[] pixels, int width, int height, Projection projection, int selectedBoxIndex) {
        for (int i = 0; i < boxes.size(); i++) {
            TrackBox box = boxes.get(i);
            int[] position = box.getPosition();
            int color = i == selectedBoxIndex ? MODEL_WIREFRAME_SELECTED : (box.getType() == 99 ? 0xFFFFA500 : BOX_COLOR);
            drawDisc(
                    pixels,
                    width,
                    height,
                    projection.worldToPixelX(position[0]),
                    projection.worldToPixelY(position[1]),
                    2,
                    color);
        }
    }

    private void drawGroundBoxesTopDown(
            List<TrackGroundBox> groundBoxes,
            ViewportDefinition viewport,
            int[] pixels,
            int width,
            int height,
            Projection projection) {
        for (TrackGroundBox groundBox : groundBoxes) {
            int minX = projection.worldToPixelX(groundBox.getX() * ViewportDefinition.GRID_CELL_SIZE);
            int maxX = projection.worldToPixelX((groundBox.getX() + groundBox.getWidth()) * ViewportDefinition.GRID_CELL_SIZE);
            int minY = projection.worldToPixelY((groundBox.getY() + groundBox.getHeight()) * ViewportDefinition.GRID_CELL_SIZE);
            int maxY = projection.worldToPixelY(groundBox.getY() * ViewportDefinition.GRID_CELL_SIZE);
            int x = Math.min(minX, maxX);
            int y = Math.min(minY, maxY);
            int rw = Math.abs(maxX - minX);
            int rh = Math.abs(maxY - minY);
            if (viewport.showGroundBoxGrid()) {
                drawRect(pixels, width, height, x, y, rw, rh, BUILDING_WIREFRAME);
            } else {
                fillRectBlend(pixels, width, height, x, y, rw, rh, BUILDING_FILL, 0.22f);
            }
        }
    }

    private void fillRectBlend(int[] pixels, int width, int height, int x, int y, int rw, int rh, int fillArgb, float alpha) {
        int x1 = clamp(x, 0, width - 1);
        int y1 = clamp(y, 0, height - 1);
        int x2 = clamp(x + rw, 0, width - 1);
        int y2 = clamp(y + rh, 0, height - 1);
        for (int py = y1; py <= y2; py++) {
            for (int px = x1; px <= x2; px++) {
                int i = py * width + px;
                pixels[i] = blend(pixels[i], fillArgb, alpha);
            }
        }
    }

    private void drawBoxesPerspective(
            TrackDocument document,
            ViewportDefinition viewport,
            int[] pixels,
            int width,
            int height,
            PerspectiveCamera camera) {
        float modelGeometryDivisor = modelVertexGeometryDivisor(document);
        Map<String, TrackModel> modelsByName = indexModels(document.getModels());
        for (int i = 0; i < document.getBoxes().size(); i++) {
            TrackBox box = document.getBoxes().get(i);
            if (!worldBoundsIntersectScreen(camera, buildBoxPrism(box), width, height)) {
                continue;
            }

            TrackModel model = findModelForBox(modelsByName, box);
            boolean selected = i == viewport.selectedBoxIndex();
            if (!viewport.showColliderBoxes() && isDefaultBox(model, box) && !selected) {
                continue;
            }
            if (!viewport.showModelGrid() && !selected) {
                continue;
            }
            int wireColor = selected ? MODEL_WIREFRAME_SELECTED : MODEL_WIREFRAME;
            if (model != null && model.isGeometryDecoded() && !model.getPolygons().isEmpty()) {
                drawModelBoxWireframe(model, box, pixels, width, height, camera, wireColor, modelGeometryDivisor);
            } else {
                int defaultColor = isDefaultBox(model, box) ? (selected ? DEFAULT_BOX_GRID_SELECTED : DEFAULT_BOX_GRID) : wireColor;
                drawPrismWireframe(buildBoxPrism(box), pixels, width, height, camera, defaultColor);
                if (selected && isDefaultBox(model, box) && viewport.showSelectionText()) {
                    drawWorldText(
                            pixels,
                            width,
                            height,
                            camera,
                            new Vec3(box.getPosition()[0], box.getPosition()[1], box.getPosition()[2] * ALTITUDE_SCALE),
                            "BOX",
                            DEFAULT_BOX_GRID);
                }
            }
        }
    }

    private void fillBoxesPerspective(
            TrackDocument document,
            ViewportDefinition viewport,
            int[] pixels,
            float[] depthBuffer,
            int width,
            int height,
            PerspectiveCamera camera,
            Map<String, Integer> modelTextureColors,
            Map<String, TrackTexture> modelTexturesByName,
            int[] palette) {
        float modelGeometryDivisor = modelVertexGeometryDivisor(document);
        Map<String, TrackModel> modelsByName = indexModels(document.getModels());
        for (int i = 0; i < document.getBoxes().size(); i++) {
            TrackBox box = document.getBoxes().get(i);
            if (!worldBoundsIntersectScreen(camera, buildBoxPrism(box), width, height)) {
                continue;
            }

            TrackModel model = findModelForBox(modelsByName, box);
            if (model != null && model.isGeometryDecoded() && !model.getPolygons().isEmpty()) {
                fillModelBox(
                        model,
                        box,
                        pixels,
                        depthBuffer,
                        width,
                        height,
                        camera,
                        modelTextureColors,
                        modelTexturesByName,
                        palette,
                        modelGeometryDivisor);
            } else {
                if (!viewport.showColliderBoxes() && isDefaultBox(model, box)) {
                    continue;
                }
                if (isDefaultBox(model, box)) {
                    fillDefaultBox(buildBoxPrism(box), pixels, depthBuffer, width, height, camera);
                } else {
                    int fillColor = box.getType() == 99 ? 0xFF8B5A1E : MODEL_FILL;
                    fillPrism(buildBoxPrism(box), fillColor, pixels, depthBuffer, width, height, camera);
                }
            }
        }
    }

    private void drawGroundBoxesPerspective(
            List<TrackGroundBox> groundBoxes,
            ViewportDefinition viewport,
            int[] pixels,
            int width,
            int height,
            PerspectiveCamera camera) {
        if (!viewport.showGroundBoxGrid()) {
            return;
        }
        for (TrackGroundBox groundBox : groundBoxes) {
            if (!worldBoundsIntersectScreen(camera, buildGroundBoxVertices(groundBox), width, height)) {
                continue;
            }
            drawPrismWireframe(buildGroundBoxVertices(groundBox), pixels, width, height, camera, BUILDING_WIREFRAME);
        }
    }

    private void fillGroundBoxesPerspective(
            TrackDocument document,
            int[] pixels,
            float[] depthBuffer,
            int width,
            int height,
            PerspectiveCamera camera,
            int[] palette) {
        for (TrackGroundBox groundBox : document.getGroundBoxes()) {
            if (!worldBoundsIntersectScreen(camera, buildGroundBoxVertices(groundBox), width, height)) {
                continue;
            }
            fillGroundBox(document, groundBox, pixels, depthBuffer, width, height, camera, palette);
        }
    }

    private void drawTrucksTopDown(List<TrackTruck> trucks, int[] pixels, int width, int height, Projection projection) {
        for (int i = 0; i < trucks.size(); i++) {
            TrackTruck truck = trucks.get(i);
            if (i == 0 || truck.getName() == null || truck.getName().isBlank()) {
                continue;
            }
            int[] position = truck.getPosition();
            drawTruckMarkerTopDown(
                    pixels,
                    width,
                    height,
                    projection.worldToPixelX(position[0]),
                    projection.worldToPixelY(position[1]),
                    truck.getPsi(),
                    Integer.toString(i));
        }
    }

    private void drawTrucksPerspective(
            List<TrackTruck> trucks,
            int[] pixels,
            int width,
            int height,
            PerspectiveCamera camera) {
        for (int i = 0; i < trucks.size(); i++) {
            TrackTruck truck = trucks.get(i);
            if (i == 0 || truck.getName() == null || truck.getName().isBlank()) {
                continue;
            }
            Vec3 base = new Vec3(
                    truck.getPosition()[0],
                    truck.getPosition()[1],
                    ALTITUDE_SCALE * truck.getPosition()[2] + 4.0f);
            float heading = truck.getPsi() + (float) Math.PI;
            Vec3 tip = base.add(rotateZ(new Vec3(0.0f, 40.0f, 0.0f), heading));
            Vec3 left = base.add(rotateZ(new Vec3(-18.0f, -14.0f, 0.0f), heading));
            Vec3 right = base.add(rotateZ(new Vec3(18.0f, -14.0f, 0.0f), heading));
            drawTruckMarkerPerspective(pixels, width, height, camera, tip, left, right, Integer.toString(i));
        }
    }

    private void drawTruckMarkerTopDown(
            int[] pixels,
            int width,
            int height,
            int centerX,
            int centerY,
            float heading,
            String label) {
        float facing = heading + (float) Math.PI;
        int tipX = centerX + Math.round((float) Math.sin(facing) * 3.0f);
        int tipY = centerY - Math.round((float) Math.cos(facing) * 3.0f);
        int leftX = centerX + Math.round((float) Math.sin(facing - 2.45f) * 2.0f);
        int leftY = centerY - Math.round((float) Math.cos(facing - 2.45f) * 2.0f);
        int rightX = centerX + Math.round((float) Math.sin(facing + 2.45f) * 2.0f);
        int rightY = centerY - Math.round((float) Math.cos(facing + 2.45f) * 2.0f);
        fillTriangle2D(pixels, width, height, tipX, tipY, leftX, leftY, rightX, rightY, TRUCK_FILL);
        drawLine(pixels, width, height, tipX, tipY, leftX, leftY, TRUCK_OUTLINE);
        drawLine(pixels, width, height, leftX, leftY, rightX, rightY, TRUCK_OUTLINE);
        drawLine(pixels, width, height, rightX, rightY, tipX, tipY, TRUCK_OUTLINE);
        drawCenteredText(pixels, width, height, centerX, centerY + 1, label, TRUCK_TEXT);
    }

    private void drawTruckMarkerPerspective(
            int[] pixels,
            int width,
            int height,
            PerspectiveCamera camera,
            Vec3 tip,
            Vec3 left,
            Vec3 right,
            String label) {
        ProjectedVertex projectedTip = camera.project(tip);
        ProjectedVertex projectedLeft = camera.project(left);
        ProjectedVertex projectedRight = camera.project(right);
        if (projectedTip == null || projectedLeft == null || projectedRight == null) {
            return;
        }
        int tipX = Math.round(projectedTip.screenX());
        int tipY = Math.round(projectedTip.screenY());
        int leftX = Math.round(projectedLeft.screenX());
        int leftY = Math.round(projectedLeft.screenY());
        int rightX = Math.round(projectedRight.screenX());
        int rightY = Math.round(projectedRight.screenY());
        fillTriangle2D(pixels, width, height, tipX, tipY, leftX, leftY, rightX, rightY, TRUCK_FILL);
        drawLine(pixels, width, height, tipX, tipY, leftX, leftY, TRUCK_OUTLINE);
        drawLine(pixels, width, height, leftX, leftY, rightX, rightY, TRUCK_OUTLINE);
        drawLine(pixels, width, height, rightX, rightY, tipX, tipY, TRUCK_OUTLINE);
        drawCenteredText(pixels, width, height, (tipX + leftX + rightX) / 3, (tipY + leftY + rightY) / 3, label, TRUCK_TEXT);
    }

    private Vec3 terrainPoint(TrackDocument document, byte[] raw, int gx, int gy) {
        int maxCell = renderTerrainGridCells - 1;
        int x = clamp(gx, 0, maxCell) * ViewportDefinition.GRID_CELL_SIZE;
        int y = clamp(gy, 0, maxCell) * ViewportDefinition.GRID_CELL_SIZE;
        int index = clamp(gx, 0, maxCell) + clamp(gy, 0, maxCell) * renderTerrainGridCells;
        float z = raw != null && document.getTerrain().isRawCellSampleable(index)
                ? ALTITUDE_SCALE * document.getTerrain().sampleLegacyHeightWhole(index)
                : 0.0f;
        return new Vec3(x, y, z);
    }

    private int terrainFillColor(
            TrackDocument document,
            ViewportDefinition viewport,
            int[] palette,
            byte[] raw,
            byte[] clr,
            byte[] lte,
            int terrainIndex) {
        int color = sampleTerrainColor(document, viewport, palette, raw, clr, lte, terrainIndex, 32, 32);
        if (color == 0) {
            color = TERRAIN_FILL_FALLBACK;
        }
        return modulateColor(color, 0.92f);
    }

    private int sampleTerrainColor(
            TrackDocument document,
            ViewportDefinition viewport,
            int[] palette,
            byte[] raw,
            byte[] clr,
            byte[] lte,
            int terrainIndex,
            int localX,
            int localY) {
        int textureIndex = readTextureIndex(document, clr, terrainIndex);
        int textureAlignment =
                applyFlightTerrainTextureRotationFudge(document, viewport, readTextureAlignment(document, clr, terrainIndex));
        int argb = sampleTextureColor(document.getTextures(), textureIndex, localX, localY, textureAlignment, palette);
        if (argb == 0) {
            int heightSample = raw != null && document.getTerrain().isRawCellSampleable(terrainIndex)
                    ? document.getTerrain().sampleHeightByte(terrainIndex)
                    : 0;
            int fallbackIndex = (textureIndex >= 0 && textureIndex < palette.length) ? textureIndex : heightSample;
            argb = palette[clamp(fallbackIndex, 0, palette.length - 1)];
        }

        boolean useLegacyLteLighting = document.getTerrain().getRawBytesPerCell() != 2;
        int gridCells = document.getTerrain().getGridSize() * document.getTerrain().getGridSize();
        boolean mtmDenseLte = lte != null && lte.length >= gridCells * LTE_STRIDE;
        if (useLegacyLteLighting
                && mtmDenseLte
                && terrainIndex >= 0
                && (terrainIndex + 1) * LTE_STRIDE <= lte.length) {
            int light = Byte.toUnsignedInt(lte[terrainIndex * LTE_STRIDE]);
            argb = modulateColor(argb, 0.35f + (light / 255.0f) * 0.65f);
        }

        argb = applyWaterColor(document, viewport, raw, terrainIndex, localX, localY, argb);
        return argb;
    }

    /** Adds interactive 90° steps for flight-map CLR alignment (see {@link ViewportDefinition#flightTerrainTextureRotationQuarterTurns()}). */
    private static int applyFlightTerrainTextureRotationFudge(
            TrackDocument document, ViewportDefinition viewport, int alignment) {
        int fudge = viewport.flightTerrainTextureRotationQuarterTurns() & 3;
        if (fudge == 0) {
            return alignment;
        }
        TrackOrigin origin = document.getTrackOrigin();
        if (origin != TrackOrigin.TERMINAL_VELOCITY
                && origin != TrackOrigin.FURY3
                && origin != TrackOrigin.HELLBENDER) {
            return alignment;
        }
        int mirror = alignment & 0x3000;
        int rot = ((alignment >>> 14) + fudge) & 3;
        return mirror | (rot << 14);
    }

    private int applyWaterColor(
            TrackDocument document,
            ViewportDefinition viewport,
            byte[] raw,
            int terrainIndex,
            int localX,
            int localY,
            int argb) {
        if (!viewport.showWater()
                || document.getWaterLevel() <= 0
                || raw == null
                || !document.getTerrain().isRawCellSampleable(terrainIndex)) {
            return argb;
        }
        float terrainZ = ALTITUDE_SCALE * document.getTerrain().sampleLegacyHeightWhole(terrainIndex);
        float waterZ = ALTITUDE_SCALE * document.getWaterLevel();
        if (terrainZ > waterZ) {
            return argb;
        }
        if (viewport.waterRenderStyle() == ViewportDefinition.WaterRenderStyle.FLAT_BLUE_GRID) {
            if (viewport.projectionMode() == ViewportDefinition.ProjectionMode.PERSPECTIVE) {
                return argb;
            }
            // Map / top-down: light grid on cell edges only (terrain still visible).
            boolean nearCellEdge = localX <= 1 || localY <= 1 || localX >= ViewportDefinition.GRID_CELL_SIZE - 2
                    || localY >= ViewportDefinition.GRID_CELL_SIZE - 2;
            if (!nearCellEdge) {
                return argb;
            }
            return blend(argb, FLAT_WATER_GRID_LINE, 0.55f);
        }
        return blend(argb, WATER_TINT, 0.35f);
    }

    private int sampleTextureColor(
            List<TrackTexture> textures,
            int textureIndex,
            int localX,
            int localY,
            int textureAlignment,
            int[] palette) {
        if (textureIndex < 0 || textureIndex >= textures.size()) {
            return 0;
        }
        TrackTexture texture = textures.get(textureIndex);
        byte[] data = texture.getData();
        int width = texture.getWidth();
        int height = texture.getHeight();
        if (data == null || width < 1 || height < 1 || data.length < width * height) {
            return 0;
        }

        int[] terrainTexturePixels = terrainTexturePixelTable(texture, textureAlignment);
        int uv = terrainTexturePixels[
                clamp(localX, 0, ViewportDefinition.GRID_CELL_SIZE - 1)
                        + clamp(localY, 0, ViewportDefinition.GRID_CELL_SIZE - 1) * ViewportDefinition.GRID_CELL_SIZE];
        int u = uv & 0xFFFF;
        int v = (uv >>> 16) & 0xFFFF;
        int[] argbTex = getCachedTextureArgb(texture);
        if (argbTex != null) {
            u = clamp(u, 0, width - 1);
            v = clamp(v, 0, height - 1);
            return argbTex[u + v * width];
        }
        u = clamp(u, 0, width - 1);
        v = clamp(v, 0, height - 1);
        int paletteIndex = Byte.toUnsignedInt(data[u + v * width]);
        return palette[clamp(paletteIndex, 0, palette.length - 1)];
    }

    private int[] terrainTexturePixelTable(TrackTexture texture, int alignment) {
        int slot = (alignment >>> 12) & 0x0F;
        int[][] tables = terrainTexturePixelTablesByTexture.get(texture);
        if (tables == null) {
            tables = new int[16][];
            terrainTexturePixelTablesByTexture.put(texture, tables);
        }
        int[] table = tables[slot];
        if (table == null) {
            table = new int[ViewportDefinition.GRID_CELL_SIZE * ViewportDefinition.GRID_CELL_SIZE];
            for (int y = 0; y < ViewportDefinition.GRID_CELL_SIZE; y++) {
                for (int x = 0; x < ViewportDefinition.GRID_CELL_SIZE; x++) {
                    table[x + y * ViewportDefinition.GRID_CELL_SIZE] =
                            alignedTerrainTexturePixel(x, y, texture.getWidth(), texture.getHeight(), alignment);
                }
            }
            tables[slot] = table;
        }
        return table;
    }

    private int alignedTerrainTexturePixel(
            int localX,
            int localY,
            int textureWidth,
            int textureHeight,
            int alignment) {
        int maxU = textureWidth >= 256 ? Math.min(253, textureWidth - 1) : Math.min(62, textureWidth - 1);
        int maxV = textureHeight >= 256 ? Math.min(253, textureHeight - 1) : Math.min(62, textureHeight - 1);
        int minU = Math.min(2, maxU);
        int minV = Math.min(2, maxV);

        int c0 = transformTextureCornerIndex(0, alignment);
        int c1 = transformTextureCornerIndex(1, alignment);
        int c2 = transformTextureCornerIndex(2, alignment);
        int c3 = transformTextureCornerIndex(3, alignment);
        int u0 = terrainCornerU(c0, minU, maxU);
        int v0 = terrainCornerV(c0, minV, maxV);
        int u1 = terrainCornerU(c1, minU, maxU);
        int v1 = terrainCornerV(c1, minV, maxV);
        int u2 = terrainCornerU(c2, minU, maxU);
        int v2 = terrainCornerV(c2, minV, maxV);
        int u3 = terrainCornerU(c3, minU, maxU);
        int v3 = terrainCornerV(c3, minV, maxV);

        int sx = clamp(localX, 0, ViewportDefinition.GRID_CELL_SIZE - 1);
        int sy = clamp(localY, 0, ViewportDefinition.GRID_CELL_SIZE - 1);
        int topU = lerpTextureCoordinate(u0, u1, sx);
        int topV = lerpTextureCoordinate(v0, v1, sx);
        int bottomU = lerpTextureCoordinate(u3, u2, sx);
        int bottomV = lerpTextureCoordinate(v3, v2, sx);
        int u = clamp(lerpTextureCoordinate(topU, bottomU, sy), 0, textureWidth - 1);
        int v = clamp(lerpTextureCoordinate(topV, bottomV, sy), 0, textureHeight - 1);
        return (v << 16) | u;
    }

    private static int terrainCornerU(int corner, int minU, int maxU) {
        return corner == 1 || corner == 2 ? maxU : minU;
    }

    private static int terrainCornerV(int corner, int minV, int maxV) {
        return corner == 0 || corner == 1 ? maxV : minV;
    }

    private static int lerpTextureCoordinate(int start, int end, int amount64) {
        return Math.round(start + (end - start) * (amount64 / (float) (ViewportDefinition.GRID_CELL_SIZE - 1)));
    }

    private int readTextureIndex(byte[] clr, int terrainIndex, int clrBytesPerCell) {
        if (clr == null || terrainIndex < 0) {
            return -1;
        }
        if (clrBytesPerCell == 1) {
            if (terrainIndex >= clr.length) {
                return -1;
            }
            return Byte.toUnsignedInt(clr[terrainIndex]);
        }
        int offset = terrainIndex * 2;
        if (offset + 1 >= clr.length) {
            return -1;
        }
        int value = Byte.toUnsignedInt(clr[offset]) | (Byte.toUnsignedInt(clr[offset + 1]) << 8);
        return value & 0x0FFF;
    }

    /**
     * TV/F3 1-byte CLR: low 6 bits texture index, high 2 bits 90° rotation, when texture count ≤ 64.
     * Hellbender and other packs with &gt;64 textures use the full byte as index (no rotation bits).
     */
    private static boolean clrPacked6Texture2Rotation(TrackDocument document, int clrByte) {
        int textureCount = document.getTextures().size();
        return textureCount > 0 && textureCount <= 64 && (clrByte & 0x3F) < textureCount;
    }

    private int readTextureIndex(TrackDocument document, byte[] clr, int terrainIndex) {
        int stride = document.getTerrain().getClrBytesPerCell();
        if (stride == 1 && clr != null && terrainIndex >= 0 && terrainIndex < clr.length) {
            int b = Byte.toUnsignedInt(clr[terrainIndex]);
            TrackOrigin o = document.getTrackOrigin();
            // TV/F3 always use low 6 bits as texture index and high 2 as rotation, even when TEX lists >64 entries
            // (otherwise we treated the whole byte as an index and every tile looked “scrambled” on some level sets).
            if (o == TrackOrigin.TERMINAL_VELOCITY || o == TrackOrigin.FURY3) {
                int idx6 = b & 0x3F;
                int textureCount = document.getTextures().size();
                if (textureCount > 0 && idx6 < textureCount) {
                    return idx6;
                }
                if (textureCount > 0) {
                    return Math.min(Math.max(b, 0), textureCount - 1);
                }
                return idx6;
            }
            if (clrPacked6Texture2Rotation(document, b)) {
                return b & 0x3F;
            }
            int textureCount = document.getTextures().size();
            if (textureCount > 0) {
                return Math.min(Math.max(b, 0), textureCount - 1);
            }
            return b;
        }
        int normal = readTextureIndex(clr, terrainIndex, stride);
        if (stride != 2 || document.getTerrain().getRawBytesPerCell() != 2 || clr == null) {
            return normal;
        }
        int offset = terrainIndex * 2;
        if (offset + 1 >= clr.length) {
            return normal;
        }
        int lo = Byte.toUnsignedInt(clr[offset]);
        int hi = Byte.toUnsignedInt(clr[offset + 1]);
        int swapped = (hi | (lo << 8)) & 0x0FFF;
        int textureCount = document.getTextures().size();
        if (textureCount < 1) {
            return normal;
        }
        boolean normalValid = normal >= 0 && normal < textureCount;
        boolean swappedValid = swapped >= 0 && swapped < textureCount;
        if (!normalValid && swappedValid) {
            return swapped;
        }
        return normal;
    }

    private int readTextureAlignment(TrackDocument document, byte[] clr, int terrainIndex) {
        int stride = document.getTerrain().getClrBytesPerCell();
        if (stride == 1 && clr != null && terrainIndex >= 0 && terrainIndex < clr.length) {
            int b = Byte.toUnsignedInt(clr[terrainIndex]);
            TrackOrigin o = document.getTrackOrigin();
            if (o == TrackOrigin.TERMINAL_VELOCITY || o == TrackOrigin.FURY3) {
                int idx6 = b & 0x3F;
                int textureCount = document.getTextures().size();
                if (textureCount <= 0 || idx6 < textureCount) {
                    return ((b >>> 6) & 3) << 14;
                }
                return 0;
            }
            if (clrPacked6Texture2Rotation(document, b)) {
                int rot = (b >>> 6) & 3;
                return rot << 14;
            }
            return 0;
        }
        if (clr == null || stride != 2) {
            return 0;
        }
        int offset = terrainIndex * 2;
        if (offset + 1 >= clr.length) {
            return 0;
        }
        int value = Byte.toUnsignedInt(clr[offset]) | (Byte.toUnsignedInt(clr[offset + 1]) << 8);
        return value & 0xF000;
    }

    private void renderRaceTrackLayerTopDown(
            TrackDocument document,
            ViewportDefinition viewport,
            int[] palette,
            int[] pixels,
            int width,
            int height,
            Projection projection) {
        if (document.getRaceTrackSurfaces().size() < 2 || viewport.terrainDisplayMode() == ViewportDefinition.TerrainDisplayMode.GRID_ONLY) {
            return;
        }
        Map<String, Integer> textureColors = buildRepresentativeTextureColors(document.getTextures(), palette);
        for (int i = 0; i + 1 < document.getRaceTrackSurfaces().size(); i++) {
            TrackDocument.RaceTrackSurface a = document.getRaceTrackSurfaces().get(i);
            TrackDocument.RaceTrackSurface b = document.getRaceTrackSurfaces().get(i + 1);
            float[][] aPts = a.getPoints();
            float[][] bPts = b.getPoints();
            if (aPts == null || bPts == null) {
                continue;
            }
            int laneCount = Math.min(aPts.length, bPts.length) - 1;
            if (laneCount < 1) {
                continue;
            }
            for (int lane = 0; lane < laneCount; lane++) {
                int[] aw0 = raceTrackWorldTriplet(document, aPts[lane]);
                int[] aw1 = raceTrackWorldTriplet(document, aPts[lane + 1]);
                int[] bw0 = raceTrackWorldTriplet(document, bPts[lane]);
                int[] bw1 = raceTrackWorldTriplet(document, bPts[lane + 1]);
                int ax0 = projection.worldToPixelX(aw0[0]);
                int ay0 = projection.worldToPixelY(aw0[1]);
                int ax1 = projection.worldToPixelX(aw1[0]);
                int ay1 = projection.worldToPixelY(aw1[1]);
                int bx0 = projection.worldToPixelX(bw0[0]);
                int by0 = projection.worldToPixelY(bw0[1]);
                int bx1 = projection.worldToPixelX(bw1[0]);
                int by1 = projection.worldToPixelY(bw1[1]);
                int color = raceTrackSegmentColor(document, a, lane, textureColors);
                fillTriangle2D(pixels, width, height, ax0, ay0, bx0, by0, bx1, by1, color);
                fillTriangle2D(pixels, width, height, ax0, ay0, bx1, by1, ax1, ay1, color);
            }
        }
    }

    private void renderRaceTrackLayerPerspective(
            TrackDocument document,
            ViewportDefinition viewport,
            int[] pixels,
            float[] depthBuffer,
            int width,
            int height,
            PerspectiveCamera camera,
            Map<String, Integer> textureColors) {
        if (document.getRaceTrackSurfaces().size() < 2 || viewport.terrainDisplayMode() == ViewportDefinition.TerrainDisplayMode.GRID_ONLY) {
            return;
        }
        float zBias = 8.0f;
        for (int i = 0; i + 1 < document.getRaceTrackSurfaces().size(); i++) {
            TrackDocument.RaceTrackSurface a = document.getRaceTrackSurfaces().get(i);
            TrackDocument.RaceTrackSurface b = document.getRaceTrackSurfaces().get(i + 1);
            float[][] aPts = a.getPoints();
            float[][] bPts = b.getPoints();
            if (aPts == null || bPts == null) {
                continue;
            }
            int laneCount = Math.min(aPts.length, bPts.length) - 1;
            if (laneCount < 1) {
                continue;
            }
            for (int lane = 0; lane < laneCount; lane++) {
                Vec3 a0 = raceTrackPoint(document, aPts[lane], zBias);
                Vec3 a1 = raceTrackPoint(document, aPts[lane + 1], zBias);
                Vec3 b0 = raceTrackPoint(document, bPts[lane], zBias);
                Vec3 b1 = raceTrackPoint(document, bPts[lane + 1], zBias);
                int color = raceTrackSegmentColor(document, a, lane, textureColors);
                fillWorldTriangle(pixels, depthBuffer, width, height, camera, a0, b0, b1, color);
                fillWorldTriangle(pixels, depthBuffer, width, height, camera, a0, b1, a1, color);
            }
        }
    }

    private Vec3 raceTrackPoint(TrackDocument document, float[] point, float zBias) {
        if (point == null || point.length < 3) {
            return new Vec3(0, 0, zBias);
        }
        int[] world = raceTrackWorldTriplet(document, point);
        return new Vec3(world[0], world[1], ALTITUDE_SCALE * world[2] + zBias);
    }

    private int[] raceTrackWorldTriplet(TrackDocument document, float[] point) {
        int wx = 2 * (int) point[0];
        int wy = 2 * (int) point[2];
        if (wx < 0) {
            wx += 16384;
        }
        if (wy < 0) {
            wy += 16384;
        }
        float zDivisor = document.getTerrain().getRawBytesPerCell() == 2 ? 4.0f : 2.0f;
        int wz = (int) (point[1] / zDivisor);
        return new int[] { wx, wy, wz };
    }

    private int raceTrackSegmentColor(
            TrackDocument document,
            TrackDocument.RaceTrackSurface surface,
            int segmentIndex,
            Map<String, Integer> textureColors) {
        int[] textureIndexes = surface.getTextureIndexes();
        if (textureIndexes != null && segmentIndex >= 0 && segmentIndex < textureIndexes.length) {
            int idx = textureIndexes[segmentIndex];
            if (idx >= 0 && idx < document.getRaceTrackTextures().size()) {
                String name = document.getRaceTrackTextures().get(idx).getName();
                Integer color = textureColors.get(normalizeName(name));
                if (color != null) {
                    return color;
                }
            }
        }
        int[] segmentTypes = surface.getSegmentTypes();
        int type = (segmentTypes != null && segmentIndex >= 0 && segmentIndex < segmentTypes.length) ? segmentTypes[segmentIndex] : 0;
        return switch (type) {
            case 1 -> 0xFF5C5C62;
            case 2 -> 0xFF8B8B91;
            default -> 0xFF717178;
        };
    }

    private TextureCoordinate alignedTerrainTextureCoordinate(
            int localX,
            int localY,
            int textureWidth,
            int textureHeight,
            int alignment) {
        TextureCoordinate[] baseCorners = baseTextureCornerSequence(textureWidth, textureHeight);

        TextureCoordinate[] mappedCorners = new TextureCoordinate[4];
        for (int i = 0; i < mappedCorners.length; i++) {
            mappedCorners[i] = baseCorners[transformTextureCornerIndex(i, alignment)];
        }

        float sx = clamp01(localX / (float) (ViewportDefinition.GRID_CELL_SIZE - 1));
        float sy = clamp01(localY / (float) (ViewportDefinition.GRID_CELL_SIZE - 1));
        TextureCoordinate top = lerp(mappedCorners[0], mappedCorners[1], sx);
        TextureCoordinate bottom = lerp(mappedCorners[3], mappedCorners[2], sx);
        return lerp(top, bottom, sy);
    }

    private TextureCoordinate[] alignedTriangleTextureCoordinates(int[] baseIndices, int encodedTexture, TrackTexture texture) {
        TextureCoordinate[] baseCorners = baseTextureCornerSequence(texture.getWidth(), texture.getHeight());
        TextureCoordinate[] result = new TextureCoordinate[baseIndices.length];
        for (int i = 0; i < baseIndices.length; i++) {
            result[i] = baseCorners[transformTextureCornerIndex(baseIndices[i], encodedTexture)];
        }
        return result;
    }

    private TextureCoordinate[] baseTextureCornerSequence(int textureWidth, int textureHeight) {
        if (textureWidth >= 256 || textureHeight >= 256) {
            return new TextureCoordinate[] {
                new TextureCoordinate(2.0f, 253.0f),
                new TextureCoordinate(253.0f, 253.0f),
                new TextureCoordinate(253.0f, 2.0f),
                new TextureCoordinate(2.0f, 2.0f)
            };
        }
        return new TextureCoordinate[] {
            new TextureCoordinate(2.0f, 62.0f),
            new TextureCoordinate(62.0f, 62.0f),
            new TextureCoordinate(62.0f, 2.0f),
            new TextureCoordinate(2.0f, 2.0f)
        };
    }

    private int transformTextureCornerIndex(int cornerIndex, int alignment) {
        int result = cornerIndex;
        int mirror = (alignment & 0x3000) >> 12;
        if ((mirror & 1) != 0) {
            result = (3 - result) & 3;
        }
        if ((mirror & 2) != 0) {
            result = (1 - result) & 3;
        }
        return (((alignment & 0xC000) >> 14) + result) & 3;
    }

    private TrackTexture lookupTerrainTexture(TrackDocument document, int encodedTexture) {
        int textureIndex = encodedTexture & 0x0FFF;
        if (textureIndex < 0 || textureIndex >= document.getTextures().size()) {
            return null;
        }
        TrackTexture texture = document.getTextures().get(textureIndex);
        return texture.getData() != null ? texture : null;
    }

    private boolean isGroundBoxSideVisible(TrackDocument document, TrackGroundBox groundBox, int side) {
        byte[] ra0 = document.getRa0();
        byte[] ra1 = document.getRa1();
        if (ra0 == null || ra1 == null || groundBox.getWidth() != 1 || groundBox.getHeight() != 1) {
            return true;
        }

        return switch (side) {
            case 0 -> !groundBoxCovers(ra0, ra1, groundBox.getX(), groundBox.getY() - 1, groundBox);
            case 1 -> !groundBoxCovers(ra0, ra1, groundBox.getX(), groundBox.getY() + 1, groundBox);
            case 2 -> !groundBoxCovers(ra0, ra1, groundBox.getX() + 1, groundBox.getY(), groundBox);
            case 3 -> !groundBoxCovers(ra0, ra1, groundBox.getX() - 1, groundBox.getY(), groundBox);
            default -> true;
        };
    }

    private boolean isGroundBoxBottomVisible(TrackDocument document, TrackGroundBox groundBox) {
        byte[] ra0 = document.getRa0();
        if (ra0 == null || groundBox.getWidth() != 1 || groundBox.getHeight() != 1) {
            return true;
        }
        if (groundBox.getX() < 0 || groundBox.getX() >= renderTerrainGridCells || groundBox.getY() < 0 || groundBox.getY() >= renderTerrainGridCells) {
            return true;
        }
        int index = groundBox.getX() + groundBox.getY() * renderTerrainGridCells;
        if (index < 0 || index >= ra0.length) {
            return true;
        }
        return Byte.toUnsignedInt(ra0[index]) > 0;
    }

    private boolean groundBoxCovers(byte[] ra0, byte[] ra1, int x, int y, TrackGroundBox groundBox) {
        if (x < 0 || x >= renderTerrainGridCells || y < 0 || y >= renderTerrainGridCells) {
            return false;
        }
        int index = x + y * renderTerrainGridCells;
        if (ra0 == null || ra1 == null || index < 0 || index >= ra0.length || index >= ra1.length) {
            return false;
        }
        return Byte.toUnsignedInt(ra0[index]) <= groundBox.getLower()
                && Byte.toUnsignedInt(ra1[index]) >= groundBox.getUpper();
    }

    private TextureCoordinate lerp(TextureCoordinate start, TextureCoordinate end, float amount) {
        return new TextureCoordinate(
                start.u() + (end.u() - start.u()) * amount,
                start.v() + (end.v() - start.v()) * amount);
    }

    private int[] buildPalette(TrackDocument document) {
        int[] palette = new int[256];
        byte[] actData = document.getPalette().getActData();
        if (actData != null && actData.length >= 256 * 3) {
            for (int i = 0; i < 256; i++) {
                int r = Byte.toUnsignedInt(actData[i * 3]);
                int g = Byte.toUnsignedInt(actData[i * 3 + 1]);
                int b = Byte.toUnsignedInt(actData[i * 3 + 2]);
                palette[i] = 0xFF000000 | (r << 16) | (g << 8) | b;
            }
            for (int i = 0; i < LEGACY_SYSTEM_COLORS.length; i++) {
                palette[246 + i] = LEGACY_SYSTEM_COLORS[i];
            }
            return palette;
        }

        for (int i = 0; i < palette.length; i++) {
            palette[i] = 0xFF000000 | (i << 16) | (i << 8) | i;
        }
        return palette;
    }

    private Map<String, Integer> buildRepresentativeTextureColors(List<TrackTexture> textures, int[] palette) {
        Map<String, Integer> colors = new HashMap<>();
        for (TrackTexture texture : textures) {
            if (texture.getName() == null || texture.getName().isBlank()) {
                continue;
            }
            colors.put(normalizeName(texture.getName()), representativeTextureColor(texture, palette));
        }
        return colors;
    }

    private Map<String, TrackTexture> indexTextures(List<TrackTexture> textures) {
        Map<String, TrackTexture> result = new HashMap<>();
        for (TrackTexture texture : textures) {
            if (texture.getName() != null && !texture.getName().isBlank()) {
                result.put(normalizeName(texture.getName()), texture);
            }
        }
        return result;
    }

    private int representativeTextureColor(TrackTexture texture, int[] palette) {
        byte[] data = texture.getData();
        int width = texture.getWidth();
        int height = texture.getHeight();
        if (data == null || width < 1 || height < 1 || data.length < width * height) {
            return MODEL_FILL;
        }

        long totalR = 0;
        long totalG = 0;
        long totalB = 0;
        int samples = 0;
        int stepX = Math.max(1, width / 8);
        int stepY = Math.max(1, height / 8);
        int[] argbTex = getCachedTextureArgb(texture);
        for (int y = 0; y < height; y += stepY) {
            for (int x = 0; x < width; x += stepX) {
                int color = argbTex != null
                        ? argbTex[x + y * width]
                        : palette[clamp(Byte.toUnsignedInt(data[x + y * width]), 0, palette.length - 1)];
                totalR += (color >>> 16) & 0xFF;
                totalG += (color >>> 8) & 0xFF;
                totalB += color & 0xFF;
                samples++;
            }
        }
        if (samples < 1) {
            return MODEL_FILL;
        }
        return 0xFF000000
                | ((int) (totalR / samples) << 16)
                | ((int) (totalG / samples) << 8)
                | (int) (totalB / samples);
    }

    private void fillPerspectiveBackground(int[] pixels, int width, int height) {
        for (int y = 0; y < height; y++) {
            float t = y / (float) Math.max(1, height - 1);
            int color = blend(SKY_TOP, SKY_BOTTOM, t);
            for (int x = 0; x < width; x++) {
                pixels[y * width + x] = color;
            }
        }
    }

    private void fillModelBox(
            TrackModel model,
            TrackBox box,
            int[] pixels,
            float[] depthBuffer,
            int width,
            int height,
            PerspectiveCamera camera,
            Map<String, Integer> modelTextureColors,
            Map<String, TrackTexture> modelTexturesByName,
            int[] palette,
            float modelGeometryDivisor) {
        if (!hasModelGeometry(model)) {
            Vec3[] hull = buildBoxPrism(box);
            if (worldBoundsIntersectScreen(camera, hull, width, height)) {
                fillPrism(hull, MODEL_FILL, pixels, depthBuffer, width, height, camera);
            }
            return;
        }

        if (!worldBoundsIntersectScreen(camera, buildBoxPrism(box), width, height)) {
            return;
        }

        Vec3[] transformed = new Vec3[model.getVertices().size()];
        ModelAnchor anchor = modelAnchor(model, modelGeometryDivisor);
        for (int i = 0; i < model.getVertices().size(); i++) {
            transformed[i] = transformModelVertex(model, box, model.getVertices().get(i), anchor, modelGeometryDivisor);
        }

        for (TrackModelPolygon polygon : model.getPolygons()) {
            int[] indices = polygon.vertexIndices();
            if (indices.length < 3) {
                continue;
            }
            Vec3[] world = new Vec3[indices.length];
            boolean valid = true;
            for (int i = 0; i < indices.length; i++) {
                int index = indices[i];
                if (index < 0 || index >= transformed.length) {
                    valid = false;
                    break;
                }
                world[i] = transformed[index];
            }
            if (!valid) {
                continue;
            }

            int baseColor = MODEL_FILL;
            TrackTexture texture = null;
            if (polygon.textureName() != null && !polygon.textureName().isBlank()) {
                baseColor = modelTextureColors.getOrDefault(normalizeName(polygon.textureName()), MODEL_FILL);
                texture = modelTexturesByName.get(normalizeName(polygon.textureName()));
            }
            int shaded = shadeFace(baseColor, world[0], world[1], world[2]);
            TextureCoordinate[] uv = polygonTextureCoordinates(polygon, texture);
            for (int i = 1; i < world.length - 1; i++) {
                if (texture != null && texture.getData() != null && uv != null && uv.length == world.length) {
                    fillWorldTexturedTriangle(
                            pixels,
                            depthBuffer,
                            width,
                            height,
                            camera,
                            world[0],
                            world[i],
                            world[i + 1],
                            uv[0],
                            uv[i],
                            uv[i + 1],
                            texture,
                            palette,
                            faceBrightness(world[0], world[1], world[2]),
                            false);
                } else {
                    fillWorldTriangle(pixels, depthBuffer, width, height, camera, world[0], world[i], world[i + 1], shaded);
                }
            }
        }
    }

    private void drawGridTopDown(int[] pixels, int width, int height, Projection projection) {
        int firstGridX = Math.floorDiv(projection.minWorldX(), ViewportDefinition.GRID_CELL_SIZE)
                * ViewportDefinition.GRID_CELL_SIZE;
        int lastGridX = ceilToMultiple(projection.maxWorldX(), ViewportDefinition.GRID_CELL_SIZE);
        for (int worldX = firstGridX; worldX <= lastGridX; worldX += ViewportDefinition.GRID_CELL_SIZE) {
            int pixelX = projection.worldToPixelX(worldX);
            drawLine(pixels, width, height, pixelX, 0, pixelX, height - 1, GRID_COLOR);
        }

        int firstGridY = Math.floorDiv(projection.minWorldY(), ViewportDefinition.GRID_CELL_SIZE)
                * ViewportDefinition.GRID_CELL_SIZE;
        int lastGridY = ceilToMultiple(projection.maxWorldY(), ViewportDefinition.GRID_CELL_SIZE);
        for (int worldY = firstGridY; worldY <= lastGridY; worldY += ViewportDefinition.GRID_CELL_SIZE) {
            int pixelY = projection.worldToPixelY(worldY);
            drawLine(pixels, width, height, 0, pixelY, width - 1, pixelY, GRID_COLOR);
        }
    }

    private void drawModelBoxWireframe(
            TrackModel model,
            TrackBox box,
            int[] pixels,
            int width,
            int height,
            PerspectiveCamera camera,
            int color,
            float modelGeometryDivisor) {
        if (!hasModelGeometry(model)) {
            drawPrismWireframe(buildBoxPrism(box), pixels, width, height, camera, color);
            return;
        }

        Vec3[] transformed = new Vec3[model.getVertices().size()];
        ModelAnchor anchor = modelAnchor(model, modelGeometryDivisor);
        for (int i = 0; i < model.getVertices().size(); i++) {
            TrackModelVertex vertex = model.getVertices().get(i);
            transformed[i] = transformModelVertex(model, box, vertex, anchor, modelGeometryDivisor);
        }

        for (TrackModelPolygon polygon : model.getPolygons()) {
            int[] indices = polygon.vertexIndices();
            if (indices.length < 2) {
                continue;
            }
            for (int i = 0; i < indices.length; i++) {
                int a = indices[i];
                int b = indices[(i + 1) % indices.length];
                if (a >= 0 && a < transformed.length && b >= 0 && b < transformed.length) {
                    drawWorldLine(pixels, width, height, camera, transformed[a], transformed[b], color);
                }
            }
        }
    }

    private Vec3 transformModelVertex(
            TrackModel model,
            TrackBox box,
            TrackModelVertex vertex,
            ModelAnchor anchor,
            float geometryDivisor) {
        float d = geometryDivisor;
        float localX = vertex.x() / d - anchor.offsetX();
        float localY = vertex.y() / d - anchor.offsetY();
        float localZ = (vertex.z() / d) * 0.75f - anchor.offsetZ();

        Vec3 rotated = rotateY(
                rotateX(
                        rotateZ(new Vec3(localX, localY, localZ), -box.getPsi()),
                        box.getTheta()),
                -box.getPhi());

        float worldZ = (float) ((box.getPosition()[2] + (box.getzFraction() / 256.0f)) * ALTITUDE_SCALE)
                + (model.getBaseZ() / d) * 0.75f;
        return rotated.add(new Vec3(box.getPosition()[0], box.getPosition()[1], worldZ));
    }

    private ModelAnchor modelAnchor(TrackModel model, float geometryDivisor) {
        if (model.getVertices().isEmpty()) {
            return new ModelAnchor(0.0f, 0.0f, 0.0f);
        }
        float d = geometryDivisor;
        float minX = Float.POSITIVE_INFINITY;
        float maxX = Float.NEGATIVE_INFINITY;
        float minY = Float.POSITIVE_INFINITY;
        float maxY = Float.NEGATIVE_INFINITY;
        float minZ = Float.POSITIVE_INFINITY;
        for (TrackModelVertex vertex : model.getVertices()) {
            float x = vertex.x() / d;
            float y = vertex.y() / d;
            float z = (vertex.z() / d) * 0.75f;
            minX = Math.min(minX, x);
            maxX = Math.max(maxX, x);
            minY = Math.min(minY, y);
            maxY = Math.max(maxY, y);
            minZ = Math.min(minZ, z);
        }
        return new ModelAnchor((minX + maxX) * 0.5f, (minY + maxY) * 0.5f, minZ);
    }

    private Vec3 transformBackdropVertex(PerspectiveCamera camera, TrackModelVertex vertex, float geometryDivisor) {
        float d = geometryDivisor;
        return camera.position().add(new Vec3(
                vertex.x() / d,
                vertex.y() / d,
                vertex.z() / d));
    }

    private static float modelVertexGeometryDivisor(TrackDocument document) {
        TrackOrigin o = document.getTrackOrigin();
        if (o == TrackOrigin.TERMINAL_VELOCITY || o == TrackOrigin.FURY3 || o == TrackOrigin.HELLBENDER) {
            return FLIGHT_MODEL_VERTEX_GEOMETRY_DIVISOR;
        }
        return LEGACY_MODEL_VERTEX_GEOMETRY_DIVISOR;
    }

    private void fillPrism(
            Vec3[] corners,
            int baseColor,
            int[] pixels,
            float[] depthBuffer,
            int width,
            int height,
            PerspectiveCamera camera) {
        for (int[] face : PRISM_FACES) {
            Vec3 a = corners[face[0]];
            Vec3 b = corners[face[1]];
            Vec3 c = corners[face[2]];
            Vec3 d = corners[face[3]];
            int shaded = shadeFace(baseColor, a, b, c);
            fillWorldTriangle(pixels, depthBuffer, width, height, camera, a, b, c, shaded);
            fillWorldTriangle(pixels, depthBuffer, width, height, camera, a, c, d, shaded);
        }
    }

    private void fillDefaultBox(
            Vec3[] corners,
            int[] pixels,
            float[] depthBuffer,
            int width,
            int height,
            PerspectiveCamera camera) {
        int[] colors = {
            DEFAULT_BOX_BOTTOM,
            DEFAULT_BOX_TOP,
            DEFAULT_BOX_SIDE,
            DEFAULT_BOX_SIDE,
            DEFAULT_BOX_SIDE,
            DEFAULT_BOX_SIDE
        };
        for (int i = 0; i < PRISM_FACES.length; i++) {
            int[] face = PRISM_FACES[i];
            Vec3 a = corners[face[0]];
            Vec3 b = corners[face[1]];
            Vec3 c = corners[face[2]];
            Vec3 d = corners[face[3]];
            fillWorldTriangle(pixels, depthBuffer, width, height, camera, a, b, c, colors[i]);
            fillWorldTriangle(pixels, depthBuffer, width, height, camera, a, c, d, colors[i]);
        }
    }

    private void drawPrismWireframe(
            Vec3[] corners,
            int[] pixels,
            int width,
            int height,
            PerspectiveCamera camera,
            int color) {
        int[][] edges = {
            {0, 1}, {1, 2}, {2, 3}, {3, 0},
            {4, 5}, {5, 6}, {6, 7}, {7, 4},
            {0, 4}, {1, 5}, {2, 6}, {3, 7}
        };
        for (int[] edge : edges) {
            drawWorldLine(pixels, width, height, camera, corners[edge[0]], corners[edge[1]], color);
        }
    }

    private Vec3[] buildBoxPrism(TrackBox box) {
        float width = box.getWidth();
        float length = box.getLength();
        float height = box.getHeight();
        float worldZ = (float) ((box.getPosition()[2] + (box.getzFraction() / 256.0f)) * ALTITUDE_SCALE);

        Vec3[] localCorners = {
            new Vec3(-width, -length, -height),
            new Vec3(-width, length, -height),
            new Vec3(width, length, -height),
            new Vec3(width, -length, -height),
            new Vec3(-width, -length, height),
            new Vec3(-width, length, height),
            new Vec3(width, length, height),
            new Vec3(width, -length, height)
        };

        Vec3[] worldCorners = new Vec3[localCorners.length];
        for (int i = 0; i < localCorners.length; i++) {
            Vec3 rotated = rotateY(
                    rotateX(
                            rotateZ(localCorners[i], box.getPsi()),
                            box.getTheta()),
                    -box.getPhi());
            worldCorners[i] = rotated.add(new Vec3(box.getPosition()[0], box.getPosition()[1], worldZ));
        }
        return worldCorners;
    }

    private Vec3[] buildGroundBoxVertices(TrackGroundBox groundBox) {
        float minX = groundBox.getX() * ViewportDefinition.GRID_CELL_SIZE;
        float minY = groundBox.getY() * ViewportDefinition.GRID_CELL_SIZE;
        float maxX = minX + groundBox.getWidth() * ViewportDefinition.GRID_CELL_SIZE;
        float maxY = minY + groundBox.getHeight() * ViewportDefinition.GRID_CELL_SIZE;
        float lower = groundBox.getLower() * ALTITUDE_SCALE;
        float upper = groundBox.getUpper() * ALTITUDE_SCALE;
        return new Vec3[] {
            new Vec3(minX, minY, lower),
            new Vec3(maxX, minY, lower),
            new Vec3(maxX, maxY, lower),
            new Vec3(minX, maxY, lower),
            new Vec3(minX, minY, upper),
            new Vec3(maxX, minY, upper),
            new Vec3(maxX, maxY, upper),
            new Vec3(minX, maxY, upper)
        };
    }

    private boolean isDefaultBox(TrackModel model, TrackBox box) {
        return model == null || !hasModelGeometry(model) || box.getModelName() == null || box.getModelName().isBlank();
    }

    private void fillGroundBox(
            TrackDocument document,
            TrackGroundBox groundBox,
            int[] pixels,
            float[] depthBuffer,
            int width,
            int height,
            PerspectiveCamera camera,
            int[] palette) {
        Vec3[] corners = buildGroundBoxVertices(groundBox);
        int[] faceTexture = groundBox.getFaceTexture();

        for (int side = 0; side < 4; side++) {
            boolean visible = isGroundBoxSideVisible(document, groundBox, side);
            fillGroundBoxFace(
                    document,
                    corners,
                    faceTexture != null && faceTexture.length > side ? faceTexture[side] : -1,
                    new int[] {3, 2, 0},
                    GROUND_BOX_SIDE_TRIANGLES[side],
                    0.78f,
                    visible,
                    pixels,
                    depthBuffer,
                    width,
                    height,
                    camera,
                    palette);
            fillGroundBoxFace(
                    document,
                    corners,
                    faceTexture != null && faceTexture.length > side ? faceTexture[side] : -1,
                    new int[] {2, 1, 0},
                    GROUND_BOX_SIDE_TRIANGLES[side + 4],
                    0.78f,
                    visible,
                    pixels,
                    depthBuffer,
                    width,
                    height,
                    camera,
                    palette);
        }

        fillGroundBoxFace(
                document,
                corners,
                faceTexture != null && faceTexture.length > 4 ? faceTexture[4] : -1,
                new int[] {1, 0, 2},
                new int[] {5, 4, 6},
                1.00f,
                true,
                pixels,
                depthBuffer,
                width,
                height,
                camera,
                palette);
        fillGroundBoxFace(
                document,
                corners,
                faceTexture != null && faceTexture.length > 4 ? faceTexture[4] : -1,
                new int[] {0, 3, 2},
                new int[] {4, 7, 6},
                1.00f,
                true,
                pixels,
                depthBuffer,
                width,
                height,
                camera,
                palette);

        boolean bottomVisible = isGroundBoxBottomVisible(document, groundBox);
        fillGroundBoxFace(
                document,
                corners,
                faceTexture != null && faceTexture.length > 5 ? faceTexture[5] : -1,
                new int[] {1, 2, 0},
                new int[] {1, 2, 0},
                0.55f,
                bottomVisible,
                pixels,
                depthBuffer,
                width,
                height,
                camera,
                palette);
        fillGroundBoxFace(
                document,
                corners,
                faceTexture != null && faceTexture.length > 5 ? faceTexture[5] : -1,
                new int[] {2, 3, 0},
                new int[] {2, 3, 0},
                0.55f,
                bottomVisible,
                pixels,
                depthBuffer,
                width,
                height,
                camera,
                palette);
    }

    private void fillGroundBoxFace(
            TrackDocument document,
            Vec3[] corners,
            int encodedTexture,
            int[] baseTextureIndices,
            int[] vertexIndices,
            float surfaceBrightness,
            boolean visible,
            int[] pixels,
            float[] depthBuffer,
            int width,
            int height,
            PerspectiveCamera camera,
            int[] palette) {
        if (!visible) {
            return;
        }

        Vec3 a = corners[vertexIndices[0]];
        Vec3 b = corners[vertexIndices[1]];
        Vec3 c = corners[vertexIndices[2]];
        float brightness = Math.max(0.15f, Math.min(1.25f, faceBrightness(a, b, c) * surfaceBrightness));
        TrackTexture texture = lookupTerrainTexture(document, encodedTexture);
        if (texture != null && texture.getData() != null) {
            TextureCoordinate[] uv = alignedTriangleTextureCoordinates(baseTextureIndices, encodedTexture, texture);
            fillWorldTexturedTriangle(
                    pixels,
                    depthBuffer,
                    width,
                    height,
                    camera,
                    a,
                    b,
                    c,
                    uv[0],
                    uv[1],
                    uv[2],
                    texture,
                    palette,
                    brightness,
                    false);
        } else {
            fillWorldTriangle(
                    pixels,
                    depthBuffer,
                    width,
                    height,
                    camera,
                    a,
                    b,
                    c,
                    modulateColor(shadeFace(BUILDING_FILL, a, b, c), surfaceBrightness));
        }
    }

    private Map<String, TrackModel> indexModels(List<TrackModel> models) {
        Map<String, TrackModel> result = new HashMap<>();
        for (TrackModel model : models) {
            if (model.getName() != null && !model.getName().isBlank()) {
                String key = normalizeName(model.getName());
                TrackModel existing = result.get(key);
                if (existing == null) {
                    result.put(key, model);
                } else if (!hasModelGeometry(existing) && hasModelGeometry(model)) {
                    result.put(key, model);
                }
            }
        }
        return result;
    }

    private TrackModel findModelForBox(Map<String, TrackModel> modelsByName, TrackBox box) {
        if (box.getModelName() == null || box.getModelName().isBlank()) {
            return null;
        }
        return modelsByName.get(normalizeName(box.getModelName()));
    }

    private boolean worldBoundsIntersectScreen(
            PerspectiveCamera camera,
            Vec3[] worldPoints,
            int screenWidth,
            int screenHeight) {
        float minX = Float.POSITIVE_INFINITY;
        float maxX = Float.NEGATIVE_INFINITY;
        float minY = Float.POSITIVE_INFINITY;
        float maxY = Float.NEGATIVE_INFINITY;
        int visibleCount = 0;
        for (Vec3 world : worldPoints) {
            ProjectedVertex projected = camera.project(world);
            if (projected == null) {
                continue;
            }
            visibleCount++;
            float sx = projected.screenX();
            float sy = projected.screenY();
            minX = Math.min(minX, sx);
            maxX = Math.max(maxX, sx);
            minY = Math.min(minY, sy);
            maxY = Math.max(maxY, sy);
        }
        if (visibleCount == 0) {
            return false;
        }
        if (visibleCount < worldPoints.length) {
            return true;
        }
        int m = VIEW_CULL_MARGIN;
        return !(maxX < -m || minX > screenWidth + m || maxY < -m || minY > screenHeight + m);
    }

    private void drawWorldLine(
            int[] pixels,
            int width,
            int height,
            PerspectiveCamera camera,
            Vec3 worldA,
            Vec3 worldB,
            int color) {
        ClippedLine clipped = clipWorldLine(camera, worldA, worldB);
        if (clipped == null) {
            return;
        }
        ProjectedVertex a = camera.project(clipped.worldA());
        ProjectedVertex b = camera.project(clipped.worldB());
        if (a == null || b == null) {
            return;
        }
        drawLine(
                pixels,
                width,
                height,
                Math.round(a.screenX()),
                Math.round(a.screenY()),
                Math.round(b.screenX()),
                Math.round(b.screenY()),
                color);
    }

    /**
     * Perspective terrain grid edges: only draw where not occluded by nearer terrain (depth buffer).
     */
    private void drawWorldLineDepthTested(
            int[] pixels,
            float[] depthBuffer,
            int width,
            int height,
            PerspectiveCamera camera,
            Vec3 worldA,
            Vec3 worldB,
            int color) {
        ClippedLine clipped = clipWorldLine(camera, worldA, worldB);
        if (clipped == null) {
            return;
        }
        CameraSpacePoint ca = camera.toCameraSpace(clipped.worldA());
        CameraSpacePoint cb = camera.toCameraSpace(clipped.worldB());
        float z0 = ca.cameraZ();
        float z1 = cb.cameraZ();
        if (z0 <= 0.0f || z1 <= 0.0f) {
            return;
        }
        ProjectedVertex pa = camera.project(clipped.worldA());
        ProjectedVertex pb = camera.project(clipped.worldB());
        if (pa == null || pb == null) {
            return;
        }
        drawLineDepthTested(
                pixels,
                depthBuffer,
                width,
                height,
                Math.round(pa.screenX()),
                Math.round(pa.screenY()),
                Math.round(pb.screenX()),
                Math.round(pb.screenY()),
                z0,
                z1,
                color);
    }

    private void drawLineDepthTested(
            int[] pixels,
            float[] depthBuffer,
            int width,
            int height,
            int x0,
            int y0,
            int x1,
            int y1,
            float z0,
            float z1,
            int color) {
        float invZ0 = 1.0f / z0;
        float invZ1 = 1.0f / z1;
        int adx = Math.abs(x1 - x0);
        int ady = Math.abs(y1 - y0);
        int denom = Math.max(1, Math.max(adx, ady));
        int sx = x0 < x1 ? 1 : -1;
        int sy = y0 < y1 ? 1 : -1;
        int dx = adx;
        int dy = -ady;
        int error = dx + dy;
        int step = 0;

        while (true) {
            float t = step / (float) denom;
            float invZ = invZ0 + t * (invZ1 - invZ0);
            float zLine = 1.0f / invZ;
            plotGridLinePixel(pixels, depthBuffer, width, height, x0, y0, zLine, color);
            if (x0 == x1 && y0 == y1) {
                break;
            }
            int e2 = 2 * error;
            if (e2 >= dy) {
                error += dy;
                x0 += sx;
            }
            if (e2 <= dx) {
                error += dx;
                y0 += sy;
            }
            step++;
        }
    }

    private void plotGridLinePixel(
            int[] pixels,
            float[] depthBuffer,
            int width,
            int height,
            int x,
            int y,
            float zLine,
            int color) {
        if (x < 0 || x >= width || y < 0 || y >= height) {
            return;
        }
        int idx = y * width + x;
        float bufZ = depthBuffer[idx];
        if (bufZ == Float.POSITIVE_INFINITY) {
            return;
        }
        if (zLine > bufZ + GRID_LINE_DEPTH_EPSILON) {
            return;
        }
        setPixel(pixels, width, height, x, y, color);
    }

    private ClippedLine clipWorldLine(PerspectiveCamera camera, Vec3 worldA, Vec3 worldB) {
        CameraSpacePoint a = camera.toCameraSpace(worldA);
        CameraSpacePoint b = camera.toCameraSpace(worldB);
        float minZ = NEAR_CLIP;
        float maxZ = camera.farClipWorld();

        if ((a.cameraZ() < minZ && b.cameraZ() < minZ) || (a.cameraZ() > maxZ && b.cameraZ() > maxZ)) {
            return null;
        }

        Vec3 clippedA = worldA;
        Vec3 clippedB = worldB;
        CameraSpacePoint clippedCameraA = a;
        CameraSpacePoint clippedCameraB = b;

        if (clippedCameraA.cameraZ() < minZ) {
            float t = (minZ - clippedCameraA.cameraZ()) / (clippedCameraB.cameraZ() - clippedCameraA.cameraZ());
            clippedA = lerp(worldA, worldB, t);
            clippedCameraA = camera.toCameraSpace(clippedA);
        } else if (clippedCameraB.cameraZ() < minZ) {
            float t = (minZ - clippedCameraA.cameraZ()) / (clippedCameraB.cameraZ() - clippedCameraA.cameraZ());
            clippedB = lerp(worldA, worldB, t);
            clippedCameraB = camera.toCameraSpace(clippedB);
        }

        if (clippedCameraA.cameraZ() > maxZ) {
            float t = (maxZ - clippedCameraA.cameraZ()) / (clippedCameraB.cameraZ() - clippedCameraA.cameraZ());
            clippedA = lerp(clippedA, clippedB, t);
        } else if (clippedCameraB.cameraZ() > maxZ) {
            float t = (maxZ - clippedCameraA.cameraZ()) / (clippedCameraB.cameraZ() - clippedCameraA.cameraZ());
            clippedB = lerp(clippedA, clippedB, t);
        }
        return new ClippedLine(clippedA, clippedB);
    }

    private Vec3 lerp(Vec3 a, Vec3 b, float t) {
        return new Vec3(
                a.x() + (b.x() - a.x()) * t,
                a.y() + (b.y() - a.y()) * t,
                a.z() + (b.z() - a.z()) * t);
    }

    private void fillWorldTriangle(
            int[] pixels,
            float[] depthBuffer,
            int width,
            int height,
            PerspectiveCamera camera,
            Vec3 worldA,
            Vec3 worldB,
            Vec3 worldC,
            int color) {
        ProjectedVertex a = camera.project(worldA);
        ProjectedVertex b = camera.project(worldB);
        ProjectedVertex c = camera.project(worldC);
        if (a == null || b == null || c == null) {
            return;
        }
        rasterizeTriangle(pixels, depthBuffer, width, height, a, b, c, color);
    }

    private void fillWorldTexturedTriangle(
            int[] pixels,
            float[] depthBuffer,
            int width,
            int height,
            PerspectiveCamera camera,
            Vec3 worldA,
            Vec3 worldB,
            Vec3 worldC,
            TextureCoordinate uvA,
            TextureCoordinate uvB,
            TextureCoordinate uvC,
            TrackTexture texture,
            int[] palette,
            float brightness,
            boolean repeating) {
        ProjectedVertex a = camera.project(worldA);
        ProjectedVertex b = camera.project(worldB);
        ProjectedVertex c = camera.project(worldC);
        if (a == null || b == null || c == null) {
            return;
        }
        rasterizeTexturedTriangle(
                pixels,
                depthBuffer,
                width,
                height,
                a,
                b,
                c,
                uvA,
                uvB,
                uvC,
                texture,
                palette,
                brightness,
                repeating);
    }

    private void fillWorldTerrainTriangle(
            int[] pixels,
            float[] depthBuffer,
            int width,
            int height,
            PerspectiveCamera camera,
            Vec3 worldA,
            Vec3 worldB,
            Vec3 worldC,
            TrackDocument document,
            ViewportDefinition viewport,
            int[] palette,
            byte[] raw,
            byte[] clr,
            byte[] lte) {
        ProjectedVertex a = camera.project(worldA);
        ProjectedVertex b = camera.project(worldB);
        ProjectedVertex c = camera.project(worldC);
        if (a == null || b == null || c == null) {
            return;
        }
        rasterizeTerrainTriangle(
                pixels,
                depthBuffer,
                width,
                height,
                a,
                b,
                c,
                worldA,
                worldB,
                worldC,
                document,
                viewport,
                palette,
                raw,
                clr,
                lte);
    }

    private void drawDisc(int[] pixels, int width, int height, int centerX, int centerY, int radius, int color) {
        for (int dy = -radius; dy <= radius; dy++) {
            for (int dx = -radius; dx <= radius; dx++) {
                if (dx * dx + dy * dy <= radius * radius) {
                    setPixel(pixels, width, height, centerX + dx, centerY + dy, color);
                }
            }
        }
    }

    private void drawLine(int[] pixels, int width, int height, int x0, int y0, int x1, int y1, int color) {
        int dx = Math.abs(x1 - x0);
        int sx = x0 < x1 ? 1 : -1;
        int dy = -Math.abs(y1 - y0);
        int sy = y0 < y1 ? 1 : -1;
        int error = dx + dy;

        while (true) {
            setPixel(pixels, width, height, x0, y0, color);
            if (x0 == x1 && y0 == y1) {
                break;
            }
            int e2 = 2 * error;
            if (e2 >= dy) {
                error += dy;
                x0 += sx;
            }
            if (e2 <= dx) {
                error += dx;
                y0 += sy;
            }
        }
    }

    private void drawRect(int[] pixels, int width, int height, int x, int y, int rectWidth, int rectHeight, int color) {
        drawLine(pixels, width, height, x, y, x + rectWidth, y, color);
        drawLine(pixels, width, height, x + rectWidth, y, x + rectWidth, y + rectHeight, color);
        drawLine(pixels, width, height, x + rectWidth, y + rectHeight, x, y + rectHeight, color);
        drawLine(pixels, width, height, x, y + rectHeight, x, y, color);
    }

    private void fillTriangle2D(
            int[] pixels,
            int width,
            int height,
            int ax,
            int ay,
            int bx,
            int by,
            int cx,
            int cy,
            int color) {
        float area = edgeFunction(ax, ay, bx, by, cx, cy);
        if (Math.abs(area) < 0.0001f) {
            return;
        }
        int minX = Math.max(0, Math.min(ax, Math.min(bx, cx)));
        int maxX = Math.min(width - 1, Math.max(ax, Math.max(bx, cx)));
        int minY = Math.max(0, Math.min(ay, Math.min(by, cy)));
        int maxY = Math.min(height - 1, Math.max(ay, Math.max(by, cy)));
        for (int y = minY; y <= maxY; y++) {
            for (int x = minX; x <= maxX; x++) {
                float px = x + 0.5f;
                float py = y + 0.5f;
                float w0 = edgeFunction(bx, by, cx, cy, px, py);
                float w1 = edgeFunction(cx, cy, ax, ay, px, py);
                float w2 = edgeFunction(ax, ay, bx, by, px, py);
                if ((area > 0.0f && w0 >= 0.0f && w1 >= 0.0f && w2 >= 0.0f)
                        || (area < 0.0f && w0 <= 0.0f && w1 <= 0.0f && w2 <= 0.0f)) {
                    setPixel(pixels, width, height, x, y, color);
                }
            }
        }
    }

    private void drawWorldText(
            int[] pixels,
            int width,
            int height,
            PerspectiveCamera camera,
            Vec3 worldPoint,
            String text,
            int color) {
        ProjectedVertex projected = camera.project(worldPoint);
        if (projected == null) {
            return;
        }
        drawCenteredText(pixels, width, height, Math.round(projected.screenX()), Math.round(projected.screenY()), text, color);
    }

    private void drawCenteredText(
            int[] pixels,
            int width,
            int height,
            int centerX,
            int centerY,
            String text,
            int color) {
        if (text == null || text.isBlank()) {
            return;
        }
        String upper = text.toUpperCase(Locale.ROOT);
        int glyphWidth = 5;
        int glyphHeight = 7;
        int spacing = 1;
        int totalWidth = upper.length() * glyphWidth + Math.max(0, upper.length() - 1) * spacing;
        int cursorX = centerX - totalWidth / 2;
        int cursorY = centerY - glyphHeight / 2;
        for (int i = 0; i < upper.length(); i++) {
            drawGlyph(pixels, width, height, cursorX, cursorY, upper.charAt(i), color);
            cursorX += glyphWidth + spacing;
        }
    }

    private void drawGlyph(int[] pixels, int width, int height, int x, int y, char glyph, int color) {
        String[] rows = glyphRows(glyph);
        if (rows == null) {
            return;
        }
        for (int row = 0; row < rows.length; row++) {
            String data = rows[row];
            for (int column = 0; column < data.length(); column++) {
                if (data.charAt(column) == '1') {
                    setPixel(pixels, width, height, x + column, y + row, color);
                }
            }
        }
    }

    private String[] glyphRows(char glyph) {
        return switch (glyph) {
            case '0' -> new String[] {"01110", "10001", "10011", "10101", "11001", "10001", "01110"};
            case '1' -> new String[] {"00100", "01100", "00100", "00100", "00100", "00100", "01110"};
            case '2' -> new String[] {"01110", "10001", "00001", "00010", "00100", "01000", "11111"};
            case '3' -> new String[] {"11110", "00001", "00001", "01110", "00001", "00001", "11110"};
            case '4' -> new String[] {"00010", "00110", "01010", "10010", "11111", "00010", "00010"};
            case '5' -> new String[] {"11111", "10000", "10000", "11110", "00001", "00001", "11110"};
            case '6' -> new String[] {"01110", "10000", "10000", "11110", "10001", "10001", "01110"};
            case '7' -> new String[] {"11111", "00001", "00010", "00100", "01000", "01000", "01000"};
            case '8' -> new String[] {"01110", "10001", "10001", "01110", "10001", "10001", "01110"};
            case '9' -> new String[] {"01110", "10001", "10001", "01111", "00001", "00001", "01110"};
            case 'B' -> new String[] {"11110", "10001", "10001", "11110", "10001", "10001", "11110"};
            case 'O' -> new String[] {"01110", "10001", "10001", "10001", "10001", "10001", "01110"};
            case 'X' -> new String[] {"10001", "01010", "00100", "00100", "00100", "01010", "10001"};
            default -> null;
        };
    }

    private void setPixel(int[] pixels, int width, int height, int x, int y, int color) {
        if (x >= 0 && x < width && y >= 0 && y < height) {
            pixels[y * width + x] = alphaBlend(pixels[y * width + x], color);
        }
    }

    private int modulateColor(int argb, float scale) {
        int a = (argb >>> 24) & 0xFF;
        int r = Math.min(255, Math.max(0, Math.round(((argb >>> 16) & 0xFF) * scale)));
        int g = Math.min(255, Math.max(0, Math.round(((argb >>> 8) & 0xFF) * scale)));
        int b = Math.min(255, Math.max(0, Math.round((argb & 0xFF) * scale)));
        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    private int blend(int base, int overlay, float amount) {
        float keep = 1.0f - amount;
        int r = Math.round(((base >>> 16) & 0xFF) * keep + ((overlay >>> 16) & 0xFF) * amount);
        int g = Math.round(((base >>> 8) & 0xFF) * keep + ((overlay >>> 8) & 0xFF) * amount);
        int b = Math.round((base & 0xFF) * keep + (overlay & 0xFF) * amount);
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }

    private int alphaBlend(int base, int overlay) {
        int alpha = (overlay >>> 24) & 0xFF;
        if (alpha == 0xFF) {
            return overlay;
        }
        return blend(base, overlay | 0xFF000000, alpha / 255.0f);
    }

    private int shadeFace(int baseColor, Vec3 a, Vec3 b, Vec3 c) {
        return modulateColor(baseColor, faceBrightness(a, b, c));
    }

    private float faceBrightness(Vec3 a, Vec3 b, Vec3 c) {
        Vec3 normal = b.subtract(a).cross(c.subtract(a)).normalize();
        float diffuse = Math.max(0.0f, normal.dot(LIGHT_DIRECTION));
        return 0.30f + diffuse * 0.70f;
    }

    private void rasterizeTriangle(
            int[] pixels,
            float[] depthBuffer,
            int width,
            int height,
            ProjectedVertex a,
            ProjectedVertex b,
            ProjectedVertex c,
            int color) {
        float area = edgeFunction(a.screenX(), a.screenY(), b.screenX(), b.screenY(), c.screenX(), c.screenY());
        if (Math.abs(area) < 0.0001f) {
            return;
        }

        int minX = clamp((int) Math.floor(Math.min(a.screenX(), Math.min(b.screenX(), c.screenX()))), 0, width - 1);
        int maxX = clamp((int) Math.ceil(Math.max(a.screenX(), Math.max(b.screenX(), c.screenX()))), 0, width - 1);
        int minY = clamp((int) Math.floor(Math.min(a.screenY(), Math.min(b.screenY(), c.screenY()))), 0, height - 1);
        int maxY = clamp((int) Math.ceil(Math.max(a.screenY(), Math.max(b.screenY(), c.screenY()))), 0, height - 1);
        boolean positive = area > 0.0f;

        for (int y = minY; y <= maxY; y++) {
            float py = y + 0.5f;
            for (int x = minX; x <= maxX; x++) {
                float px = x + 0.5f;
                float w0 = edgeFunction(b.screenX(), b.screenY(), c.screenX(), c.screenY(), px, py);
                float w1 = edgeFunction(c.screenX(), c.screenY(), a.screenX(), a.screenY(), px, py);
                float w2 = edgeFunction(a.screenX(), a.screenY(), b.screenX(), b.screenY(), px, py);
                if ((positive && (w0 < 0.0f || w1 < 0.0f || w2 < 0.0f))
                        || (!positive && (w0 > 0.0f || w1 > 0.0f || w2 > 0.0f))) {
                    continue;
                }

                w0 /= area;
                w1 /= area;
                w2 /= area;
                float depth = a.depth() * w0 + b.depth() * w1 + c.depth() * w2;
                int index = y * width + x;
                if (depth < depthBuffer[index]) {
                    depthBuffer[index] = depth;
                    pixels[index] = color;
                }
            }
        }
    }

    private void rasterizeTexturedTriangle(
            int[] pixels,
            float[] depthBuffer,
            int width,
            int height,
            ProjectedVertex a,
            ProjectedVertex b,
            ProjectedVertex c,
            TextureCoordinate uvA,
            TextureCoordinate uvB,
            TextureCoordinate uvC,
            TrackTexture texture,
            int[] palette,
            float brightness,
            boolean repeating) {
        float area = edgeFunction(a.screenX(), a.screenY(), b.screenX(), b.screenY(), c.screenX(), c.screenY());
        if (Math.abs(area) < 0.0001f) {
            return;
        }

        int minX = clamp((int) Math.floor(Math.min(a.screenX(), Math.min(b.screenX(), c.screenX()))), 0, width - 1);
        int maxX = clamp((int) Math.ceil(Math.max(a.screenX(), Math.max(b.screenX(), c.screenX()))), 0, width - 1);
        int minY = clamp((int) Math.floor(Math.min(a.screenY(), Math.min(b.screenY(), c.screenY()))), 0, height - 1);
        int maxY = clamp((int) Math.ceil(Math.max(a.screenY(), Math.max(b.screenY(), c.screenY()))), 0, height - 1);
        boolean positive = area > 0.0f;

        float invZA = 1.0f / a.depth();
        float invZB = 1.0f / b.depth();
        float invZC = 1.0f / c.depth();
        float uOverZA = uvA.u() * invZA;
        float uOverZB = uvB.u() * invZB;
        float uOverZC = uvC.u() * invZC;
        float vOverZA = uvA.v() * invZA;
        float vOverZB = uvB.v() * invZB;
        float vOverZC = uvC.v() * invZC;

        for (int y = minY; y <= maxY; y++) {
            float py = y + 0.5f;
            for (int x = minX; x <= maxX; x++) {
                float px = x + 0.5f;
                float w0 = edgeFunction(b.screenX(), b.screenY(), c.screenX(), c.screenY(), px, py);
                float w1 = edgeFunction(c.screenX(), c.screenY(), a.screenX(), a.screenY(), px, py);
                float w2 = edgeFunction(a.screenX(), a.screenY(), b.screenX(), b.screenY(), px, py);
                if ((positive && (w0 < 0.0f || w1 < 0.0f || w2 < 0.0f))
                        || (!positive && (w0 > 0.0f || w1 > 0.0f || w2 > 0.0f))) {
                    continue;
                }

                w0 /= area;
                w1 /= area;
                w2 /= area;
                float depth = a.depth() * w0 + b.depth() * w1 + c.depth() * w2;
                int index = y * width + x;
                if (depth >= depthBuffer[index]) {
                    continue;
                }

                float invZ = invZA * w0 + invZB * w1 + invZC * w2;
                if (invZ <= 0.0f) {
                    continue;
                }

                float u = (uOverZA * w0 + uOverZB * w1 + uOverZC * w2) / invZ;
                float v = (vOverZA * w0 + vOverZB * w1 + vOverZC * w2) / invZ;
                int color = sampleTexture(texture, u, v, repeating, palette);
                pixels[index] = modulateColor(color, brightness);
                depthBuffer[index] = depth;
            }
        }
    }

    private void rasterizeTerrainTriangle(
            int[] pixels,
            float[] depthBuffer,
            int width,
            int height,
            ProjectedVertex a,
            ProjectedVertex b,
            ProjectedVertex c,
            Vec3 worldA,
            Vec3 worldB,
            Vec3 worldC,
            TrackDocument document,
            ViewportDefinition viewport,
            int[] palette,
            byte[] raw,
            byte[] clr,
            byte[] lte) {
        float area = edgeFunction(a.screenX(), a.screenY(), b.screenX(), b.screenY(), c.screenX(), c.screenY());
        if (Math.abs(area) < 0.0001f) {
            return;
        }

        int minX = clamp((int) Math.floor(Math.min(a.screenX(), Math.min(b.screenX(), c.screenX()))), 0, width - 1);
        int maxX = clamp((int) Math.ceil(Math.max(a.screenX(), Math.max(b.screenX(), c.screenX()))), 0, width - 1);
        int minY = clamp((int) Math.floor(Math.min(a.screenY(), Math.min(b.screenY(), c.screenY()))), 0, height - 1);
        int maxY = clamp((int) Math.ceil(Math.max(a.screenY(), Math.max(b.screenY(), c.screenY()))), 0, height - 1);
        boolean positive = area > 0.0f;

        for (int y = minY; y <= maxY; y++) {
            float py = y + 0.5f;
            for (int x = minX; x <= maxX; x++) {
                float px = x + 0.5f;
                float w0 = edgeFunction(b.screenX(), b.screenY(), c.screenX(), c.screenY(), px, py);
                float w1 = edgeFunction(c.screenX(), c.screenY(), a.screenX(), a.screenY(), px, py);
                float w2 = edgeFunction(a.screenX(), a.screenY(), b.screenX(), b.screenY(), px, py);
                if ((positive && (w0 < 0.0f || w1 < 0.0f || w2 < 0.0f))
                        || (!positive && (w0 > 0.0f || w1 > 0.0f || w2 > 0.0f))) {
                    continue;
                }

                w0 /= area;
                w1 /= area;
                w2 /= area;
                float depth = a.depth() * w0 + b.depth() * w1 + c.depth() * w2;
                int index = y * width + x;
                if (depth >= depthBuffer[index]) {
                    continue;
                }

                int worldX = Math.round(worldA.x() * w0 + worldB.x() * w1 + worldC.x() * w2);
                int worldY = Math.round(worldA.y() * w0 + worldB.y() * w1 + worldC.y() * w2);
                if (!isTrackWorldCoordinate(worldX, worldY)) {
                    continue;
                }

                int gx = clamp(worldX / ViewportDefinition.GRID_CELL_SIZE, 0, renderTerrainGridCells - 1);
                int gy = clamp(worldY / ViewportDefinition.GRID_CELL_SIZE, 0, renderTerrainGridCells - 1);
                int localX = worldX & (ViewportDefinition.GRID_CELL_SIZE - 1);
                int localY = worldY & (ViewportDefinition.GRID_CELL_SIZE - 1);
                int terrainIndex = gx + gy * renderTerrainGridCells;
                pixels[index] = sampleTerrainColor(document, viewport, palette, raw, clr, lte, terrainIndex, localX, localY);
                depthBuffer[index] = depth;
            }
        }
    }

    private float edgeFunction(float ax, float ay, float bx, float by, float px, float py) {
        return (px - ax) * (by - ay) - (py - ay) * (bx - ax);
    }

    private int sampleTexture(TrackTexture texture, float u, float v, boolean repeating, int[] palette) {
        byte[] data = texture.getData();
        int width = texture.getWidth();
        int height = texture.getHeight();
        if (data == null || width < 1 || height < 1 || data.length < width * height) {
            return MODEL_FILL;
        }

        float sampleU = repeating ? fract(u) : clamp01(u / Math.max(1.0f, width - 1.0f));
        float sampleV = repeating ? fract(v) : clamp01(v / Math.max(1.0f, height - 1.0f));
        int x = clamp((int) (sampleU * (width - 1)), 0, width - 1);
        int y = clamp((int) (sampleV * (height - 1)), 0, height - 1);
        int[] argbTex = getCachedTextureArgb(texture);
        if (argbTex != null) {
            return argbTex[x + y * width];
        }
        int paletteIndex = Byte.toUnsignedInt(data[x + y * width]);
        return palette[clamp(paletteIndex, 0, palette.length - 1)];
    }

    private boolean usesTerrainTextures(ViewportDefinition viewport) {
        return viewport.terrainDisplayMode() != ViewportDefinition.TerrainDisplayMode.GRID_ONLY;
    }

    private boolean showTerrainGrid(ViewportDefinition viewport) {
        return viewport.terrainDisplayMode() != ViewportDefinition.TerrainDisplayMode.TEXTURED;
    }

    private int clamp(int value, int min, int max) {
        if (value < min) {
            return min;
        }
        if (value > max) {
            return max;
        }
        return value;
    }

    private boolean isTrackWorldCoordinate(int worldX, int worldY) {
        return worldX >= 0
                && worldX < renderTrackWorldExtent
                && worldY >= 0
                && worldY < renderTrackWorldExtent;
    }

    private boolean hasModelGeometry(TrackModel model) {
        return model != null && model.getVertices() != null && !model.getVertices().isEmpty();
    }

    private int ceilToMultiple(int value, int step) {
        return Math.floorDiv(value + step - 1, step) * step;
    }

    private float clamp01(float value) {
        if (value < 0.0f) {
            return 0.0f;
        }
        if (value > 1.0f) {
            return 1.0f;
        }
        return value;
    }

    private float fract(float value) {
        return value - (float) Math.floor(value);
    }

    private String normalizeName(String value) {
        String upper = value == null ? "" : value.trim().toUpperCase(Locale.ROOT);
        int slash = Math.max(upper.lastIndexOf('/'), upper.lastIndexOf('\\'));
        return slash >= 0 ? upper.substring(slash + 1) : upper;
    }

    private TextureCoordinate[] polygonTextureCoordinates(TrackModelPolygon polygon, TrackTexture texture) {
        int[] u = polygon.textureU();
        int[] v = polygon.textureV();
        if (u == null || v == null || u.length != polygon.vertexIndices().length || v.length != polygon.vertexIndices().length) {
            return null;
        }
        TextureCoordinate[] coordinates = new TextureCoordinate[u.length];
        float tw = texture != null ? texture.getWidth() : 256;
        float th = texture != null ? texture.getHeight() : 256;
        float legacyTexelBias = texture != null && texture.getWidth() == 64 ? 0.25f : 1.0f;
        float inv = 1.0f / TrackModelBinDecoder.BIN_TEXTURE_UV_SCALE;
        for (int i = 0; i < u.length; i++) {
            float uPx = u[i] * inv * tw * legacyTexelBias;
            float vPx = v[i] * inv * th * legacyTexelBias;
            coordinates[i] = new TextureCoordinate(uPx, vPx);
        }
        return coordinates;
    }

    private Vec3 rotateZ(Vec3 vector, float radians) {
        float cos = (float) Math.cos(radians);
        float sin = (float) Math.sin(radians);
        return new Vec3(
                vector.x() * cos - vector.y() * sin,
                vector.x() * sin + vector.y() * cos,
                vector.z());
    }

    private Vec3 rotateX(Vec3 vector, float radians) {
        float cos = (float) Math.cos(radians);
        float sin = (float) Math.sin(radians);
        return new Vec3(
                vector.x(),
                vector.y() * cos - vector.z() * sin,
                vector.y() * sin + vector.z() * cos);
    }

    private Vec3 rotateY(Vec3 vector, float radians) {
        float cos = (float) Math.cos(radians);
        float sin = (float) Math.sin(radians);
        return new Vec3(
                vector.x() * cos + vector.z() * sin,
                vector.y(),
                -vector.x() * sin + vector.z() * cos);
    }

    private record Projection(
            int minWorldX,
            int maxWorldX,
            int minWorldY,
            int maxWorldY,
            int width,
            int height) {

        private static Projection fromViewport(ViewportDefinition viewport, int width, int height) {
            int halfWidth = viewport.visibleWorldWidth() / 2;
            int halfHeight = viewport.visibleWorldHeight() / 2;
            return new Projection(
                    viewport.centerWorldX() - halfWidth,
                    viewport.centerWorldX() + halfWidth,
                    viewport.centerWorldY() - halfHeight,
                    viewport.centerWorldY() + halfHeight,
                    width,
                    height);
        }

        private int pixelToWorldX(int pixelX) {
            return minWorldX + Math.round((pixelX / (float) Math.max(1, width - 1)) * (maxWorldX - minWorldX));
        }

        private int pixelToWorldY(int pixelY) {
            return maxWorldY - Math.round((pixelY / (float) Math.max(1, height - 1)) * (maxWorldY - minWorldY));
        }

        private int worldToPixelX(int worldX) {
            return Math.round(((worldX - minWorldX) / (float) Math.max(1, maxWorldX - minWorldX)) * (width - 1));
        }

        private int worldToPixelY(int worldY) {
            return Math.round(((maxWorldY - worldY) / (float) Math.max(1, maxWorldY - minWorldY)) * (height - 1));
        }
    }

    private record PerspectiveCamera(
            Vec3 position,
            Vec3 right,
            Vec3 up,
            Vec3 forward,
            float focalLength,
            int width,
            int height,
            int farClipWorld) {

        private static PerspectiveCamera fromViewport(ViewportDefinition viewport, int width, int height) {
            float yaw = (float) Math.toRadians(viewport.yawDegrees());
            float pitch = (float) Math.toRadians(viewport.pitchDegrees());
            Vec3 forward = new Vec3(
                    (float) (Math.sin(yaw) * Math.cos(pitch)),
                    (float) (Math.cos(yaw) * Math.cos(pitch)),
                    (float) Math.sin(pitch));
            Vec3 right = new Vec3((float) Math.cos(yaw), (float) -Math.sin(yaw), 0.0f).normalize();
            Vec3 up = right.cross(forward).normalize();
            float focalLength = (width / 2.0f) / (float) Math.tan(Math.toRadians(viewport.fovDegrees() / 2.0f));
            return new PerspectiveCamera(
                    new Vec3(viewport.cameraWorldX(), viewport.cameraWorldY(), viewport.cameraWorldZ()),
                    right,
                    up,
                    forward.normalize(),
                    focalLength,
                    width,
                    height,
                    viewport.farClipWorld());
        }

        private CameraSpacePoint toCameraSpace(Vec3 worldPoint) {
            Vec3 delta = worldPoint.subtract(position);
            return new CameraSpacePoint(
                    worldPoint,
                    delta.dot(right),
                    delta.dot(up),
                    delta.dot(forward));
        }

        private ProjectedVertex project(Vec3 worldPoint) {
            CameraSpacePoint point = toCameraSpace(worldPoint);
            float cameraX = point.cameraX();
            float cameraY = point.cameraY();
            float cameraZ = point.cameraZ();
            if (cameraZ <= NEAR_CLIP || cameraZ > farClipWorld) {
                return null;
            }
            float screenX = (width / 2.0f) + (cameraX * focalLength / cameraZ);
            float screenY = (height / 2.0f) - (cameraY * focalLength / cameraZ);
            return new ProjectedVertex(screenX, screenY, cameraZ);
        }
    }

    private record ProjectedVertex(float screenX, float screenY, float depth) {
    }

    private record CameraSpacePoint(Vec3 worldPoint, float cameraX, float cameraY, float cameraZ) {
    }

    private record ClippedLine(Vec3 worldA, Vec3 worldB) {
    }

    private record TextureCoordinate(float u, float v) {
    }

    private record Vec3(float x, float y, float z) {
        private Vec3 add(Vec3 other) {
            return new Vec3(x + other.x, y + other.y, z + other.z);
        }

        private Vec3 subtract(Vec3 other) {
            return new Vec3(x - other.x, y - other.y, z - other.z);
        }

        private float dot(Vec3 other) {
            return x * other.x + y * other.y + z * other.z;
        }

        private Vec3 cross(Vec3 other) {
            return new Vec3(
                    y * other.z - z * other.y,
                    z * other.x - x * other.z,
                    x * other.y - y * other.x);
        }

        private Vec3 normalize() {
            float length = (float) Math.sqrt(dot(this));
            if (length < 0.0001f) {
                return new Vec3(0.0f, 0.0f, 0.0f);
            }
            return new Vec3(x / length, y / length, z / length);
        }
    }

    private record ModelAnchor(float offsetX, float offsetY, float offsetZ) {
    }

}
