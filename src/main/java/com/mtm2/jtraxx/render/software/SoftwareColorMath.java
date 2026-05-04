package com.mtm2.jtraxx.render.software;

final class SoftwareColorMath {
    private SoftwareColorMath() {
    }

    static void applyDisplayGamma(int[] pixels, float gamma) {
        if (gamma <= 0.01f || Math.abs(gamma - 1.0f) < 0.001f) {
            return;
        }
        double invGamma = 1.0 / gamma;
        for (int i = 0; i < pixels.length; i++) {
            int p = pixels[i];
            int a = (p >>> 24) & 0xFF;
            int r = (p >> 16) & 0xFF;
            int g = (p >> 8) & 0xFF;
            int b = p & 0xFF;
            r = clamp255((int) Math.round(255.0 * Math.pow(r / 255.0, invGamma)));
            g = clamp255((int) Math.round(255.0 * Math.pow(g / 255.0, invGamma)));
            b = clamp255((int) Math.round(255.0 * Math.pow(b / 255.0, invGamma)));
            pixels[i] = (a << 24) | (r << 16) | (g << 8) | b;
        }
    }

    static int modulateColor(int argb, float scale) {
        int a = (argb >>> 24) & 0xFF;
        int r = clamp255(Math.round(((argb >>> 16) & 0xFF) * scale));
        int g = clamp255(Math.round(((argb >>> 8) & 0xFF) * scale));
        int b = clamp255(Math.round((argb & 0xFF) * scale));
        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    static int blend(int base, int overlay, float amount) {
        float keep = 1.0f - amount;
        int r = Math.round(((base >>> 16) & 0xFF) * keep + ((overlay >>> 16) & 0xFF) * amount);
        int g = Math.round(((base >>> 8) & 0xFF) * keep + ((overlay >>> 8) & 0xFF) * amount);
        int b = Math.round((base & 0xFF) * keep + (overlay & 0xFF) * amount);
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }

    static int alphaBlend(int base, int overlay) {
        int alpha = (overlay >>> 24) & 0xFF;
        if (alpha == 0xFF) {
            return overlay;
        }
        return blend(base, overlay | 0xFF000000, alpha / 255.0f);
    }

    private static int clamp255(int v) {
        return Math.min(255, Math.max(0, v));
    }
}
