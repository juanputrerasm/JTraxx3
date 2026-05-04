package com.mtm2.jtraxx.domain.track;

/**
 * Decoded polygon from a legacy BIN model payload.
 */
public record TrackModelPolygon(
        int type,
        String textureName,
        int[] vertexIndices,
        int[] textureU,
        int[] textureV) {
    /** Same divisor jtrfp applies to raw U/V ints in Terminal-Reality BIN face blocks. */
    public static final float BIN_TEXTURE_UV_SCALE = (float) 0xFF0000;
}
