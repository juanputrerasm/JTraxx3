package com.mtm2.jtraxx.io.txp;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class TexturePatternFileCodecTest {
    @Test
    void roundTripsSinglePattern(@TempDir Path temp) throws Exception {
        TexturePatternFile original = new TexturePatternFile();
        TexturePattern pattern = new TexturePattern();
        pattern.setName("Demo");
        pattern.setWidth(2);
        pattern.setHeight(2);
        pattern.setEncodedCells(new int[] { 0x0102, 0x0304, 0x0506, 0x0708 });
        original.getPatterns().add(pattern);

        Path path = temp.resolve("synth.txp");
        new TexturePatternFileCodec().write(original, path);
        TexturePatternFile read = new TexturePatternFileCodec().read(path);

        assertEquals(1, read.getPatterns().size());
        TexturePattern p = read.getPatterns().get(0);
        assertEquals("Demo", p.getName());
        assertEquals(2, p.getWidth());
        assertEquals(2, p.getHeight());
        assertEquals(0x0102, p.getEncodedCells()[0]);
        assertEquals(0x0708, p.getEncodedCells()[3]);
        assertEquals("TXPH1", new String(Files.readAllBytes(path), 0, 5, java.nio.charset.StandardCharsets.US_ASCII));
    }
}
