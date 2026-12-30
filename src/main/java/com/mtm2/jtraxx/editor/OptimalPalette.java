package com.mtm2.jtraxx.editor;

import com.mtm2.jtraxx.domain.track.TextureSource;
import com.mtm2.jtraxx.domain.track.TrackBox;
import com.mtm2.jtraxx.domain.track.TrackDocument;
import com.mtm2.jtraxx.domain.track.TrackGroundBox;
import com.mtm2.jtraxx.domain.track.TrackModelPolygon;
import com.mtm2.jtraxx.domain.track.TrackPalette;
import com.mtm2.jtraxx.domain.track.TrackTexture;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * A palette made from the colours of the track's own textures ({@code CTrackPOD::OptimalPalette}).
 *
 * <p>Colours are counted with 5 bits a channel, weighted by how much each texture is used. The rarest are merged into
 * their nearest neighbours until 220 are left: 28 fixed ones and those the textures need most. Windows' own 20
 * colours complete the 256, although only 248 at most are used.
 */
public final class OptimalPalette {
    private static final int COLOURS = 32768;
    private static final int KEPT = 220;
    private static final int INDEX = 0x0FFF;
    /** The first ten colours of a Windows desktop with 256; Traxx asks the desktop for them. */
    private static final int[] WINDOWS = {
        0x000000, 0x800000, 0x008000, 0x808000, 0x000080, 0x800080, 0x008080, 0xC0C0C0, 0xC0DCC0, 0xA6CAF0,
    };

    private final int[] count = new int[COLOURS];

    private OptimalPalette() {
    }

    /** @return 256 colours of 3 bytes, or null when the track has no textures */
    public static byte[] of(TrackDocument document) {
        return new OptimalPalette().build(document);
    }

    private byte[] build(TrackDocument document) {
        countTextures(document);
        int most = Arrays.stream(count).max().orElse(0);
        if (most < 1) {
            return null;
        }
        int[] fixed = fixedColours();
        for (int colour : fixed) {
            count[key(colour)] += most;
        }
        for (int k = 1; k < COLOURS; k++) {
            if (count[k] > 0) {
                count[k] = (int) Math.sqrt(count[k]) + 1;
            }
        }
        mergeRareColours();

        byte[] palette = new byte[768];
        int next = 0;
        for (int colour : WINDOWS) {
            put(palette, next++, colour);
        }
        for (int colour : fixed) {
            put(palette, next++, colour);
            count[key(colour)] = 0;
        }
        for (int k = 1; k < COLOURS && next < 246; k++) {
            if (count[k] > 0) {
                put(palette, next++, red(k) << 16 | green(k) << 8 | blue(k));
            }
        }
        TrackPalette.applySystemColours(palette);
        return palette;
    }

    private void countTextures(TrackDocument document) {
        int[] uses = textureUses(document);
        List<TrackTexture> textures = document.getTextures();
        for (int i = 0; i < textures.size(); i++) {
            countPixels(document, textures.get(i), (int) Math.sqrt(Math.min(uses[i], 64) + 1));
        }
        Map<String, Integer> modelUses = modelTextureUses(document);
        for (TrackTexture texture : document.getModelTextures()) {
            countPixels(document, texture,
                    Math.min(modelUses.getOrDefault(TrackDocument.modelBasenameKey(texture.getName()), 0), 10));
        }
    }

    private void countPixels(TrackDocument document, TrackTexture texture, int uses) {
        TextureSource source = texture.getSource();
        byte[] pixels = source != null ? source.pixels() : texture.getData();
        byte[] colours = source != null ? source.palette() : document.getPalette().getActData();
        if (pixels == null || texture.isBad() || colours == null || colours.length < 768) {
            return;
        }
        int weight = (pixels.length == 64 * 64 ? 10 : 1) + uses;
        for (byte pixel : pixels) {
            int at = 3 * (pixel & 255);
            int red = (colours[at] & 255) >> 3;
            int green = (colours[at + 1] & 255) >> 3;
            int blue = (colours[at + 2] & 255) >> 3;
            int brightness = red + green + blue;
            // No sum of three 5-bit values passes 93, so Traxx's third step, above 128, is never reached.
            count[red << 10 | green << 5 | blue] += brightness > 64 ? 2 * weight : weight;
        }
    }

