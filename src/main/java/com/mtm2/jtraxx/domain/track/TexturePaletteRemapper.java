package com.mtm2.jtraxx.domain.track;

import com.mtm2.jtraxx.domain.track.TrackTexture;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Base64;
import java.util.Locale;
import openphotex.texture.RawTextures;

/**
 * Remaps 8-bit texture indices from a per-texture {@code .ACT} into the track's master palette,
 * matching {@link com.mtm2.jtraxx.io.txx.TxxTrackReader} / {@link com.mtm2.jtraxx.io.podtrack.PodTrackLoader} behavior.
 */
public final class TexturePaletteRemapper {

    private static final int LEGACY_PALETTE_SIZE = 256 * 3;
    private static final int LEGACY_RENDERABLE_PALETTE_COLORS = 246;
    /** Fallback RGB triplets when a texture's companion {@code .ACT} is missing (matches POD / TXX loaders). */
    private static final byte[] DEFAULT_TEXTURE_PALETTE = Base64.getDecoder().decode(
            "AAAACAgIEBAQGRkZISEhKSkpMTExOjo6QkJCSkpKUlJSWlpaY2Nja2trc3Nze3t7hISEjIyMlJSUnJycpaWlra2ttbW1vb29xcXFzs7O1tbW3t7e5ubm7+/v9/f3////BQUFCgkJDg0NExISGBgXHRwaIyEeKCgjLS0mMjMqNzkuOj4xPUQ1QEs4QVA7Q1g/SWBFUGpLVXJRWntWYINcZo1ibJZncZ1ueaN2gqp/ibCHkbaPmLyXocKhqciprcytBgYGCwoKEA8PFBMTGRgYHxwcJSEgKiUlLykoNS0sOzIwQTY0Rzs4TT46U0M+WkhBYU1Ga1VMdFtRf2NWimtblHJfn3lkp4NsrYt0tJV9u52GwaWOyK6Xzrih1L+p2sezDgAAKQUBRAkDXw4EehMFlRgGsBwIyyEJ0j0M2FkQ33QT5ZAW7KwZ8sgd+eMg//8jABQUBh4UDCgUEjIUGDwUHkYVI1AVKVoVL2QVNW4VUIYnap45hbdLn89cuudu1P+APz8IT08KXl4Mbm4OfX0Qjo4Snp4Ur68Wv78Yz88a398c7+8e//8g//9N//95//+mPwgITwoKXgwMbg4OfRAQjhISnhQUrxYWvxgYzxoa3xwc7x4e/yEh/01N/3p6/6amQgsLUREOYRkQcCERgS0WkTUYoDwZsUIbv0we1lMZ71wS+WgY/3cj/5hP/7l6/9qmCAg/CgpPDAxeDg5uEBB9EhKOFBSeFhavGBi/GhrPHBzfHh7vICD/TU3/eXn/pqb/Mwg/QwpPUgxeYg5ucRB9ghKOkhSeoxavsxi/wRrPzhzf3B7v6SD/8E3/+Hn+/6b+CD8ICk8KDF4MDm4OEH0QEo4SFJ4UFq8WGL8YGs8aHN8cHu8eI/8jT/9Pev96pv+mGFpzIXOEKYyMMZycOaWlQq2tSr21Usa9Ws7GY9bGY9bOc97Oe+fehO/ehPfnnP/3AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA");

    private TexturePaletteRemapper() {
    }

    /**
     * Gives a texture the picture of a {@code .RAW} file and its {@code .ACT}, and matches its colours to the track's.
     *
     * @param palette null when the texture has none; Traxx then takes the stock one
     */
    public static void setPicture(TrackDocument document, TrackTexture texture, byte[] pixels, byte[] palette) {
        int side = RawTextures.rawTextureSide(pixels.length);
        texture.setWidth(side > 0 ? side : 64);
        texture.setHeight(side > 0 ? side : 64);
        if (side == 0) {
            texture.setBad(true);
            return;
        }
        byte[] own = palette != null && palette.length >= LEGACY_PALETTE_SIZE
                ? Arrays.copyOf(palette, LEGACY_PALETTE_SIZE)
                : defaultTexturePalette();
        texture.setBad(false);
        texture.setData(pixels.clone());
        texture.setSource(new TextureSource(pixels, own));
        remapTexturePixelsToTrackPalette(document, texture, own);
    }

    /**
     * Matches a texture to the track's palette after that changed. Its own colours are used when they are known, and
     * otherwise those it had in the palette before.
     */
    public static void recolour(TrackDocument document, TrackTexture texture, byte[] paletteBefore) {
        TextureSource source = texture.getSource();
        if (texture.getData() == null || texture.isBad() || source == null && paletteBefore == null) {
            return;
        }
        texture.setData((source != null ? source.pixels() : texture.getData()).clone());
        texture.setSource(source);
        remapTexturePixelsToTrackPalette(document, texture, source != null ? source.palette() : paletteBefore);
    }

