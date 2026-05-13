package com.mtm2.jtraxx.render.software;

import static com.mtm2.jtraxx.render.software.SoftwareColorMath.blend;

import com.mtm2.jtraxx.domain.track.TrackDocument;
import com.mtm2.jtraxx.domain.track.TrackTexture;
import com.mtm2.jtraxx.render.api.ViewportColors;
import com.mtm2.jtraxx.render.api.ViewportDefinition;
import java.util.Arrays;

/**
 * Shared top-down cache stamp, perspective backdrop fill, and world grid line drawing for
 * {@link SoftwareMapRenderer}.
 */
final class SoftwareMapFrameSetup {
    private final SoftwareRasterizer rasterizer;
    private ViewportColors colors = ViewportColors.defaults();

    SoftwareMapFrameSetup(SoftwareRasterizer rasterizer) {
        this.rasterizer = rasterizer;
    }

    void setColors(ViewportColors c) {
        this.colors = c;
    }

    long trackVisualStamp(TrackDocument document) {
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

    void fillPerspectiveBackground(int[] pixels, int width, int height) {
        for (int y = 0; y < height; y++) {
            float t = y / (float) Math.max(1, height - 1);
            int color = blend(colors.skyTop(), colors.skyBottom(), t);
            for (int x = 0; x < width; x++) {
                pixels[y * width + x] = color;
            }
        }
    }

    void drawGridTopDown(int[] pixels, int width, int height, Projection projection) {
        int gridColor = colors.topDownGrid();
        int firstGridX = Math.floorDiv(projection.minWorldX(), ViewportDefinition.GRID_CELL_SIZE)
                * ViewportDefinition.GRID_CELL_SIZE;
        int lastGridX = ceilToMultiple(projection.maxWorldX(), ViewportDefinition.GRID_CELL_SIZE);
        for (int worldX = firstGridX; worldX <= lastGridX; worldX += ViewportDefinition.GRID_CELL_SIZE) {
            int pixelX = projection.worldToPixelX(worldX);
            rasterizer.drawLine(pixels, width, height, pixelX, 0, pixelX, height - 1, gridColor);
        }

        int firstGridY = Math.floorDiv(projection.minWorldY(), ViewportDefinition.GRID_CELL_SIZE)
                * ViewportDefinition.GRID_CELL_SIZE;
        int lastGridY = ceilToMultiple(projection.maxWorldY(), ViewportDefinition.GRID_CELL_SIZE);
        for (int worldY = firstGridY; worldY <= lastGridY; worldY += ViewportDefinition.GRID_CELL_SIZE) {
            int pixelY = projection.worldToPixelY(worldY);
            rasterizer.drawLine(pixels, width, height, 0, pixelY, width - 1, pixelY, gridColor);
        }
    }

    private static int ceilToMultiple(int value, int step) {
        return Math.floorDiv(value + step - 1, step) * step;
    }
}
