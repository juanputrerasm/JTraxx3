package com.mtm2.jtraxx.render.software;

import static com.mtm2.jtraxx.render.software.SoftwareColorMath.blend;
import static com.mtm2.jtraxx.render.software.SoftwareColorMath.modulateColor;

import com.mtm2.jtraxx.domain.track.TrackDocument;
import com.mtm2.jtraxx.domain.track.TrackDocument.TrackOrigin;
import com.mtm2.jtraxx.domain.track.TrackTexture;
import com.mtm2.jtraxx.render.api.ViewportDefinition;

final class SoftwareTerrainSampler {
    private static final int LTE_STRIDE = 7;
    private static final float ALTITUDE_SCALE = 3.0f;
    private static final int WATER_TINT = 0xFF2C6DFF;
    private static final int FLAT_WATER_GRID_LINE = 0xFF4A8FD0;
    private static final int TERRAIN_FILL_FALLBACK = 0xFF555555;

    private final SoftwareTextureSampler textureSampler;

    SoftwareTerrainSampler(SoftwareTextureSampler textureSampler) {
        this.textureSampler = textureSampler;
    }

    int terrainFillColor(
            TrackDocument document,
            ViewportDefinition viewport,
            int[] palette,
            byte[] raw,
            byte[] clr,
            byte[] lte,
            int terrainIndex) {
        int color = sampleTerrainColor(document, viewport, palette, raw, clr, lte, terrainIndex, 32, 32);
        if (color == 0) {
            color = TERRAIN_FILL_FALLBACK;
        }
        return modulateColor(color, 0.92f);
    }

    int sampleTerrainColor(
            TrackDocument document,
            ViewportDefinition viewport,
            int[] palette,
            byte[] raw,
            byte[] clr,
            byte[] lte,
            int terrainIndex,
            int localX,
            int localY) {
        int textureIndex = readTextureIndex(document, clr, terrainIndex);
        int textureAlignment =
                applyFlightTerrainTextureRotationFudge(document, viewport, readTextureAlignment(document, clr, terrainIndex));
        int argb = textureSampler.sampleTerrainTextureColor(
                document.getTextures(), textureIndex, localX, localY, textureAlignment, palette);
        if (argb == 0) {
            int heightSample = raw != null && document.getTerrain().isRawCellSampleable(terrainIndex)
                    ? document.getTerrain().sampleHeightByte(terrainIndex)
                    : 0;
            int fallbackIndex = (textureIndex >= 0 && textureIndex < palette.length) ? textureIndex : heightSample;
            argb = palette[clamp(fallbackIndex, 0, palette.length - 1)];
        }

        boolean useLegacyLteLighting = document.getTerrain().getRawBytesPerCell() != 2;
        int gridCells = document.getTerrain().getGridSize() * document.getTerrain().getGridSize();
        boolean mtmDenseLte = lte != null && lte.length >= gridCells * LTE_STRIDE;
        if (useLegacyLteLighting
                && mtmDenseLte
                && terrainIndex >= 0
                && (terrainIndex + 1) * LTE_STRIDE <= lte.length) {
            int light = Byte.toUnsignedInt(lte[terrainIndex * LTE_STRIDE]);
            argb = modulateColor(argb, 0.35f + (light / 255.0f) * 0.65f);
        }

        return applyWaterColor(document, viewport, raw, terrainIndex, localX, localY, argb);
    }

    TrackTexture lookupTerrainTexture(TrackDocument document, int encodedTexture) {
        int textureIndex = encodedTexture & 0x0FFF;
        if (textureIndex < 0 || textureIndex >= document.getTextures().size()) {
            return null;
        }
        TrackTexture texture = document.getTextures().get(textureIndex);
        return texture.getData() != null ? texture : null;
    }

    TextureCoordinate[] alignedTriangleTextureCoordinates(int[] baseIndices, int encodedTexture, TrackTexture texture) {
        TextureCoordinate[] baseCorners = baseTextureCornerSequence(texture.getWidth(), texture.getHeight());
        TextureCoordinate[] result = new TextureCoordinate[baseIndices.length];
        for (int i = 0; i < baseIndices.length; i++) {
            result[i] = baseCorners[transformTextureCornerIndex(baseIndices[i], encodedTexture)];
        }
        return result;
    }

