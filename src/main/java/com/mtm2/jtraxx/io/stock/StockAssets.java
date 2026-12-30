package com.mtm2.jtraxx.io.stock;

import com.mtm2.jtraxx.domain.track.TrackPalette;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;

/**
 * The data built into Traxx 1.5.12, copied to resources by {@code scripts/extract-traxx-stock.py}. Every call returns
 * a fresh array.
 */
public final class StockAssets {
    /** Stock MTM2 palettes in Traxx's order; a fog map's first byte is an index into it. */
    public static final List<String> PALETTE_NAMES = List.of(
            "Farm Road", "Voodoo", "Excavation", "Scrapyard", "Heights", "Sidewinder", "Tinhorn", "Tumbleweed",
            "Breakneck", "Arena", "Pyramid", "Hypercube", "Graveyard", "C98", "Torture Pit", "MTM2 version of metalcr2");

    /** Sound themes of MTM2 by number. */
    public static final List<String> SOUND_THEMES = List.of(
            "Default", "Voodoo", "Excavation", "Farm Road", "Scrapyard", "Heights", "Sidewinder Canyon",
            "Tinhorn Junction", "Tumbleweed", "Breakneck Ridge", "Arena Rumble", "Pyramid Rumble", "Hypercube Rumble",
            "Graveyard", "Tweety birds (C98)", "15");

    /** The fog map index that says the palette is the track's own. */
    public static final int CUSTOM_PALETTE = PALETTE_NAMES.size();

    /** @param name file name without extension; {@code description} what it sounds like */
    public record StockSound(String name, String description) {}

    private StockAssets() {}

    /** 768 RGB bytes of stock MTM2 palette {@code index}. */
    public static byte[] palette(int index) {
        return bytes(String.format("palette/%02d.act", index));
    }

    /**
     * The number of the game's palette with these colours, or {@link #CUSTOM_PALETTE}. Traxx keeps it in the fog map's
     * first byte, which a POD does not have.
     */
    public static int paletteNumber(byte[] colours) {
        for (int i = 0; i < CUSTOM_PALETTE; i++) {
            byte[] stock = palette(i);
            TrackPalette.applySystemColours(stock);
            if (colours != null && Arrays.equals(stock, Arrays.copyOf(colours, stock.length))) {
                return i;
            }
        }
        return CUSTOM_PALETTE;
    }

    /** The MTM1 palette, also what a texture without an {@code .ACT} is read against. */
    public static byte[] metalcr2Palette() {
        return bytes("palette/metalcr2.act");
    }

    /** The Farm Road fog map, which a new MTM2 track gets. */
    public static byte[] farmRoadFogMap() {
        return bytes("fog/tpark.map");
    }

    /** What a POD gets when the track has no fog map: every MTM1 track. */
    public static byte[] metalcr2FogMap() {
        return bytes("fog/metalcr2.map");
    }

    public static byte[] metalcr2FogMix() {
        return bytes("fog/metalcr2.mix");
    }

    public static byte[] defaultFogFog() {
        return bytes("fog/default.fog");
    }

    public static byte[] defaultFogLte() {
        return bytes("fog/default.lte");
    }

    /** The picture shown when a track is chosen ({@code UI\<prefix>S.BMP}). */
    public static byte[] browsePicture() {
        return bytes("ui/browse.bmp");
    }

    /** The small picture in the track list ({@code UI\<prefix>L.BMP}). */
    public static byte[] icon() {
        return bytes("ui/icon.bmp");
    }

    /** Traxx's drawing of the 18 icons of the game, 3 across and 6 down, each of 32 x 24. */
    public static byte[] stockIcons() {
        return bytes("ui/stock-icons.bmp");
    }

    public static byte[] patterns() {
        return bytes("patterns.txp");
    }

    /** Impact sounds of the stock games. */
    public static List<StockSound> impactSounds() {
        return sounds("sounds.txt");
    }

    /** Looping sounds of the stock games. */
    public static List<StockSound> continuousSounds() {
        return sounds("sounds-continuous.txt");
    }

    private static List<StockSound> sounds(String table) {
        return new String(bytes(table), StandardCharsets.ISO_8859_1).lines()
                .map(line -> line.split("\t"))
                .filter(cells -> cells.length > 1)
                .map(cells -> new StockSound(cells[0], cells[1].replaceAll("^\"|\"$", "")))
                .toList();
    }

    private static byte[] bytes(String name) {
        try (InputStream in = StockAssets.class.getResourceAsStream("/com/mtm2/jtraxx/stock/" + name)) {
            if (in == null) {
                throw new IllegalStateException("Missing built-in file " + name);
            }
            return in.readAllBytes();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
