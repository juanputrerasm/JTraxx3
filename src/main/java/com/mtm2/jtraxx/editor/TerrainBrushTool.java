package com.mtm2.jtraxx.editor;

/**
 * Terrain height brush modes used by the desktop terrain editor.
 */
public enum TerrainBrushTool {
    RAISE("Raise"),
    HILL("Hill"),
    SLOPE("Slope"),
    MOUND("Mound"),
    BUMPS("Bumps"),
    SMOOTH("Smooth"),
    PLANE("Plane"),
    SINGLE("Single-point direct edit");

    private final String label;

    TerrainBrushTool(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}
