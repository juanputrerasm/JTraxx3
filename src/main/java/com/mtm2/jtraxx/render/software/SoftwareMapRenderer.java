package com.mtm2.jtraxx.render.software;

import static com.mtm2.jtraxx.render.software.SoftwareColorMath.applyDisplayGamma;

import com.mtm2.jtraxx.domain.track.TrackDocument;
import com.mtm2.jtraxx.domain.track.TrackTexture;
import com.mtm2.jtraxx.render.api.LightingSettings;
import com.mtm2.jtraxx.render.api.MapRenderer;
import com.mtm2.jtraxx.render.api.RenderFrame;
import com.mtm2.jtraxx.render.api.ViewportColors;
import com.mtm2.jtraxx.render.api.ViewportDefinition;
import java.util.Arrays;
import java.util.Map;

/**
 * First-pass software renderer that supports both top-down preview mode and
 * a navigable perspective wireframe viewport.
 */
public final class SoftwareMapRenderer implements MapRenderer {
    private static final int MODEL_FILL = 0xFF444444;

    /** Set at the start of each {@link #render}; replaces the old fixed 256×256 assumption. */
    private int renderTerrainGridCells = 256;
    private int renderTrackWorldExtent = 256 * 64;
    private final SoftwareTextureSampler textureSampler = new SoftwareTextureSampler(MODEL_FILL);
    private final SoftwareTerrainSampler terrainSampler = new SoftwareTerrainSampler(textureSampler);
    private final SoftwareRasterizer rasterizer = new SoftwareRasterizer(textureSampler);
    private final SoftwareMapFrameSetup mapFrameSetup = new SoftwareMapFrameSetup(rasterizer);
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

    @Override
    public void setViewportColors(ViewportColors colors) {
        mapFrameSetup.setColors(colors);
        terrainRenderer.setColors(colors);
        overlayRenderer.setColors(colors);
    }

    public void setLighting(LightingSettings lighting) {
        terrainRenderer.setLighting(lighting);
        modelRenderer.setLighting(lighting);
        groundBoxRenderer.setLighting(lighting);
    }

    /**
     * Clears cached per-texture ARGB tiles. Call after mutating {@link TrackTexture#getData()} in place
     * (e.g. palette remapping) so the next render recomputes samples.
     */
    @Override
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
        long contentStamp = mapFrameSetup.trackVisualStamp(document);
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
            mapFrameSetup.drawGridTopDown(pixels, width, height, projection);
        }
        overlayRenderer.renderRaceTrackLayerTopDown(document, viewport, palette, pixels, width, height, projection);
        overlayRenderer.renderCoursesTopDown(document, viewport, pixels, width, height, projection);
        if (viewport.showObjects()) {
            overlayRenderer.drawBoxesTopDown(
                    document, viewport, document.getBoxes(), pixels, width, height, projection, viewport.selectedBoxIndex());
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
        mapFrameSetup.fillPerspectiveBackground(pixels, width, height);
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
            modelRenderer.drawBoxesPerspective(document, viewport, pixels, depthBuffer, width, height, camera);
            overlayRenderer.drawTrucksPerspective(document.getTrucks(), pixels, width, height, camera);
        }
        if (viewport.showGroundBoxes()) {
            groundBoxRenderer.drawPerspective(document.getGroundBoxes(), viewport, pixels, depthBuffer, width, height, camera);
        }
    }

}

