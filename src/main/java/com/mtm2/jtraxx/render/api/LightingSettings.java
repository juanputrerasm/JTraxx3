package com.mtm2.jtraxx.render.api;

public record LightingSettings(int sunGridIndex, float darkBrightness, float brightBrightness) {
    public static LightingSettings defaults() {
        return new LightingSettings(5, 1.00f, 1.00f);
    }
}
