package com.mtm2.jtraxx.editor;

/**
 * Texture paint helpers shared by terrain and ground-box tools.
 */
public final class TexturePaintService {

    public int encodedTextureWithPreservedAlignment(int current, int textureIndex) {
        return (current & 0xF000) | (textureIndex & 0x0FFF);
    }
}
