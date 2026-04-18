package com.mtm2.jtraxx.render.api;

/**
 * Immutable frame metadata for a rendered viewport.
 */
public record RenderFrame(int width, int height, int[] argbPixels) {
}
