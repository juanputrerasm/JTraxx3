package com.mtm2.jtraxx.editor;

import com.mtm2.jtraxx.domain.track.AnimatedTexture;
import com.mtm2.jtraxx.domain.track.TrackDocument;
import com.mtm2.jtraxx.domain.track.TrackGroundBox;
import com.mtm2.jtraxx.domain.track.TrackTerrain;
import com.mtm2.jtraxx.domain.track.TrackTexture;
import com.mtm2.jtraxx.domain.track.TrackTextureTransition;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Deque;
import java.util.List;
import java.util.function.IntUnaryOperator;

/**
 * The texture tools of TraxxViewEdit.cpp.
 *
 * <p>A cell is a 16-bit word: the texture's index in the low 12 bits, bit 12 for mirrored and the top two bits for
 * quarter turns.
 */
public final class TextureEditService {
    public static final int INDEX_MASK = 0x0FFF;
    public static final int MAX_TEXTURES = 512;
    private static final int PLACEMENT_MASK = 0xF000;
    private static final int MIRROR = 0x1000;

    /** Row and column of the transition grid for each set of corners over the threshold: transmap, {x, y}. */
    private static final int[][] TRANSITION_CELL = {
        {4, 4}, {0, 2}, {0, 0}, {0, 1}, {2, 2}, {1, 2}, {1, 1}, {1, 1},
        {2, 0}, {1, 1}, {1, 0}, {1, 1}, {2, 1}, {1, 1}, {1, 1}, {1, 1},
    };

    /** Another texture in the same place, turned and mirrored as before. */
    public static int withIndex(int word, int index) {
        return (word & PLACEMENT_MASK) | (index & INDEX_MASK);
    }

    public static int rotated(int word) {
        return turned(word, 1);
    }

    public static int mirrored(int word) {
        return word ^ MIRROR;
    }

    private static int turned(int word, int quarters) {
        return (word & 0x3FFF) | (((word >>> 14) + quarters & 3) << 14);
    }

    public int word(TrackTerrain terrain, int x, int y) {
        byte[] clr = terrain.getClrData();
        int side = terrain.getGridSize();
        int at = (x + y * side) * 2;
        if (clr == null || x < 0 || y < 0 || x >= side || y >= side || at + 1 >= clr.length) {
            return 0;
        }
        return Byte.toUnsignedInt(clr[at]) | Byte.toUnsignedInt(clr[at + 1]) << 8;
    }

    public void setWord(TrackTerrain terrain, int x, int y, int word) {
        int side = terrain.getGridSize();
        if (x < 0 || y < 0 || x >= side || y >= side) {
            return;
        }
        byte[] clr = terrain.getClrData();
        if (clr == null || clr.length < side * side * 2) {
            clr = clr == null ? new byte[side * side * 2] : Arrays.copyOf(clr, side * side * 2);
            terrain.setClrData(clr);
        }
        int at = (x + y * side) * 2;
        clr[at] = (byte) word;
        clr[at + 1] = (byte) (word >>> 8);
    }

    /** Paints an area. The cells lose any turn or mirroring they had. */
    public void paint(TrackTerrain terrain, CellArea area, int index) {
        change(terrain, area, word -> index & INDEX_MASK);
    }

    public void mirror(TrackTerrain terrain, CellArea area) {
        change(terrain, area, TextureEditService::mirrored);
    }

    public void rotate(TrackTerrain terrain, CellArea area) {
        change(terrain, area, TextureEditService::rotated);
    }

    /** Gives every cell of the map that shows the same texture as the given one the new texture. */
    public void replaceAll(TrackTerrain terrain, int x, int y, int index) {
        int old = word(terrain, x, y) & INDEX_MASK;
        change(terrain, wholeMap(terrain), word -> (word & INDEX_MASK) == old ? index & INDEX_MASK : word);
    }