    /**
     * Rewrites {@link TrackTexture#getData()} in place so each byte indexes the track palette
     * ({@link TrackDocument#getPalette()}) instead of the texture's companion {@code .ACT}.
     */
    public static void remapTexturePixelsToTrackPalette(TrackDocument document, Path artFolder, TrackTexture texture) {
        byte[] target = document.getPalette().getActData();
        byte[] data = texture.getData();
        if (artFolder == null
                || !Files.isDirectory(artFolder)
                || target == null
                || target.length < LEGACY_PALETTE_SIZE
                || data == null
                || texture.getWidth() < 1
                || texture.getHeight() < 1) {
            return;
        }
        byte[] source = loadCompanionActPalette(artFolder, texture.getName());
        remapTexturePixelsToTrackPalette(document, texture, source);
    }

    /**
     * Rewrites {@link TrackTexture#getData()} using a caller-supplied source palette.
     */
    public static void remapTexturePixelsToTrackPalette(
            TrackDocument document,
            TrackTexture texture,
            byte[] sourcePalette) {
        byte[] target = document.getPalette().getActData();
        byte[] data = texture.getData();
        if (target == null
                || target.length < LEGACY_PALETTE_SIZE
                || data == null
                || texture.getWidth() < 1
                || texture.getHeight() < 1) {
            return;
        }
        byte[] source = sourcePalette != null && sourcePalette.length >= LEGACY_PALETTE_SIZE
                ? sourcePalette
                : DEFAULT_TEXTURE_PALETTE;
        byte[] pixelMap = new byte[256];
        for (int i = 0; i < 256; i++) {
            int sourceR = Byte.toUnsignedInt(source[i * 3]);
            int sourceG = Byte.toUnsignedInt(source[i * 3 + 1]);
            int sourceB = Byte.toUnsignedInt(source[i * 3 + 2]);
            int bestMatch = 0;
            int bestDistance = Integer.MAX_VALUE;
            for (int j = 0; j < LEGACY_RENDERABLE_PALETTE_COLORS; j++) {
                int dr = Byte.toUnsignedInt(target[j * 3]) - sourceR;
                int dg = Byte.toUnsignedInt(target[j * 3 + 1]) - sourceG;
                int db = Byte.toUnsignedInt(target[j * 3 + 2]) - sourceB;
                int distance = dr * dr + dg * dg + db * db;
                if (distance < bestDistance) {
                    bestDistance = distance;
                    bestMatch = j;
                }
            }
            pixelMap[i] = (byte) bestMatch;
        }
        for (int i = 0; i < data.length; i++) {
            data[i] = pixelMap[Byte.toUnsignedInt(data[i])];
        }
    }

    public static byte[] defaultTexturePalette() {
        return Arrays.copyOf(DEFAULT_TEXTURE_PALETTE, LEGACY_PALETTE_SIZE);
    }

    private static byte[] loadCompanionActPalette(Path artFolder, String textureName) {
        String actRelative = replaceTextureExtension(textureName, ".ACT");
        Path actPath = artFolder.resolve(stripRedundantFolderPrefix(actRelative, "ART")).normalize();
        if (!Files.isRegularFile(actPath)) {
            return DEFAULT_TEXTURE_PALETTE;
        }
        try {
            byte[] bytes = Files.readAllBytes(actPath);
            if (bytes.length >= LEGACY_PALETTE_SIZE) {
                return Arrays.copyOf(bytes, LEGACY_PALETTE_SIZE);
            }
        } catch (IOException ignored) {
        }
        return DEFAULT_TEXTURE_PALETTE;
    }

    private static String replaceTextureExtension(String textureName, String newExtensionWithDot) {
        if (textureName == null || textureName.isBlank()) {
            return newExtensionWithDot;
        }
        String n = textureName.replace('/', '\\').trim();
        int dot = n.lastIndexOf('.');
        if (dot < 0) {
            return n + newExtensionWithDot;
        }
        return n.substring(0, dot) + newExtensionWithDot;
    }

    private static String stripRedundantFolderPrefix(String name, String folderName) {
        if (name == null || name.isBlank()) {
            return "";
        }
        String normalized = name.replace('/', '\\').trim();
        String prefix = folderName.toUpperCase(Locale.ROOT) + "\\";
        String upper = normalized.toUpperCase(Locale.ROOT);
        while (upper.startsWith(prefix)) {
            normalized = normalized.substring(prefix.length());
            upper = normalized.toUpperCase(Locale.ROOT);
        }
        return normalized;
    }
}

