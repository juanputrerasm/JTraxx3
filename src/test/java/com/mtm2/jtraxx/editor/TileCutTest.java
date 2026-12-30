package com.mtm2.jtraxx.editor;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class TileCutTest {
    @Test
    void asManyAsFitInThePicture() {
        assertEquals(4, TileCut.most(256, 0, 64, false));
        assertEquals(3, TileCut.most(256, 1, 64, false));
        // Four tiles that share 4 pixels take 4 * 60 + 4.
        assertEquals(4, TileCut.most(244, 0, 64, true));
        assertEquals(3, TileCut.most(243, 0, 64, true));
        assertEquals(1, TileCut.most(64, 0, 64, true));
        assertEquals(16, TileCut.most(4096, 0, 64, true));
    }

    @Test
    void neighboursShareFourPixels() {
        int width = 130;
        byte[] picture = new byte[width * 70];
        for (int i = 0; i < picture.length; i++) {
            picture[i] = (byte) (i % width);
        }
        TileCut cut = new TileCut(3, 2, 64, true, 1, 2);
        byte[] first = cut.cut(picture, width, 0, 0);
        byte[] second = cut.cut(picture, width, 1, 0);
        assertEquals(3, first[0]);
        assertEquals(63, second[0]);
        for (int i = 0; i < 4; i++) {
            assertEquals(first[60 + i], second[i]);
        }
    }

    @Test
    void namesHaveColumnThenRow() {
        assertEquals("road" + "a" + "f", TileCut.name("road", 10, 15));
    }
}
