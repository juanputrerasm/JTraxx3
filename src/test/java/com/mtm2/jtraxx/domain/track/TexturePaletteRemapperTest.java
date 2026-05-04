package com.mtm2.jtraxx.domain.track;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class TexturePaletteRemapperTest {
    @Test
    void remapsTextureBytesToNearestTrackPaletteEntry() {
        TrackDocument document = new TrackDocument();
        byte[] targetPalette = new byte[256 * 3];
        targetPalette[3] = (byte) 255;
        document.getPalette().setActData(targetPalette);

        TrackTexture texture = new TrackTexture();
        texture.setWidth(1);
        texture.setHeight(1);
        texture.setData(new byte[] {5});

        byte[] sourcePalette = new byte[256 * 3];
        sourcePalette[5 * 3] = (byte) 255;

        TexturePaletteRemapper.remapTexturePixelsToTrackPalette(document, texture, sourcePalette);

        assertEquals(1, Byte.toUnsignedInt(texture.getData()[0]));
    }
}
