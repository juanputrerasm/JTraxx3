package com.mtm2.jtraxx.domain.track;

import com.mtm2.jtraxx.domain.track.TrackDocument.TrackOrigin;

/**
 * Decodes terrain CLR texture references without changing the stored data layout.
 */
public final class TerrainTextureIndexCodec {

    private TerrainTextureIndexCodec() {
    }

    public static int readTextureIndex(TrackDocument document, int terrainIndex) {
        byte[] clr = document.getTerrain().getClrData();
        int stride = document.getTerrain().getClrBytesPerCell();
        if (stride == 1) {
            int b = readOneByteClr(document, clr, terrainIndex);
            if (b < 0) {
                return -1;
            }
            if (document.getTrackOrigin() == TrackOrigin.TERMINAL_VELOCITY) {
                return readTvFamilyTextureIndex(document, b);
            }
            if (clrPacked6Texture2Rotation(document, b)) {
                return b & 0x3F;
            }
            return clampToTextureList(document, b);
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

    public static int readTextureAlignment(TrackDocument document, int terrainIndex) {
        byte[] clr = document.getTerrain().getClrData();
        int stride = document.getTerrain().getClrBytesPerCell();
        if (stride == 1) {
            int b = readOneByteClr(document, clr, terrainIndex);
            if (b < 0) {
                return 0;
            }
            if (document.getTrackOrigin() == TrackOrigin.TERMINAL_VELOCITY) {
                return usesExpandedTvFamilyTextureIndexes(document) ? 0 : ((b >>> 6) & 3) << 14;
            }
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

    private static int readTextureIndex(byte[] clr, int terrainIndex, int clrBytesPerCell) {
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

    private static int readOneByteClr(TrackDocument document, byte[] clr, int terrainIndex) {
        if (clr == null || terrainIndex < 0 || terrainIndex >= clr.length) {
            return -1;
        }
        int clrIndex = terrainIndex;
        if (usesTransposedTvFamilyClr(document)) {
            int gridSize = document.getTerrain().getGridSize();
            int gx = terrainIndex % gridSize;
            int gy = terrainIndex / gridSize;
            clrIndex = gx + gy * gridSize;
        }
        if (clrIndex < 0 || clrIndex >= clr.length) {
            return -1;
        }
        return Byte.toUnsignedInt(clr[clrIndex]);
    }

    private static int readTvFamilyTextureIndex(TrackDocument document, int clrByte) {
        if (usesExpandedTvFamilyTextureIndexes(document)) {
            return clampToTextureList(document, clrByte);
        }
        int idx6 = clrByte & 0x3F;
        int textureCount = document.getTextures().size();
        if (textureCount > 0 && idx6 < textureCount) {
            return idx6;
        }
        if (textureCount > 0) {
            return Math.min(Math.max(clrByte, 0), textureCount - 1);
        }
        return idx6;
    }

    public static boolean usesTransposedTvFamilyClr(TrackDocument document) {
        return document.getTrackOrigin() == TrackOrigin.TERMINAL_VELOCITY && usesExpandedTvFamilyTextureIndexes(document);
    }

    /**
     * BUGHUNT-style TV/F3 maps have more than 64 terrain textures, so the CLR byte is a full texture index and the
     * map is stored in row-major order with full-byte texture slots. Smaller TV/F3 texture sets keep the
     * 0.6.5 behavior: row-major cells with high two bits used as rotation.
     */
    private static boolean usesExpandedTvFamilyTextureIndexes(TrackDocument document) {
        return document.getTextures().size() > 64;
    }

    private static boolean clrPacked6Texture2Rotation(TrackDocument document, int clrByte) {
        int textureCount = document.getTextures().size();
        return textureCount > 0 && textureCount <= 64 && (clrByte & 0x3F) < textureCount;
    }

    private static int clampToTextureList(TrackDocument document, int textureIndex) {
        int textureCount = document.getTextures().size();
        if (textureCount > 0) {
            return Math.min(Math.max(textureIndex, 0), textureCount - 1);
        }
        return textureIndex;
    }
}
