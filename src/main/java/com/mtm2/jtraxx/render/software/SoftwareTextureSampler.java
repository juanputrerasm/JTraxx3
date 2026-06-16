package com.mtm2.jtraxx.render.software;

import com.mtm2.jtraxx.domain.track.TrackDocument;
import com.mtm2.jtraxx.domain.track.TrackTexture;
import com.mtm2.jtraxx.render.api.ViewportDefinition;
import java.util.Arrays;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

final class SoftwareTextureSampler {
    private static final int[] LEGACY_SYSTEM_COLORS = {
        0xFFE0E0E0, 0xFFA0A0A4, 0xFF808080, 0xFFFF0000, 0xFF00FF00,
        0xFFFFFF00, 0xFF0000FF, 0xFFFF00FF, 0xFF00FFFF, 0xFFFFFFFF
    };
    private static final int[] TEXTURE_ARGB_MISS = new int[0];

    private final int fallbackColor;
    private TrackDocument textureArgbDocument;
    private int textureArgbPaletteFingerprint;
    private final IdentityHashMap<TrackTexture, int[]> textureArgbByTexture = new IdentityHashMap<>();
    private final IdentityHashMap<TrackTexture, int[][]> terrainTexturePixelTablesByTexture = new IdentityHashMap<>();

    SoftwareTextureSampler(int fallbackColor) {
        this.fallbackColor = fallbackColor;
    }

    int[] buildPalette(TrackDocument document) {
        int[] palette = new int[256];
        byte[] actData = document.getPalette().getActData();
        if (actData != null && actData.length >= 256 * 3) {
            for (int i = 0; i < 256; i++) {
                int r = Byte.toUnsignedInt(actData[i * 3]);
                int g = Byte.toUnsignedInt(actData[i * 3 + 1]);
                int b = Byte.toUnsignedInt(actData[i * 3 + 2]);
                palette[i] = 0xFF000000 | (r << 16) | (g << 8) | b;
            }
            for (int i = 0; i < LEGACY_SYSTEM_COLORS.length; i++) {
                palette[246 + i] = LEGACY_SYSTEM_COLORS[i];
            }
            return palette;
        }

        for (int i = 0; i < palette.length; i++) {
            palette[i] = 0xFF000000 | (i << 16) | (i << 8) | i;
        }
        return palette;
    }

    void ensureCaches(TrackDocument document, int[] palette) {
        int fingerprint = texturePaletteFingerprint(document.getPalette().getActData(), palette);
        if (document != textureArgbDocument || fingerprint != textureArgbPaletteFingerprint) {
            textureArgbByTexture.clear();
            terrainTexturePixelTablesByTexture.clear();
            textureArgbDocument = document;
            textureArgbPaletteFingerprint = fingerprint;
        }
        for (TrackTexture texture : document.getTextures()) {
            cacheTextureArgb(texture, palette);
        }
        for (TrackTexture texture : document.getModelTextures()) {
            cacheTextureArgb(texture, palette);
        }
    }

    void invalidate() {
        textureArgbByTexture.clear();
        terrainTexturePixelTablesByTexture.clear();
        textureArgbDocument = null;
        textureArgbPaletteFingerprint = 0;
    }

    Map<String, Integer> buildRepresentativeTextureColors(List<TrackTexture> textures, int[] palette) {
        Map<String, Integer> colors = new HashMap<>();
        for (TrackTexture texture : textures) {
            if (texture.getName() == null || texture.getName().isBlank()) {
                continue;
            }
            colors.put(normalizeName(texture.getName()), representativeTextureColor(texture, palette));
        }
        return colors;
    }

    Map<String, TrackTexture> indexTextures(List<TrackTexture> textures) {
        Map<String, TrackTexture> result = new HashMap<>();
        for (TrackTexture texture : textures) {
            if (texture.getName() != null && !texture.getName().isBlank()) {
                result.put(normalizeName(texture.getName()), texture);
            }
        }
        return result;
    }

