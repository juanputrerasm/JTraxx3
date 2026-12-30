package com.mtm2.jtraxx.domain.track;

import java.util.List;

/**
 * One face of a {@code .BIN} model.
 *
 * @param type the face's record number in the file
 * @param textureName upper case, empty for none
 * @param textureFrames the textures of an animated face in order, empty for the others
 * @param frameSeconds how long each of those is shown, 0 when the file does not say
 * @param twoSided whether it is drawn from behind too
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
        int faceMagic,
        List<String> textureFrames,
        float frameSeconds,
        boolean twoSided) {

    /** One texture across, in {@link #textureU()} and {@link #textureV()}: 256 texels of 16.16. */
    public static final float BIN_TEXTURE_UV_SCALE = 0x1000000;
    public static final int TYPE_IGNORE_TEXTURE = 0x00000019;
    public static final int TYPE_HELLBENDER = 0x0000000E;
    public static final int TYPE_NORMAL_TEXTURE = 0x00000018;
    public static final int TYPE_SHINY_TEXTURE = 0x00000029;
    public static final int TYPE_TRANSPARENT_MTM = 0x00000011;
    public static final int TYPE_TRANSPARENT_MTM2 = 0x00000033;
    private static final int TYPE_TRANSPARENT_FACET = 0x00000038;

    public TrackModelPolygon(
            int type, String textureName, int[] vertexIndices, int[] textureU, int[] textureV, int solidColorRgb,
            int storedNormalX, int storedNormalY, int storedNormalZ, int faceMagic) {
        this(type, textureName, vertexIndices, textureU, textureV, solidColorRgb, storedNormalX, storedNormalY,
                storedNormalZ, faceMagic, List.of(), 0, false);
    }

    /** Whether it is drawn in {@link #solidColorRgb()}: the four face records without texture coordinates. */
    public boolean isSolidColorFace() {
        return type == TYPE_IGNORE_TEXTURE || type == 0x05 || type == 0x06 || type == 0x0F;
    }

    public boolean usesTextureTransparency() {
        return type == TYPE_TRANSPARENT_MTM || type == TYPE_TRANSPARENT_MTM2 || type == TYPE_TRANSPARENT_FACET;
    }
}
