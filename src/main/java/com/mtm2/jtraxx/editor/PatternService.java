package com.mtm2.jtraxx.editor;

import com.mtm2.jtraxx.domain.track.TrackDocument;
import com.mtm2.jtraxx.domain.track.TrackTerrain;
import com.mtm2.jtraxx.domain.track.TrackTexture;
import com.mtm2.jtraxx.io.txp.TexturePattern;
import java.util.ArrayList;
import java.util.List;
import java.util.TreeMap;

/** Texture patterns: Build and Extract of TexturePattern.cpp. */
public final class PatternService {
    public static final int MAX_SIDE = 16;
    private static final int INDEX = 0x0FFF;
    private static final int THUMBNAIL = 100;

    private final TextureEditService textures = new TextureEditService();

    /** Makes a pattern of an area; null when it is a single cell or more than 16 cells wide or high. */
    public TexturePattern build(TrackDocument document, CellArea area, String name) {
        int width = area.width();
        int height = area.height();
        if (area.isSingleCell() || width > MAX_SIDE || height > MAX_SIDE) {
            return null;
        }
        TrackTerrain terrain = document.getTerrain();
        int[] cells = textures.words(terrain, area.left(), area.bottom(), width, height);
        // The pattern lists its textures in the order the track has them.
        TreeMap<Integer, Integer> places = new TreeMap<>();
        for (int word : cells) {
            if ((word & INDEX) < document.getTextures().size()) {
                places.put(word & INDEX, 0);
            }
        }
        TexturePattern pattern = new TexturePattern();
        for (int index : places.keySet()) {
            places.put(index, pattern.getTextureNames().size());
            pattern.getTextureNames().add(document.getTextures().get(index).getName());
        }
        drawThumbnail(document, pattern, cells, width, height);
        for (int i = 0; i < cells.length; i++) {
            cells[i] = TextureEditService.withIndex(cells[i], places.getOrDefault(cells[i] & INDEX, 0));
        }
        pattern.setName(name);
        pattern.setWidth(width);
        pattern.setHeight(height);
        pattern.setEncodedCells(cells);
        return pattern;
    }

    private static void drawThumbnail(
            TrackDocument document, TexturePattern pattern, int[] cells, int width, int height) {
        int tile = 64;
        while (tile > THUMBNAIL / Math.max(width, height)) {
            tile >>= 1;
        }
        byte[] pixels = new byte[width * tile * height * tile];
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                int word = cells[x + y * width];
                if ((word & INDEX) < document.getTextures().size()) {
                    TrackTexture texture = document.getTextures().get(word & INDEX);
                    drawTile(texture, word, tile, pixels, x * tile + (height - 1 - y) * tile * width * tile, width * tile);
                }
            }
        }
        int[] palette = new int[256];
        byte[] act = document.getPalette().getActData();
        for (int i = 0; act != null && i < 256 && 3 * i + 2 < act.length; i++) {
            palette[i] = 0xFF000000 | (act[3 * i] & 255) << 16 | (act[3 * i + 1] & 255) << 8 | act[3 * i + 2] & 255;
        }
        pattern.setThumbnailWidth(width * tile);
        pattern.setThumbnailHeight(height * tile);
        pattern.setThumbnailPalette(palette);
        pattern.setThumbnailData(pixels);
    }

    private static void drawTile(TrackTexture texture, int word, int tile, byte[] pixels, int start, int stride) {
        int side = texture.getWidth();
        byte[] data = texture.getData();
        if (data == null || side < tile || data.length < side * side) {
            return;
        }
        int step = side / tile;
        int last = tile - 1;
        for (int j = 0; j < tile; j++) {
            for (int i = 0; i < tile; i++) {
                int y = (word & 0x1000) != 0 ? last - j : j;
                int x = (word & 0x2000) != 0 ? last - i : i;
                int[] from = switch (word >>> 14 & 3) {
                    case 1 -> new int[] {y, last - x};
                    case 2 -> new int[] {last - x, last - y};
                    case 3 -> new int[] {last - y, x};
                    default -> new int[] {x, y};
                };
                pixels[start + i + j * stride] = data[from[0] * step + from[1] * step * side];
            }
        }
    }

    /** The textures of a pattern that the track does not have. */
    public List<String> missingTextures(TrackDocument document, TexturePattern pattern) {
        List<String> missing = new ArrayList<>();
        for (String name : pattern.getTextureNames()) {
            if (indexOf(document, name) < 0) {
                missing.add(name);
            }
        }
        return missing;
    }

    /** Puts a pattern at the lower left corner of an area, as much of it as the area holds. */
    public void paste(TrackDocument document, TexturePattern pattern, CellArea area) {
        int[] cells = pattern.getEncodedCells().clone();
        for (int i = 0; i < cells.length; i++) {
            int place = cells[i] & INDEX;
            int index = place < pattern.getTextureNames().size()
                    ? indexOf(document, pattern.getTextureNames().get(place)) : 0;
            cells[i] = TextureEditService.withIndex(cells[i], Math.max(0, index));
        }
        textures.pasteWords(document.getTerrain(), cells, pattern.getWidth(), pattern.getHeight(), area);
    }

    private static int indexOf(TrackDocument document, String name) {
        List<TrackTexture> all = document.getTextures();
        for (int i = 0; i < all.size(); i++) {
            if (TextureEditService.sameTexture(all.get(i).getName(), name)) {
                return i;
            }
        }
        return -1;
    }
}
