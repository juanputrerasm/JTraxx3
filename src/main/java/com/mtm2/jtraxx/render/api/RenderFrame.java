package com.mtm2.jtraxx.render.api;

/**
 * A drawn viewport. {@code width} and {@code height} are viewport pixels, which picking works in; the picture holds
 * {@code scale} times as many each way.
 */
public record RenderFrame(int width, int height, int[] argbPixels, int scale) {
    public RenderFrame(int width, int height, int[] argbPixels) {
        this(width, height, argbPixels, 1);
    }

    public int pixelWidth() {
        return width * scale;
    }

    public int pixelHeight() {
        return height * scale;
    }
}
