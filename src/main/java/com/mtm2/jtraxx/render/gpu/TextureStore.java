package com.mtm2.jtraxx.render.gpu;

import static org.lwjgl.opengl.GL33C.*;

import com.mtm2.jtraxx.domain.track.TextureSource;
import com.mtm2.jtraxx.domain.track.TrackTexture;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import org.lwjgl.opengl.EXTTextureFilterAnisotropic;
import org.lwjgl.opengl.GL;
import org.lwjgl.system.MemoryUtil;

/**
 * The track's textures in four texture arrays, one per size, so a whole scene draws without changing texture.
 *
 * <p>A texture is known by a layer code: the array in the high bits, the layer in the low 16. A texture that cuts
 * out (faces whose palette index 0 is a hole) has its own layer, with the holes transparent. Codes from
 * {@link #ANIMATED} on name a row of a table that holds the code to show now, so animated textures change without
 * new meshes.
 */
final class TextureStore {
    static final int NONE = -1;
    static final int[] SIDES = {64, 128, 256, 512};
    static final int ANIMATED = SIDES.length << 16;
    private static final int MAX_ANIMATED = 1024;
    private static final int FIRST_UNIT = 0;
    private static final int TABLE_UNIT = 7;

    private record Key(TrackTexture texture, boolean cutout) {
        @Override
        public boolean equals(Object other) {
            return other instanceof Key key && key.texture == texture && key.cutout == cutout;
        }

        @Override
        public int hashCode() {
            return System.identityHashCode(texture) * 2 + (cutout ? 1 : 0);
        }
    }

    private record Animation(List<Integer> codes, float frameSeconds) {
    }

    private final int[] arrays = new int[SIDES.length];
    private final List<List<byte[]>> layers = new ArrayList<>();
    private final boolean[] dirty = new boolean[SIDES.length];
    private final Map<Key, Integer> codes = new java.util.HashMap<>();
    private final Map<TrackTexture, Integer> trueColours = new IdentityHashMap<>();
    private final Map<TrackTexture, byte[]> seen = new IdentityHashMap<>();
    private int[] palette = new int[256];
    private final List<Animation> animations = new ArrayList<>();
    private final int table = glGenTextures();
    private int generation;

    TextureStore() {
        for (int i = 0; i < SIDES.length; i++) {
            arrays[i] = glGenTextures();
            layers.add(new ArrayList<>());
            dirty[i] = true;
        }
    }

    /** Grows when the codes given out before no longer hold: whatever stores them must be rebuilt. */
    int generation() {
        return generation;
    }

    int[] palette() {
        return palette;
    }

    void setPalette(int[] colors) {
        if (!Arrays.equals(colors, palette)) {
            palette = colors.clone();
            clear();
        }
    }

    void clear() {
        codes.clear();
        trueColours.clear();
        animations.clear();
        seen.clear();
        for (int i = 0; i < SIDES.length; i++) {
            layers.get(i).clear();
            dirty[i] = true;
        }
        generation++;
    }

    static boolean hasPicture(TrackTexture texture) {
        return texture != null
                && texture.getData() != null
                && texture.getWidth() > 0
                && texture.getHeight() > 0
                && texture.getData().length >= texture.getWidth() * texture.getHeight();
    }

    /** The layer code of {@code texture}, or {@link #NONE} when it has no picture. */
    int layer(TrackTexture texture, boolean cutout) {
        if (!hasPicture(texture)) {
            return NONE;
        }
        byte[] data = texture.getData();
        byte[] before = seen.put(texture, data);
        if (before != null && before != data) {
            clear();
            seen.put(texture, data);
        }
        return codes.computeIfAbsent(new Key(texture, cutout), key -> add(texture, data, palette, cutout));
    }

    /** The code of a texture that changes; frames without a picture are left out. */
    int animated(List<TrackTexture> frames, boolean cutout, float frameSeconds) {
        int before = generation;
        List<Integer> shown = frames.stream().map(frame -> layer(frame, cutout)).filter(code -> code != NONE).toList();
        if (before != generation) {
            shown = frames.stream().map(frame -> layer(frame, cutout)).filter(code -> code != NONE).toList();
        }
        if (shown.size() < 2 || frameSeconds <= 0) {
            return shown.isEmpty() ? NONE : shown.get(0);
        }
        Animation animation = new Animation(shown, frameSeconds);
        int known = animations.indexOf(animation);
        if (known < 0 && animations.size() == MAX_ANIMATED) {
            return shown.get(0);
        }
        if (known < 0) {
            known = animations.size();
            animations.add(animation);
        }
        return ANIMATED + known;
    }

