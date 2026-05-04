package com.mtm2.jtraxx.render.software;

import static com.mtm2.jtraxx.render.software.SoftwareColorMath.applyDisplayGamma;
import static com.mtm2.jtraxx.render.software.SoftwareColorMath.blend;

import com.mtm2.jtraxx.domain.track.TrackDocument;
import com.mtm2.jtraxx.domain.track.TrackTexture;
import com.mtm2.jtraxx.render.api.MapRenderer;
import com.mtm2.jtraxx.render.api.RenderFrame;
import com.mtm2.jtraxx.render.api.ViewportDefinition;
import java.util.Arrays;
import java.util.Map;

/**
 * First-pass software renderer that supports both top-down preview mode and
 * a navigable perspective wireframe viewport.
 */
public final class SoftwareMapRenderer implements MapRenderer {
    private static final int GRID_COLOR = 0xA0FFFFFF;
    private static final int SKY_TOP = 0xFF24384D;
    private static final int SKY_BOTTOM = 0xFF62708A;
    private static final int MODEL_FILL = 0xFF444444;

    /** Set at the start of each {@link #render}; replaces the old fixed 256×256 assumption. */
    private int renderTerrainGridCells = 256;
    private int renderTrackWorldExtent = 256 * 64;
    private final SoftwareTextureSampler textureSampler = new SoftwareTextureSampler(MODEL_FILL);
    private final SoftwareTerrainSampler terrainSampler = new SoftwareTerrainSampler(textureSampler);
    private final SoftwareRasterizer rasterizer = new SoftwareRasterizer(textureSampler);
    private final SoftwareTerrainRenderer terrainRenderer = new SoftwareTerrainRenderer(terrainSampler, rasterizer);
    private final SoftwareModelRenderer modelRenderer = new SoftwareModelRenderer(rasterizer);
    private final SoftwareOverlayRenderer overlayRenderer = new SoftwareOverlayRenderer(rasterizer, textureSampler);
    private final SoftwareGroundBoxRenderer groundBoxRenderer = new SoftwareGroundBoxRenderer(terrainSampler, rasterizer);
    private final TopDownTerrainCache topDownTerrainCache = new TopDownTerrainCache();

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
        int[] palette = textureSampler.buildPalette(document);
        textureSampler.ensureCaches(document, palette);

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
        textureSampler.invalidate();
        topDownTerrainCache.invalidate();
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
        if (!topDownTerrainCache.copyIfMatches(pixels, width, height, viewport, contentStamp)) {
            terrainRenderer.renderTopDown(
                    document,
                    viewport,
                    palette,
                    pixels,
                    width,
                    height,
                    projection,
                    renderTerrainGridCells,
                    renderTrackWorldExtent);
            topDownTerrainCache.store(pixels, width, height, viewport, contentStamp);
        }
        if (terrainSampler.showTerrainGrid(viewport)) {
            drawGridTopDown(pixels, width, height, projection);
        }
        overlayRenderer.renderRaceTrackLayerTopDown(document, viewport, palette, pixels, width, height, projection);
        overlayRenderer.renderCoursesTopDown(document, viewport, pixels, width, height, projection);
        if (viewport.showObjects()) {
            overlayRenderer.drawBoxesTopDown(document.getBoxes(), pixels, width, height, projection, viewport.selectedBoxIndex());
            overlayRenderer.drawTrucksTopDown(document.getTrucks(), pixels, width, height, projection);
        }
        if (viewport.showGroundBoxes()) {
            groundBoxRenderer.drawTopDown(document.getGroundBoxes(), viewport, pixels, width, height, projection);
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
        Map<String, Integer> modelTextureColors =
                textureSampler.buildRepresentativeTextureColors(document.getModelTextures(), palette);
        Map<String, TrackTexture> modelTexturesByName = textureSampler.indexTextures(document.getModelTextures());
        Map<String, Integer> terrainTextureColors =
                textureSampler.buildRepresentativeTextureColors(document.getTextures(), palette);

        if (viewport.showBackdrop()) {
            modelRenderer.fillBackdropPerspective(
                    document,
                    pixels,
                    width,
                    height,
                    camera,
                    modelTextureColors,
                    modelTexturesByName,
                    palette);
        }
        terrainRenderer.renderPerspective(
                document,
                viewport,
                pixels,
                depthBuffer,
                width,
                height,
                camera,
                palette,
                renderTerrainGridCells,
                renderTrackWorldExtent);
        overlayRenderer.renderRaceTrackLayerPerspective(document, viewport, pixels, depthBuffer, width, height, camera, terrainTextureColors);
        if (viewport.showWater()
                && viewport.waterRenderStyle() == ViewportDefinition.WaterRenderStyle.FLAT_BLUE_GRID
                && document.getWaterLevel() > 0) {
            terrainRenderer.drawFlatWaterPlaneGridPerspective(
                    document,
                    viewport,
                    pixels,
                    depthBuffer,
                    width,
                    height,
                    camera,
                    renderTerrainGridCells,
                    renderTrackWorldExtent);
        }
        if (viewport.showObjects()) {
            modelRenderer.fillBoxesPerspective(document, viewport, pixels, depthBuffer, width, height, camera, modelTextureColors, modelTexturesByName, palette);
        }
        if (viewport.showGroundBoxes()) {
            groundBoxRenderer.fillPerspective(document, pixels, depthBuffer, width, height, camera, palette, renderTerrainGridCells);
        }

        overlayRenderer.renderCoursesPerspective(document, viewport, pixels, width, height, camera);
        if (viewport.showObjects()) {
            modelRenderer.drawBoxesPerspective(document, viewport, pixels, width, height, camera);
            overlayRenderer.drawTrucksPerspective(document.getTrucks(), pixels, width, height, camera);
        }
        if (viewport.showGroundBoxes()) {
            groundBoxRenderer.drawPerspective(document.getGroundBoxes(), viewport, pixels, width, height, camera);
        }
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

    private void fillPerspectiveBackground(int[] pixels, int width, int height) {
        for (int y = 0; y < height; y++) {
            float t = y / (float) Math.max(1, height - 1);
            int color = blend(SKY_TOP, SKY_BOTTOM, t);
            for (int x = 0; x < width; x++) {
                pixels[y * width + x] = color;
            }
        }
    }

    private void drawGridTopDown(int[] pixels, int width, int height, Projection projection) {
        int firstGridX = Math.floorDiv(projection.minWorldX(), ViewportDefinition.GRID_CELL_SIZE)
                * ViewportDefinition.GRID_CELL_SIZE;
        int lastGridX = ceilToMultiple(projection.maxWorldX(), ViewportDefinition.GRID_CELL_SIZE);
        for (int worldX = firstGridX; worldX <= lastGridX; worldX += ViewportDefinition.GRID_CELL_SIZE) {
            int pixelX = projection.worldToPixelX(worldX);
            rasterizer.drawLine(pixels, width, height, pixelX, 0, pixelX, height - 1, GRID_COLOR);
        }

        int firstGridY = Math.floorDiv(projection.minWorldY(), ViewportDefinition.GRID_CELL_SIZE)
                * ViewportDefinition.GRID_CELL_SIZE;
        int lastGridY = ceilToMultiple(projection.maxWorldY(), ViewportDefinition.GRID_CELL_SIZE);
        for (int worldY = firstGridY; worldY <= lastGridY; worldY += ViewportDefinition.GRID_CELL_SIZE) {
            int pixelY = projection.worldToPixelY(worldY);
            rasterizer.drawLine(pixels, width, height, 0, pixelY, width - 1, pixelY, GRID_COLOR);
        }
    }

    private int ceilToMultiple(int value, int step) {
        return Math.floorDiv(value + step - 1, step) * step;
    }

}



