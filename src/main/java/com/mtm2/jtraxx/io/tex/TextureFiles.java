package com.mtm2.jtraxx.io.tex;

import com.mtm2.jtraxx.domain.track.TexturePaletteRemapper;
import com.mtm2.jtraxx.domain.track.TrackDocument;
import com.mtm2.jtraxx.domain.track.TrackTexture;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Locale;
import java.util.stream.Stream;

/** Textures from loose {@code .RAW} files with an {@code .ACT} beside them. */
public final class TextureFiles {
    private TextureFiles() {
    }

    /** Reads a texture in the colours of the track. */
    public static TrackTexture read(TrackDocument document, Path raw) throws IOException {
        String file = raw.getFileName().toString();
        int dot = file.lastIndexOf('.');
        Path palette = find(raw.toAbsolutePath().getParent(), (dot < 0 ? file : file.substring(0, dot)) + ".ACT");
        TrackTexture texture = new TrackTexture();
        texture.setName(file.toUpperCase(Locale.ROOT));
        // The grip depth of a new texture in Traxx.
        texture.setDepth(1);
        TexturePaletteRemapper.setPicture(
                document, texture, Files.readAllBytes(raw), palette == null ? null : Files.readAllBytes(palette));
        return texture;
    }

    /** Whether a folder already has a texture of this name, given without extension. */
    public static boolean exists(Path folder, String title) {
        return find(folder, title + ".RAW") != null || find(folder, title + ".ACT") != null;
    }

    /**
     * Makes a new texture: its {@code .ACT} and its {@code .RAW}. Files that are there already are never replaced.
     *
     * @return the {@code .RAW}
     */
    public static Path create(Path folder, String title, byte[] pixels, byte[] palette) throws IOException {
        if (exists(folder, title)) {
            throw new IOException("\"" + title + "\" already exists.");
        }
        Path act = folder.resolve(title + ".act");
        Path raw = folder.resolve(title + ".raw");
        Files.write(act, palette, StandardOpenOption.CREATE_NEW);
        try {
            Files.write(raw, pixels, StandardOpenOption.CREATE_NEW);
        } catch (IOException e) {
            Files.deleteIfExists(act);
            throw e;
        }
        return raw;
    }

    /** The file with this name in a folder, whatever the case of its letters; null when there is none. */
    public static Path find(Path folder, String name) {
        if (folder == null || !Files.isDirectory(folder)) {
            return null;
        }
        try (Stream<Path> files = Files.list(folder)) {
            return files.filter(file -> file.getFileName().toString().equalsIgnoreCase(name)).findFirst().orElse(null);
        } catch (IOException e) {
            return null;
        }
    }
}