    /** Like {@link #layer}, in the picture's own colours and not the track palette's nearest ones. */
    int trueColourLayer(TrackTexture texture) {
        if (!hasPicture(texture) || texture.getSource() == null) {
            return layer(texture, false);
        }
        return trueColours.computeIfAbsent(texture, key -> {
            TextureSource source = texture.getSource();
            int[] colors = new int[256];
            for (int i = 0; i < 256; i++) {
                colors[i] = Byte.toUnsignedInt(source.palette()[i * 3]) << 16
                        | Byte.toUnsignedInt(source.palette()[i * 3 + 1]) << 8 | Byte.toUnsignedInt(source.palette()[i * 3 + 2]);
            }
            return add(texture, source.pixels(), colors, false);
        });
    }

    private int add(TrackTexture texture, byte[] data, int[] colors, boolean cutout) {
        int size = 0;
        int longest = Math.max(texture.getWidth(), texture.getHeight());
        while (size < SIDES.length - 1 && SIDES[size] < longest) {
            size++;
        }
        List<byte[]> list = layers.get(size);
        list.add(pixels(texture, data, colors, cutout, SIDES[size]));
        dirty[size] = true;
        return size << 16 | (list.size() - 1);
    }

    private static byte[] pixels(TrackTexture texture, byte[] data, int[] colors, boolean cutout, int side) {
        int width = texture.getWidth();
        int height = texture.getHeight();
        byte[] rgba = new byte[side * side * 4];
        for (int y = 0; y < side; y++) {
            int row = y * height / side * width;
            for (int x = 0; x < side; x++) {
                int index = Byte.toUnsignedInt(data[row + x * width / side]);
                if (cutout && index == 0) {
                    continue;
                }
                int color = colors[index];
                int at = (y * side + x) * 4;
                rgba[at] = (byte) (color >> 16);
                rgba[at + 1] = (byte) (color >> 8);
                rgba[at + 2] = (byte) color;
                rgba[at + 3] = (byte) 255;
            }
        }
        return rgba;
    }

    /** Sends what changed and binds the arrays to units 0 to 3, with the animations as they stand at a time. */
    void bind(double seconds) {
        int[] now = new int[MAX_ANIMATED];
        for (int i = 0; i < animations.size(); i++) {
            Animation animation = animations.get(i);
            now[i] = animation.codes.get((int) ((long) (seconds / animation.frameSeconds) % animation.codes.size()));
        }
        glActiveTexture(GL_TEXTURE0 + TABLE_UNIT);
        glBindTexture(GL_TEXTURE_2D, table);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_NEAREST);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_NEAREST);
        glTexImage2D(GL_TEXTURE_2D, 0, GL_R32I, MAX_ANIMATED, 1, 0, GL_RED_INTEGER, GL_INT, now);
        for (int i = 0; i < SIDES.length; i++) {
            glActiveTexture(GL_TEXTURE0 + FIRST_UNIT + i);
            glBindTexture(GL_TEXTURE_2D_ARRAY, arrays[i]);
            if (dirty[i]) {
                upload(SIDES[i], layers.get(i));
                dirty[i] = false;
            }
        }
    }

    private static void upload(int side, List<byte[]> layers) {
        ByteBuffer all = MemoryUtil.memCalloc(side * side * 4, Math.max(1, layers.size()));
        try {
            for (byte[] layer : layers) {
                all.put(layer);
            }
            all.clear();
            glTexImage3D(GL_TEXTURE_2D_ARRAY, 0, GL_RGBA8, side, side, Math.max(1, layers.size()), 0, GL_RGBA, GL_UNSIGNED_BYTE, all);
        } finally {
            MemoryUtil.memFree(all);
        }
        glGenerateMipmap(GL_TEXTURE_2D_ARRAY);
        glTexParameteri(GL_TEXTURE_2D_ARRAY, GL_TEXTURE_MIN_FILTER, GL_LINEAR_MIPMAP_LINEAR);
        glTexParameteri(GL_TEXTURE_2D_ARRAY, GL_TEXTURE_MAG_FILTER, GL_LINEAR);
        glTexParameteri(GL_TEXTURE_2D_ARRAY, GL_TEXTURE_WRAP_S, GL_CLAMP_TO_EDGE);
        glTexParameteri(GL_TEXTURE_2D_ARRAY, GL_TEXTURE_WRAP_T, GL_CLAMP_TO_EDGE);
        if (GL.getCapabilities().GL_EXT_texture_filter_anisotropic) {
            glTexParameterf(GL_TEXTURE_2D_ARRAY, EXTTextureFilterAnisotropic.GL_TEXTURE_MAX_ANISOTROPY_EXT, 8f);
        }
    }

    static void setSamplers(ShaderProgram program) {
        for (int i = 0; i < SIDES.length; i++) {
            program.setInt("tiles" + i, FIRST_UNIT + i);
        }
        program.setInt("animated", TABLE_UNIT);
    }
}