    private static int[] textureUses(TrackDocument document) {
        List<TrackTexture> textures = document.getTextures();
        int[] uses = new int[INDEX + 1];
        byte[] cells = document.getTerrain().getClrData();
        for (int i = 0; i + 1 < cells.length; i += 2) {
            uses[(cells[i] & 255 | cells[i + 1] << 8) & INDEX]++;
        }
        for (TrackGroundBox box : document.getGroundBoxes()) {
            for (int face : box.getFaceTexture()) {
                uses[face & INDEX]++;
            }
        }
        document.getAnimatedTextures().forEach(animation -> animation.getFrameTextureNames().forEach(name -> {
            for (int i = 0; i < textures.size(); i++) {
                if (TrackDocument.modelBasenameKey(textures.get(i).getName())
                        .equals(TrackDocument.modelBasenameKey(name))) {
                    uses[i]++;
                    break;
                }
            }
        }));
        return uses;
    }

    /** How many objects show each model texture. */
    private static Map<String, Integer> modelTextureUses(TrackDocument document) {
        Map<String, Set<String>> texturesOf = new HashMap<>();
        document.getModels().forEach(model -> {
            Set<String> names = new HashSet<>();
            for (TrackModelPolygon polygon : model.getPolygons()) {
                names.add(TrackDocument.modelBasenameKey(polygon.textureName()));
            }
            texturesOf.put(TrackDocument.modelBasenameKey(model.getName()), names);
        });
        Map<String, Integer> uses = new HashMap<>();
        for (TrackBox box : document.getBoxes()) {
            for (String name : texturesOf.getOrDefault(TrackDocument.modelBasenameKey(box.getModelName()), Set.of())) {
                uses.merge(name, 1, Integer::sum);
            }
        }
        return uses;
    }

    /** Four steps each of red, green, blue, yellow, cyan, magenta and grey. */
    private static int[] fixedColours() {
        int[] channels = {0xFF0000, 0x00FF00, 0x0000FF, 0xFFFF00, 0x00FFFF, 0xFF00FF, 0xFFFFFF};
        int[] colours = new int[28];
        for (int i = 0; i < colours.length; i++) {
            int level = 64 * (i / 7 + 1) - 1;
            colours[i] = channels[i % 7] & (level << 16 | level << 8 | level);
        }
        return colours;
    }

    private void mergeRareColours() {
        int[] used = new int[COLOURS];
        int size = 0;
        for (int k = 1; k < COLOURS; k++) {
            if (count[k] > 0) {
                used[size++] = k;
            }
        }
        used = Arrays.copyOf(used, size);
        int left = size;
        int threshold = 1;
        while (left > KEPT) {
            int target = left > 512 ? Integer.highestOneBit(Math.min(left - 1, 8192)) : KEPT;
            left = 0;
            for (int k : used) {
                if (count[k] >= threshold) {
                    left++;
                }
            }
            if (left > target) {
                threshold = target > 512 ? 2 * threshold : threshold + 1;
                continue;
            }
            int spared = Math.max(0, KEPT - left);
            for (int k : used) {
                if (count[k] > 0 && count[k] < threshold && spared-- <= 0) {
                    int nearest = nearest(used, k, threshold);
                    count[nearest] += count[k];
                    count[k] = 0;
                }
            }
        }
    }

    /** Of two equally near colours, the last. */
    private int nearest(int[] used, int colour, int threshold) {
        int best = 0;
        int least = Integer.MAX_VALUE;
        for (int k : used) {
            if (count[k] >= threshold) {
                int dr = red(k) - red(colour);
                int dg = green(k) - green(colour);
                int db = blue(k) - blue(colour);
                int distance = dr * dr + dg * dg + db * db;
                if (distance <= least) {
                    least = distance;
                    best = k;
                }
            }
        }
        return best;
    }

    private static int key(int rgb) {
        return (rgb >> 19 & 31) << 10 | (rgb >> 11 & 31) << 5 | rgb >> 3 & 31;
    }

    private static int red(int key) {
        return (key >> 10) * 8 + 7;
    }

    private static int green(int key) {
        return (key >> 5 & 31) * 8 + 7;
    }

    private static int blue(int key) {
        return (key & 31) * 8 + 7;
    }

    private static void put(byte[] palette, int index, int rgb) {
        palette[3 * index] = (byte) (rgb >> 16);
        palette[3 * index + 1] = (byte) (rgb >> 8);
        palette[3 * index + 2] = (byte) rgb;
    }
}
