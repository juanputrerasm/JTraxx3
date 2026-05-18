package com.mtm2.jtraxx.render.software;

import static com.mtm2.jtraxx.render.software.SoftwareColorMath.blend;
import static com.mtm2.jtraxx.render.software.SoftwareColorMath.modulateColor;

import com.mtm2.jtraxx.domain.track.TrackDocument;
import com.mtm2.jtraxx.domain.track.TrackDocument.TrackOrigin;
import com.mtm2.jtraxx.domain.track.TrackTexture;
import com.mtm2.jtraxx.domain.track.TerrainTextureIndexCodec;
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
        int textureIndex = TerrainTextureIndexCodec.readTextureIndex(document, terrainIndex);
        int textureAlignment =
                applyFlightTerrainTextureRotationFudge(
                        document, viewport, TerrainTextureIndexCodec.readTextureAlignment(document, terrainIndex));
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
