package com.mtm2.jtraxx.render.api;

public record LightingSettings(int sunGridIndex, float darkBrightness, float brightBrightness) {
    public static LightingSettings defaults() {
        return new LightingSettings(5, 0.30f, 1.00f);
    }
}
