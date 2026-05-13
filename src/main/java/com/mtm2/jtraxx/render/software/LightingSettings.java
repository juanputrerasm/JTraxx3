package com.mtm2.jtraxx.render.software;

import com.mtm2.jtraxx.render.api.LightingSettings;

final class ResolvedLighting {
    final Vec3 lightDirection;
    final float darkBrightness;
    final float brightBrightness;

    ResolvedLighting(LightingSettings settings) {
        this.lightDirection = sunGridToDirection(settings.sunGridIndex());
        this.darkBrightness = settings.darkBrightness();
        this.brightBrightness = settings.brightBrightness();
    }

    static ResolvedLighting defaults() {
        return new ResolvedLighting(LightingSettings.defaults());
    }

    float computeBrightness(Vec3 surfaceNormal) {
        float diffuse = Math.max(0.0f, surfaceNormal.dot(lightDirection));
        return darkBrightness + (brightBrightness - darkBrightness) * diffuse;
    }

    private static Vec3 sunGridToDirection(int index) {
        int col = index % 3;
        int row = index / 3;
        float dx = col - 1.0f;
        float dy = row - 1.0f;
        float elevation = 0.60f;
        float horiz = (float) Math.sqrt(Math.max(0.0f, 1.0f - elevation * elevation));
        float len = (float) Math.sqrt(dx * dx + dy * dy);
        if (len < 0.001f) {
            return new Vec3(0.0f, 0.0f, 1.0f);
        }
        return new Vec3(dx / len * horiz, -dy / len * horiz, elevation).normalize();
    }
}
