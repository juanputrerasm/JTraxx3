package com.mtm2.jtraxx.domain.track;

/**
 * Decoded polygon from a legacy BIN model payload.
 */
public record TrackModelPolygon(
        int type,
        String textureName,
        int[] vertexIndices,
        int[] textureU,
        int[] textureV,
        int solidColorRgb,
        int storedNormalX,
        int storedNormalY,
        int storedNormalZ,
        int faceMagic) {
    /** Same divisor jtrfp applies to raw U/V ints in TRI {@code .BIN} face blocks. */
    public static final float BIN_TEXTURE_UV_SCALE = (float) 0xFF0000;
    public static final int TYPE_IGNORE_TEXTURE = 0x00000019;
    public static final int TYPE_HELLBENDER = 0x0000000E;
    public static final int TYPE_NORMAL_TEXTURE = 0x00000018;
    public static final int TYPE_SHINY_TEXTURE = 0x00000029;
    public static final int TYPE_TRANSPARENT_MTM = 0x00000011;
    public static final int TYPE_TRANSPARENT_MTM2 = 0x00000033;

    public boolean isSolidColorFace() {
        return type == TYPE_IGNORE_TEXTURE;
    }

    public boolean usesTextureTransparency() {
        return type == TYPE_TRANSPARENT_MTM || type == TYPE_TRANSPARENT_MTM2;
    }
}