    int sampleTerrainTextureColor(
            List<TrackTexture> textures,
            int textureIndex,
            int localX,
            int localY,
            int textureAlignment,
            int[] palette) {
        if (textureIndex < 0 || textureIndex >= textures.size()) {
            return 0;
        }
        TrackTexture texture = textures.get(textureIndex);
        byte[] data = texture.getData();
        int width = texture.getWidth();
        int height = texture.getHeight();
        if (data == null || width < 1 || height < 1 || data.length < width * height) {
            return 0;
        }

        int[] terrainTexturePixels = terrainTexturePixelTable(texture, textureAlignment);
        int uv = terrainTexturePixels[
                clamp(localX, 0, ViewportDefinition.GRID_CELL_SIZE - 1)
                        + clamp(localY, 0, ViewportDefinition.GRID_CELL_SIZE - 1) * ViewportDefinition.GRID_CELL_SIZE];
        int u = clamp(uv & 0xFFFF, 0, width - 1);
        int v = clamp((uv >>> 16) & 0xFFFF, 0, height - 1);
        int[] argbTex = getCachedTextureArgb(texture);
        if (argbTex != null) {
            return argbTex[u + v * width];
        }
        int paletteIndex = Byte.toUnsignedInt(data[u + v * width]);
        return palette[clamp(paletteIndex, 0, palette.length - 1)];
    }

    int sampleTexture(TrackTexture texture, float u, float v, boolean repeating, int[] palette, boolean transparentPaletteIndexZero) {
        byte[] data = texture.getData();
        int width = texture.getWidth();
        int height = texture.getHeight();
        if (data == null || width < 1 || height < 1 || data.length < width * height) {
            return fallbackColor;
        }

        float sampleU = repeating ? fract(u) : clamp01(u / Math.max(1.0f, width - 1.0f));
        float sampleV = repeating ? fract(v) : clamp01(v / Math.max(1.0f, height - 1.0f));
        int x = clamp((int) (sampleU * (width - 1)), 0, width - 1);
        int y = clamp((int) (sampleV * (height - 1)), 0, height - 1);
        int paletteIndex = Byte.toUnsignedInt(data[x + y * width]);
        if (transparentPaletteIndexZero && (paletteIndex == 0 || paletteIndex == Byte.toUnsignedInt(data[0]))) {
            return 0x00000000;
        }
        int[] argbTex = getCachedTextureArgb(texture);
        if (argbTex != null) {
            return argbTex[x + y * width];
        }
        return palette[clamp(paletteIndex, 0, palette.length - 1)];
    }

    private int representativeTextureColor(TrackTexture texture, int[] palette) {
        byte[] data = texture.getData();
        int width = texture.getWidth();
        int height = texture.getHeight();
        if (data == null || width < 1 || height < 1 || data.length < width * height) {
            return fallbackColor;
        }

        long totalR = 0;
        long totalG = 0;
        long totalB = 0;
        int samples = 0;
        int stepX = Math.max(1, width / 8);
        int stepY = Math.max(1, height / 8);
        int[] argbTex = getCachedTextureArgb(texture);
        for (int y = 0; y < height; y += stepY) {
            for (int x = 0; x < width; x += stepX) {
                int color = argbTex != null
                        ? argbTex[x + y * width]
                        : palette[clamp(Byte.toUnsignedInt(data[x + y * width]), 0, palette.length - 1)];
                totalR += (color >>> 16) & 0xFF;
                totalG += (color >>> 8) & 0xFF;
                totalB += color & 0xFF;
                samples++;
            }
        }
        if (samples < 1) {
            return fallbackColor;
        }
        return 0xFF000000
                | ((int) (totalR / samples) << 16)
                | ((int) (totalG / samples) << 8)
                | (int) (totalB / samples);
    }

    private int[] terrainTexturePixelTable(TrackTexture texture, int alignment) {
        int slot = (alignment >>> 12) & 0x0F;
        int[][] tables = terrainTexturePixelTablesByTexture.get(texture);
        if (tables == null) {
            tables = new int[16][];
            terrainTexturePixelTablesByTexture.put(texture, tables);
        }
        int[] table = tables[slot];
        if (table == null) {
            table = new int[ViewportDefinition.GRID_CELL_SIZE * ViewportDefinition.GRID_CELL_SIZE];
            for (int y = 0; y < ViewportDefinition.GRID_CELL_SIZE; y++) {
                for (int x = 0; x < ViewportDefinition.GRID_CELL_SIZE; x++) {
                    table[x + y * ViewportDefinition.GRID_CELL_SIZE] =
                            alignedTerrainTexturePixel(x, y, texture.getWidth(), texture.getHeight(), alignment);
                }
            }
            tables[slot] = table;
        }
        return table;
    }