    boolean usesTerrainTextures(ViewportDefinition viewport) {
        return viewport.terrainDisplayMode() != ViewportDefinition.TerrainDisplayMode.GRID_ONLY;
    }

    boolean showTerrainGrid(ViewportDefinition viewport) {
        return viewport.terrainDisplayMode() != ViewportDefinition.TerrainDisplayMode.TEXTURED;
    }

    /** Adds interactive 90-degree steps for flight-map CLR alignment. */
    private static int applyFlightTerrainTextureRotationFudge(
            TrackDocument document, ViewportDefinition viewport, int alignment) {
        int fudge = viewport.flightTerrainTextureRotationQuarterTurns() & 3;
        if (fudge == 0) {
            return alignment;
        }
        TrackOrigin origin = document.getTrackOrigin();
        if (origin != TrackOrigin.TERMINAL_VELOCITY && origin != TrackOrigin.HELLBENDER) {
            return alignment;
        }
        int mirror = alignment & 0x3000;
        int rot = ((alignment >>> 14) + fudge) & 3;
        return mirror | (rot << 14);
    }

    private int applyWaterColor(
            TrackDocument document,
            ViewportDefinition viewport,
            byte[] raw,
            int terrainIndex,
            int localX,
            int localY,
            int argb) {
        if (!viewport.showWater()
                || document.getWaterLevel() <= 0
                || raw == null
                || !document.getTerrain().isRawCellSampleable(terrainIndex)) {
            return argb;
        }
        float terrainZ = ALTITUDE_SCALE * document.getTerrain().sampleLegacyHeightWhole(terrainIndex);
        float waterZ = ALTITUDE_SCALE * document.getWaterLevel();
        if (terrainZ > waterZ) {
            return argb;
        }
        if (viewport.waterRenderStyle() == ViewportDefinition.WaterRenderStyle.FLAT_BLUE_GRID) {
            if (viewport.projectionMode() == ViewportDefinition.ProjectionMode.PERSPECTIVE) {
                return argb;
            }
            boolean nearCellEdge = localX <= 1 || localY <= 1 || localX >= ViewportDefinition.GRID_CELL_SIZE - 2
                    || localY >= ViewportDefinition.GRID_CELL_SIZE - 2;
            if (!nearCellEdge) {
                return argb;
            }
            return blend(argb, FLAT_WATER_GRID_LINE, 0.55f);
        }
        return blend(argb, WATER_TINT, 0.35f);
    }

    private int readTextureIndex(byte[] clr, int terrainIndex, int clrBytesPerCell) {
        if (clr == null || terrainIndex < 0) {
            return -1;
        }
        if (clrBytesPerCell == 1) {
            if (terrainIndex >= clr.length) {
                return -1;
            }
            return Byte.toUnsignedInt(clr[terrainIndex]);
        }
        int offset = terrainIndex * 2;
        if (offset + 1 >= clr.length) {
            return -1;
        }
        int value = Byte.toUnsignedInt(clr[offset]) | (Byte.toUnsignedInt(clr[offset + 1]) << 8);
        return value & 0x0FFF;
    }