    /** As {@link #replaceAll}, only for the cells connected to the given one. Traxx does not have this tool. */
    public void fill(TrackTerrain terrain, int x, int y, int index) {
        int old = word(terrain, x, y) & INDEX_MASK;
        if (old == (index & INDEX_MASK)) {
            return;
        }
        int side = terrain.getGridSize();
        Deque<int[]> pending = new ArrayDeque<>();
        pending.push(new int[] {x, y});
        while (!pending.isEmpty()) {
            int[] cell = pending.pop();
            if (cell[0] < 0 || cell[1] < 0 || cell[0] >= side || cell[1] >= side
                    || (word(terrain, cell[0], cell[1]) & INDEX_MASK) != old) {
                continue;
            }
            setWord(terrain, cell[0], cell[1], index & INDEX_MASK);
            pending.push(new int[] {cell[0] - 1, cell[1]});
            pending.push(new int[] {cell[0] + 1, cell[1]});
            pending.push(new int[] {cell[0], cell[1] - 1});
            pending.push(new int[] {cell[0], cell[1] + 1});
        }
    }

    /** Turns the area as one picture by a quarter, about its lower left corner. */
    public void rotateArea(TrackTerrain terrain, CellArea area) {
        int[] words = words(terrain, area.left(), area.bottom(), area.width(), area.height());
        int width = area.width();
        for (int y = 0; y < width; y++) {
            for (int x = 0; x < area.height(); x++) {
                int word = words[width - 1 - y + x * width];
                setWord(terrain, area.left() + x, area.bottom() + y, turned(word, (word & MIRROR) != 0 ? 3 : 1));
            }
        }
    }

    /** Mirrors the area as one picture, top to bottom. */
    public void mirrorArea(TrackTerrain terrain, CellArea area) {
        int[] words = words(terrain, area.left(), area.bottom(), area.width(), area.height());
        for (int y = 0; y < area.height(); y++) {
            for (int x = 0; x < area.width(); x++) {
                int word = words[x + (area.height() - 1 - y) * area.width()];
                setWord(terrain, area.left() + x, area.bottom() + y, mirrored(word));
            }
        }
    }

    /**
     * Fills the target area from the cells at the copied one. The target decides how much is pasted, and the copied
     * area is read as it is now, both as in Traxx.
     */
    public void paste(TrackTerrain terrain, CellArea copied, CellArea target) {
        int[] words = words(terrain, copied.left(), copied.bottom(), target.width(), target.height());
        pasteWords(terrain, words, target.width(), target.height(), target);
    }

    /** Puts a block of words at the area's lower left corner, as much of it as fits in the area. */
    public void pasteWords(TrackTerrain terrain, int[] words, int width, int height, CellArea target) {
        for (int y = 0; y < Math.min(height, target.height()); y++) {
            for (int x = 0; x < Math.min(width, target.width()); x++) {
                setWord(terrain, target.left() + x, target.bottom() + y, words[x + y * width]);
            }
        }
    }

