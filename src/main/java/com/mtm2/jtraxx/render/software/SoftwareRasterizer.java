package com.mtm2.jtraxx.render.software;

import static com.mtm2.jtraxx.render.software.SoftwareColorMath.alphaBlend;
import static com.mtm2.jtraxx.render.software.SoftwareColorMath.modulateColor;

import com.mtm2.jtraxx.domain.track.TrackTexture;

final class SoftwareRasterizer {
    private final SoftwareTextureSampler textureSampler;

    SoftwareRasterizer(SoftwareTextureSampler textureSampler) {
        this.textureSampler = textureSampler;
    }

    void drawLine(int[] pixels, int width, int height, int x0, int y0, int x1, int y1, int color) {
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

    void drawRect(int[] pixels, int width, int height, int x, int y, int rectWidth, int rectHeight, int color) {
        drawLine(pixels, width, height, x, y, x + rectWidth, y, color);
        drawLine(pixels, width, height, x + rectWidth, y, x + rectWidth, y + rectHeight, color);
        drawLine(pixels, width, height, x + rectWidth, y + rectHeight, x, y + rectHeight, color);
        drawLine(pixels, width, height, x, y + rectHeight, x, y, color);
    }

    void fillTriangle2D(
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

    void setPixel(int[] pixels, int width, int height, int x, int y, int color) {
        if (x >= 0 && x < width && y >= 0 && y < height) {
            pixels[y * width + x] = alphaBlend(pixels[y * width + x], color);
        }
    }

    void rasterizeTriangle(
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

    void rasterizeTexturedTriangle(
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
            boolean repeating,
            boolean transparentPaletteIndexZero) {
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
                int color = textureSampler.sampleTexture(texture, u, v, repeating, palette, transparentPaletteIndexZero);
                if ((color >>> 24) == 0) {
                    continue;
                }
                pixels[index] = modulateColor(color, brightness);
                depthBuffer[index] = depth;
            }
        }
    }

    static float edgeFunction(float ax, float ay, float bx, float by, float px, float py) {
        return (px - ax) * (by - ay) - (py - ay) * (bx - ax);
    }

    private static int clamp(int value, int min, int max) {
        if (value < min) {
            return min;
        }
        if (value > max) {
            return max;
        }
        return value;
    }
}
