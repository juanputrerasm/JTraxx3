package com.mtm2.jtraxx.render.software;

import com.mtm2.jtraxx.render.api.ViewportDefinition;

final class TopDownTerrainCache {
    private int[] pixels;
    private long contentStamp;
    private int centerX;
    private int centerY;
    private int visibleW;
    private int visibleH;
    private int width = -1;
    private int height = -1;
    private ViewportDefinition.TerrainDisplayMode mode;
    private boolean showWater;
    private ViewportDefinition.WaterRenderStyle waterStyle;
    private float gamma = 1.0f;

    void invalidate() {
        pixels = null;
        contentStamp = 0L;
    }

    boolean copyIfMatches(int[] target, int width, int height, ViewportDefinition viewport, long contentStamp) {
        if (!matches(width, height, viewport, contentStamp)) {
            return false;
        }
        System.arraycopy(pixels, 0, target, 0, target.length);
        return true;
    }

    void store(int[] source, int width, int height, ViewportDefinition viewport, long contentStamp) {
        if (pixels == null || pixels.length != source.length) {
            pixels = new int[source.length];
        }
        System.arraycopy(source, 0, pixels, 0, source.length);
        this.contentStamp = contentStamp;
        centerX = viewport.centerWorldX();
        centerY = viewport.centerWorldY();
        visibleW = viewport.visibleWorldWidth();
        visibleH = viewport.visibleWorldHeight();
        this.width = width;
        this.height = height;
        mode = viewport.terrainDisplayMode();
        showWater = viewport.showWater();
        waterStyle = viewport.waterRenderStyle();
        gamma = viewport.displayGamma();
    }

    private boolean matches(int width, int height, ViewportDefinition viewport, long contentStamp) {
        if (pixels == null || pixels.length != width * height) {
            return false;
        }
        if (this.width != width || this.height != height) {
            return false;
        }
        if (centerX != viewport.centerWorldX() || centerY != viewport.centerWorldY()) {
            return false;
        }
        if (visibleW != viewport.visibleWorldWidth() || visibleH != viewport.visibleWorldHeight()) {
            return false;
        }
        if (mode != viewport.terrainDisplayMode()) {
            return false;
        }
        if (showWater != viewport.showWater()) {
            return false;
        }
        if (waterStyle != viewport.waterRenderStyle()) {
            return false;
        }
        if (Float.compare(gamma, viewport.displayGamma()) != 0) {
            return false;
        }
        return this.contentStamp == contentStamp;
    }
}