    private void cacheTextureArgb(TrackTexture texture, int[] palette) {
        if (texture == null || textureArgbByTexture.containsKey(texture)) {
            return;
        }
        byte[] data = texture.getData();
        int width = texture.getWidth();
        int height = texture.getHeight();
        if (data == null || width < 1 || height < 1 || data.length < width * height) {
            textureArgbByTexture.put(texture, TEXTURE_ARGB_MISS);
            return;
        }
        int[] argb = new int[width * height];
        for (int i = 0; i < width * height; i++) {
            int paletteIndex = Byte.toUnsignedInt(data[i]);
            argb[i] = palette[clamp(paletteIndex, 0, palette.length - 1)];
        }
        textureArgbByTexture.put(texture, argb);
    }

    private int[] getCachedTextureArgb(TrackTexture texture) {
        int[] argb = textureArgbByTexture.get(texture);
        if (argb == null || argb == TEXTURE_ARGB_MISS) {
            return null;
        }
        return argb;
    }

    private static int texturePaletteFingerprint(byte[] actData, int[] palette) {
        if (actData != null) {
            return Arrays.hashCode(actData);
        }
        return Arrays.hashCode(palette);
    }

    private static int alignedTerrainTexturePixel(
            int localX,
            int localY,
            int textureWidth,
            int textureHeight,
            int alignment) {
        int maxU = textureWidth >= 256 ? Math.min(253, textureWidth - 1) : Math.min(62, textureWidth - 1);
        int maxV = textureHeight >= 256 ? Math.min(253, textureHeight - 1) : Math.min(62, textureHeight - 1);
        int minU = Math.min(2, maxU);
        int minV = Math.min(2, maxV);

        int c0 = transformTextureCornerIndex(0, alignment);
        int c1 = transformTextureCornerIndex(1, alignment);
        int c2 = transformTextureCornerIndex(2, alignment);
        int c3 = transformTextureCornerIndex(3, alignment);
        int u0 = terrainCornerU(c0, minU, maxU);
        int v0 = terrainCornerV(c0, minV, maxV);
        int u1 = terrainCornerU(c1, minU, maxU);
        int v1 = terrainCornerV(c1, minV, maxV);
        int u2 = terrainCornerU(c2, minU, maxU);
        int v2 = terrainCornerV(c2, minV, maxV);
        int u3 = terrainCornerU(c3, minU, maxU);
        int v3 = terrainCornerV(c3, minV, maxV);

        int sx = clamp(localX, 0, ViewportDefinition.GRID_CELL_SIZE - 1);
        int sy = clamp(localY, 0, ViewportDefinition.GRID_CELL_SIZE - 1);
        int topU = lerpTextureCoordinate(u0, u1, sx);
        int topV = lerpTextureCoordinate(v0, v1, sx);
        int bottomU = lerpTextureCoordinate(u3, u2, sx);
        int bottomV = lerpTextureCoordinate(v3, v2, sx);
        int u = clamp(lerpTextureCoordinate(topU, bottomU, sy), 0, textureWidth - 1);
        int v = clamp(lerpTextureCoordinate(topV, bottomV, sy), 0, textureHeight - 1);
        return (v << 16) | u;
    }

    private static int transformTextureCornerIndex(int cornerIndex, int alignment) {
        int result = cornerIndex;
        int mirror = (alignment & 0x3000) >> 12;
        if ((mirror & 1) != 0) {
            result = (3 - result) & 3;
        }
        if ((mirror & 2) != 0) {
            result = (1 - result) & 3;
        }
        return (((alignment & 0xC000) >> 14) + result) & 3;
    }

    private static int terrainCornerU(int corner, int minU, int maxU) {
        return corner == 1 || corner == 2 ? maxU : minU;
    }

    private static int terrainCornerV(int corner, int minV, int maxV) {
        return corner == 0 || corner == 1 ? maxV : minV;
    }

    private static int lerpTextureCoordinate(int start, int end, int amount64) {
        return Math.round(start + (end - start) * (amount64 / (float) (ViewportDefinition.GRID_CELL_SIZE - 1)));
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

    private static float clamp01(float value) {
        if (value < 0.0f) {
            return 0.0f;
        }
        if (value > 1.0f) {
            return 1.0f;
        }
        return value;
    }

    private static float fract(float value) {
        return value - (float) Math.floor(value);
    }

    private static String normalizeName(String value) {
        String upper = value == null ? "" : value.trim().toUpperCase(Locale.ROOT);
        int slash = Math.max(upper.lastIndexOf('/'), upper.lastIndexOf('\\'));
        return slash >= 0 ? upper.substring(slash + 1) : upper;
    }
}
