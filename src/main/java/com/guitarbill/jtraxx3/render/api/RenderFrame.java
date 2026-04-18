package com.guitarbill.jtraxx3.render.api;

/**
 * Immutable frame metadata for a rendered viewport.
 */
public record RenderFrame(int width, int height, int[] argbPixels) {
}
