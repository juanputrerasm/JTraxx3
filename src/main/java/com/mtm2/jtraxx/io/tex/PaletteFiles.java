package com.mtm2.jtraxx.io.tex;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Locale;

/** Palettes of 256 colours in files: Windows' {@code .PAL} and the games' {@code .ACT}. */
public final class PaletteFiles {
    private static final int COLOURS = 256;
    private static final byte[] PAL_HEADER = {
        'R', 'I', 'F', 'F', 0x14, 0x04, 0, 0, 'P', 'A', 'L', ' ', 'd', 'a', 't', 'a', 0x08, 0x04, 0, 0, 0, 3, 0, 1,
    };
    private static final int PAL_TAIL = 4;

    private PaletteFiles() {
    }

    /** @return 256 colours of 3 bytes */
    public static byte[] read(Path path) throws IOException {
        byte[] file = Files.readAllBytes(path);
        boolean pal = isPal(path);
        int start = pal ? PAL_HEADER.length : 0;
        int step = pal ? 4 : 3;
        if (file.length < start + step * COLOURS || pal && !startsAsPal(file)) {
            throw new IOException(path.getFileName() + " is not a palette of 256 colours.");
        }
        byte[] colours = new byte[3 * COLOURS];
        for (int i = 0; i < COLOURS; i++) {
            System.arraycopy(file, start + step * i, colours, 3 * i, 3);
        }
        return colours;
    }

    public static void write(Path path, byte[] colours) throws IOException {
        if (!isPal(path)) {
            Files.write(path, colours);
            return;
        }
        byte[] file = Arrays.copyOf(PAL_HEADER, PAL_HEADER.length + 4 * COLOURS + PAL_TAIL);
        for (int i = 0; i < COLOURS; i++) {
            System.arraycopy(colours, 3 * i, file, PAL_HEADER.length + 4 * i, 3);
        }
        Files.write(path, file);
    }

    private static boolean isPal(Path path) {
        return path.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".pal");
    }

    private static boolean startsAsPal(byte[] file) {
        return Arrays.equals(file, 0, 4, PAL_HEADER, 0, 4) && Arrays.equals(file, 8, 12, PAL_HEADER, 8, 12);
    }
}
