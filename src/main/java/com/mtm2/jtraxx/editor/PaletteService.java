package com.mtm2.jtraxx.editor;

import com.mtm2.jtraxx.domain.track.TexturePaletteRemapper;
import com.mtm2.jtraxx.domain.track.TrackDocument;
import com.mtm2.jtraxx.domain.track.TrackPalette;
import com.mtm2.jtraxx.io.stock.StockAssets;
import java.util.Arrays;

/** Changes the palette of an MTM2 track, with everything that depends on it. An MTM1 track always has the game's. */
public final class PaletteService {
    private static final int SIZE = 768;
    private static final int FOG_BIAS = 3;
    private static final int FIRST_FOG_COLOUR = 10;
    private static final int END_OF_FOG_COLOURS = 230;

    private PaletteService() {
    }

    /** Takes a palette of the game by its place in {@link StockAssets#PALETTE_NAMES}. */
    public static void selectStock(TrackDocument document, int index) {
        if (document.isMtm2()) {
            byte[] colours = StockAssets.palette(index);
            change(document, colours, index == 0 ? StockAssets.farmRoadFogMap() : fogMap(colours, index));
        }
    }

    /** Takes 256 colours of the user's own. */
    public static void selectCustom(TrackDocument document, byte[] rgb768) {
        if (document.isMtm2()) {
            byte[] colours = Arrays.copyOf(rgb768, SIZE);
            change(document, colours, fogMap(colours, StockAssets.CUSTOM_PALETTE));
        }
    }

    private static void change(TrackDocument document, byte[] colours, byte[] fogMap) {
        byte[] before = document.getPalette().getActData();
        TrackPalette.applySystemColours(colours);
        document.getPalette().setActData(colours);
        document.setFogMap(fogMap);
        document.getTextures().forEach(texture -> TexturePaletteRemapper.recolour(document, texture, before));
        document.getModelTextures().forEach(texture -> TexturePaletteRemapper.recolour(document, texture, before));
    }

    /**
     * The nearest colour for each of 32 steps of red, green and blue, from which the game mixes its fog. The first
     * byte holds the palette's number, as Traxx keeps it.
     */
    private static byte[] fogMap(byte[] colours, int number) {
        byte[] map = new byte[32768];
        int at = 0;
        for (int red = FOG_BIAS; red < 256; red += 8) {
            for (int green = FOG_BIAS; green < 256; green += 8) {
                for (int blue = FOG_BIAS; blue < 256; blue += 8) {
                    map[at++] = (byte) nearestFogColour(colours, red, green, blue);
                }
            }
        }
        map[0] = (byte) number;
        return map;
    }

    /** Of two equally near colours Traxx takes the last. */
    private static int nearestFogColour(byte[] colours, int red, int green, int blue) {
        int best = 0;
        int least = Integer.MAX_VALUE;
        for (int i = FIRST_FOG_COLOUR; i < END_OF_FOG_COLOURS; i++) {
            int dr = (colours[3 * i] & 255) - red;
            int dg = (colours[3 * i + 1] & 255) - green;
            int db = (colours[3 * i + 2] & 255) - blue;
            int distance = dr * dr + dg * dg + db * db;
            if (distance <= least) {
                least = distance;
                best = i;
            }
        }
        return best;
    }
}