    public int[] words(TrackTerrain terrain, int left, int bottom, int width, int height) {
        int[] words = new int[width * height];
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                words[x + y * width] = word(terrain, left + x, bottom + y);
            }
        }
        return words;
    }

    /** Textures the cells of an area from their heights, with edge pieces where the ground crosses the threshold. */
    public void applyTransition(TrackTerrain terrain, CellArea area, TrackTextureTransition transition) {
        int side = terrain.getGridSize();
        for (int y = area.bottom(); y <= area.top(); y++) {
            for (int x = area.left(); x <= area.right(); x++) {
                int[] corners = {
                    terrain.sampleHeightByteAt(x, y),
                    terrain.sampleHeightByteAt((x + 1) % side, y),
                    terrain.sampleHeightByteAt(x, (y + 1) % side),
                    terrain.sampleHeightByteAt((x + 1) % side, (y + 1) % side),
                };
                int texture = transitionTexture(transition, corners);
                if (texture >= 0) {
                    setWord(terrain, x, y, texture);
                }
            }
        }
    }

    private static int transitionTexture(TrackTextureTransition transition, int[] corners) {
        int threshold = transition.getThreshold();
        boolean invert = transition.isInvert();
        int over = 0;
        for (int i = 0; i < 4; i++) {
            if (invert ? corners[i] <= threshold : corners[i] >= threshold) {
                over |= 1 << i;
            }
        }
        if (over != 0 && over != 15) {
            int[] cell = TRANSITION_CELL[over];
            return transition.getGrid()[cell[0] * 3 + cell[1]];
        }
        boolean high = (over == 15) != invert;
        boolean fill = high
                ? transition.isFillToMax() && Arrays.stream(corners).allMatch(h -> h <= transition.getMaxAlt())
                : transition.isFillToMin() && Arrays.stream(corners).allMatch(h -> h >= transition.getMinAlt());
        if (!fill) {
            return -1;
        }
        return over == 15 ? transition.getGrid()[4] : transition.getBase();
    }

    /** The terrain textures that no cell, ground box or animation uses, by index. */
    public List<Integer> unusedTextures(TrackDocument document) {
        boolean[] used = new boolean[INDEX_MASK + 1];
        TrackTerrain terrain = document.getTerrain();
        for (int y = 0; y < terrain.getGridSize(); y++) {
            for (int x = 0; x < terrain.getGridSize(); x++) {
                used[word(terrain, x, y) & INDEX_MASK] = true;
            }
        }
        for (TrackGroundBox box : document.getGroundBoxes()) {
            for (int face : box.getFaceTexture()) {
                used[face & INDEX_MASK] = true;
            }
        }
        List<Integer> unused = new ArrayList<>();
        for (int i = 0; i < document.getTextures().size(); i++) {
            TrackTexture texture = document.getTextures().get(i);
            boolean animated = document.getAnimatedTextures().stream()
                    .flatMap(animation -> animation.getFrameTextureNames().stream())
                    .anyMatch(name -> sameTexture(name, texture.getName()));
            if (!used[i] && !animated) {
                unused.add(i);
            }
        }
        return unused;
    }

    /** Removes the textures that nothing uses. */
    public void deleteUnused(TrackDocument document) {
        List<Integer> unused = unusedTextures(document);
        for (int i = unused.size() - 1; i >= 0; i--) {
            delete(document, unused.get(i));
        }
    }

    /**
     * Removes a terrain texture. Later ones move down by one everywhere they are used; what showed the removed one
     * shows texture 0.
     */
    public void delete(TrackDocument document, int index) {
        String name = document.getTextures().get(index).getName();
        IntUnaryOperator remap = word -> {
            int texture = word & INDEX_MASK;
            return texture < index ? word : withIndex(word, texture == index ? 0 : texture - 1);
        };
        change(document.getTerrain(), wholeMap(document.getTerrain()), remap);
        for (TrackGroundBox box : document.getGroundBoxes()) {
            box.setFaceTexture(Arrays.stream(box.getFaceTexture()).map(remap).toArray());
        }
        List<AnimatedTexture> animations = document.getAnimatedTextures();
        animations.removeIf(animation -> !animation.getFrameTextureNames().isEmpty()
                && sameTexture(animation.getFrameTextureNames().get(0), name));
        for (AnimatedTexture animation : animations) {
            animation.getFrameTextureNames().removeIf(frame -> sameTexture(frame, name));
        }
        for (TrackTextureTransition transition : document.getTextureTransitions()) {
            int[] grid = transition.getGrid();
            for (int i = 0; i < grid.length; i++) {
                grid[i] = afterRemoval(grid[i], index);
            }
            transition.setBase(afterRemoval(transition.getBase(), index));
        }
        document.getTextures().remove(index);
    }

    /** A removed texture leaves its place in a transition empty; Traxx puts the one before it there. */
    private static int afterRemoval(int texture, int removed) {
        return texture == removed ? -1 : texture > removed ? texture - 1 : texture;
    }

    public static boolean sameTexture(String a, String b) {
        return TrackDocument.modelBasenameKey(a).equals(TrackDocument.modelBasenameKey(b));
    }

    public static CellArea wholeMap(TrackTerrain terrain) {
        return new CellArea(0, 0, terrain.getGridSize() - 1, terrain.getGridSize() - 1);
    }

    private void change(TrackTerrain terrain, CellArea area, IntUnaryOperator change) {
        for (int y = area.bottom(); y <= area.top(); y++) {
            for (int x = area.left(); x <= area.right(); x++) {
                int word = word(terrain, x, y);
                int next = change.applyAsInt(word);
                if (next != word) {
                    setWord(terrain, x, y, next);
                }
            }
        }
    }
}
