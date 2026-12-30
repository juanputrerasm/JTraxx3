package com.mtm2.jtraxx.domain.track;

/**
 * A texture as its file has it, before its colours were matched to the track's palette. The arrays are never changed.
 *
 * @param pixels the {@code .RAW}
 * @param palette the {@code .ACT} it was made with, 768 bytes
 */
public record TextureSource(byte[] pixels, byte[] palette) {
}
