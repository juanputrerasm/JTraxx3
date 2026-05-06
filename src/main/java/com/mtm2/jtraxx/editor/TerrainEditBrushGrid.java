package com.mtm2.jtraxx.editor;

/**
 * Rectangular height delta template for one terrain brush application.
 */
public record TerrainEditBrushGrid(int width, int height, int[] values) {
    public int valueAt(int x, int y) {
        if (x < 0 || x >= width || y < 0 || y >= height) {
            return 0;
        }
        return values[x + y * width];
    }
}
