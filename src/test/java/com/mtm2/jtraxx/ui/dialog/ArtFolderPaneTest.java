package com.mtm2.jtraxx.ui.dialog;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.mtm2.jtraxx.io.tex.TextureFiles;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ArtFolderPaneTest {
    @TempDir
    private Path folder;

    private List<String> find(String filter) throws IOException {
        return ArtFolderPane.find(folder, filter).stream().map(path -> path.getFileName().toString()).toList();
    }

    @Test
    void onlyTexturesAreListedAndTheFilterIsAStartOrAPattern() throws IOException {
        Files.write(folder.resolve("road1.raw"), new byte[4096]);
        Files.write(folder.resolve("OLDROAD.RAW"), new byte[65536]);
        Files.write(folder.resolve("road2.raw"), new byte[100]);
        Files.write(folder.resolve("road1.act"), new byte[768]);
        assertEquals(List.of("OLDROAD.RAW", "road1.raw"), find(""));
        assertEquals(List.of("road1.raw"), find("road"));
        assertEquals(List.of("OLDROAD.RAW", "road1.raw"), find("*road*"));
        assertEquals(List.of("road1.raw"), find("roa?1*"));
        assertEquals(List.of(), find("(x"));
    }

    @Test
    void newTexturesNeverReplaceFiles() throws IOException {
        byte[] pixels = new byte[4096];
        pixels[5] = 9;
        Path raw = TextureFiles.create(folder, "new", pixels, new byte[768]);
        assertArrayEquals(pixels, Files.readAllBytes(raw));
        assertThrows(IOException.class, () -> TextureFiles.create(folder, "NEW", new byte[4096], new byte[768]));
        assertArrayEquals(pixels, Files.readAllBytes(raw));
        // An .ACT alone is somebody's too.
        Files.write(folder.resolve("lone.act"), new byte[] {1});
        assertThrows(IOException.class, () -> TextureFiles.create(folder, "lone", pixels, new byte[768]));
        assertFalse(Files.exists(folder.resolve("lone.raw")));
    }

    @Test
    void namesFitTheGames() {
        assertEquals("ROAD", TextureNames.title(" road.raw "));
        assertNull(TextureNames.problem("ROAD_1-A", 8));
        assertNotNull(TextureNames.problem("", 8));
        assertNotNull(TextureNames.problem("LONGNAME1", 8));
        assertNotNull(TextureNames.problem("MY ROAD", 8));
        assertNotNull(TextureNames.problem("..\\X", 8));
    }
}
