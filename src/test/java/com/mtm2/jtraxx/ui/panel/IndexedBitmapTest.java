package com.mtm2.jtraxx.ui.panel;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

import java.awt.image.BufferedImage;
import java.awt.image.IndexColorModel;
import org.junit.jupiter.api.Test;

class IndexedBitmapTest {
    @Test
    void fewColoursAreKeptExactly() {
        BufferedImage picture = new BufferedImage(16, 16, BufferedImage.TYPE_INT_RGB);
        for (int i = 0; i < 256; i++) {
            picture.setRGB(i % 16, i / 16, i * 0x010203 & 0xFFFFFF);
        }
        BufferedImage indexed = IndexedBitmap.indexed(picture);
        assertEquals(8, indexed.getColorModel().getPixelSize());
        for (int i = 0; i < 256; i++) {
            assertEquals(picture.getRGB(i % 16, i / 16), indexed.getRGB(i % 16, i / 16));
        }
        assertSame(indexed, IndexedBitmap.indexed(indexed));
    }

    @Test
    void manyColoursComeClose() {
        BufferedImage picture = new BufferedImage(64, 64, BufferedImage.TYPE_INT_RGB);
        for (int i = 0; i < 4096; i++) {
            picture.setRGB(i % 64, i / 64, i % 64 * 4 << 16 | i / 64 * 4 << 8);
        }
        BufferedImage indexed = IndexedBitmap.indexed(picture);
        assertEquals(true, indexed.getColorModel() instanceof IndexColorModel);
        for (int i = 0; i < 4096; i += 37) {
            int wanted = picture.getRGB(i % 64, i / 64);
            int got = indexed.getRGB(i % 64, i / 64);
            for (int shift = 0; shift <= 16; shift += 8) {
                assertEquals(wanted >> shift & 255, got >> shift & 255, 20);
            }
        }
    }
}