    private int readTextureIndex(TrackDocument document, byte[] clr, int terrainIndex) {
        int stride = document.getTerrain().getClrBytesPerCell();
        if (stride == 1 && clr != null && terrainIndex >= 0 && terrainIndex < clr.length) {
            TrackOrigin o = document.getTrackOrigin();
            if (o == TrackOrigin.TERMINAL_VELOCITY) {
                int gridSize = document.getTerrain().getGridSize();
                int gx = terrainIndex % gridSize;
                int gy = terrainIndex / gridSize;
                int clrIndex = gy + gx * gridSize;
                if (clrIndex < 0 || clrIndex >= clr.length) {
                    return -1;
                }
                int b = Byte.toUnsignedInt(clr[clrIndex]);
                int idx6 = b & 0x3F;
                int textureCount = document.getTextures().size();
                if (textureCount > 0 && idx6 < textureCount) {
                    return idx6;
                }
                if (textureCount > 0) {
                    return Math.min(Math.max(b, 0), textureCount - 1);
                }
                return idx6;
            }
            int b = Byte.toUnsignedInt(clr[terrainIndex]);
            if (clrPacked6Texture2Rotation(document, b)) {
                return b & 0x3F;
            }
            int textureCount = document.getTextures().size();
            if (textureCount > 0) {
                return Math.min(Math.max(b, 0), textureCount - 1);
            }
            return b;
        }
        int normal = readTextureIndex(clr, terrainIndex, stride);
        if (stride != 2 || document.getTerrain().getRawBytesPerCell() != 2 || clr == null) {
            return normal;
        }
        int offset = terrainIndex * 2;
        if (offset + 1 >= clr.length) {
            return normal;
        }
        int lo = Byte.toUnsignedInt(clr[offset]);
        int hi = Byte.toUnsignedInt(clr[offset + 1]);
        int swapped = (hi | (lo << 8)) & 0x0FFF;
        int textureCount = document.getTextures().size();
        if (textureCount < 1) {
            return normal;
        }
        boolean normalValid = normal >= 0 && normal < textureCount;
        boolean swappedValid = swapped >= 0 && swapped < textureCount;
        if (!normalValid && swappedValid) {
            return swapped;
        }
        return normal;
    }

    private int readTextureAlignment(TrackDocument document, byte[] clr, int terrainIndex) {
        int stride = document.getTerrain().getClrBytesPerCell();
        if (stride == 1 && clr != null && terrainIndex >= 0 && terrainIndex < clr.length) {
            TrackOrigin o = document.getTrackOrigin();
            if (o == TrackOrigin.TERMINAL_VELOCITY) {
                int gridSize = document.getTerrain().getGridSize();
                int gx = terrainIndex % gridSize;
                int gy = terrainIndex / gridSize;
                int clrIndex = gy + gx * gridSize;
                if (clrIndex < 0 || clrIndex >= clr.length) {
                    return 0;
                }
                int b = Byte.toUnsignedInt(clr[clrIndex]);
                int idx6 = b & 0x3F;
                int textureCount = document.getTextures().size();
                if (textureCount <= 0 || idx6 < textureCount) {
                    return ((b >>> 6) & 3) << 14;
                }
                return 0;
            }
            int b = Byte.toUnsignedInt(clr[terrainIndex]);
            if (clrPacked6Texture2Rotation(document, b)) {
                int rot = (b >>> 6) & 3;
                return rot << 14;
            }
            return 0;
        }
        if (clr == null || stride != 2) {
            return 0;
        }
        int offset = terrainIndex * 2;
        if (offset + 1 >= clr.length) {
            return 0;
        }
        int value = Byte.toUnsignedInt(clr[offset]) | (Byte.toUnsignedInt(clr[offset + 1]) << 8);
        return value & 0xF000;
    }

    /**
     * TV/F3 1-byte CLR: low 6 bits texture index, high 2 bits 90-degree rotation, when texture count <= 64.
     * Hellbender and other packs with >64 textures use the full byte as index.
     */
    private static boolean clrPacked6Texture2Rotation(TrackDocument document, int clrByte) {
        int textureCount = document.getTextures().size();
        return textureCount > 0 && textureCount <= 64 && (clrByte & 0x3F) < textureCount;
    }

    private TextureCoordinate[] baseTextureCornerSequence(int textureWidth, int textureHeight) {
        if (textureWidth >= 256 || textureHeight >= 256) {
            return new TextureCoordinate[] {
                new TextureCoordinate(2.0f, 253.0f),
                new TextureCoordinate(253.0f, 253.0f),
                new TextureCoordinate(253.0f, 2.0f),
                new TextureCoordinate(2.0f, 2.0f)
            };
        }
        return new TextureCoordinate[] {
            new TextureCoordinate(2.0f, 62.0f),
            new TextureCoordinate(62.0f, 62.0f),
            new TextureCoordinate(62.0f, 2.0f),
            new TextureCoordinate(2.0f, 2.0f)
        };
    }

    private int transformTextureCornerIndex(int cornerIndex, int alignment) {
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

    private int clamp(int value, int min, int max) {
        if (value < min) {
            return min;
        }
        if (value > max) {
            return max;
        }
        return value;
    }
}
