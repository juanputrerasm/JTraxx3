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
}
