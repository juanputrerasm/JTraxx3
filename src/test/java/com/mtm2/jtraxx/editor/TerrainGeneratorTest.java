package com.mtm2.jtraxx.editor;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.mtm2.jtraxx.editor.TerrainGenerator.Settings;
import java.security.MessageDigest;
import java.util.HexFormat;
import org.junit.jupiter.api.Test;

/** The digests come from JSTraxx's generator, a separate port of the same C++. */
class TerrainGeneratorTest {
    private static String digest(Settings settings) throws Exception {
        byte[] terrain = new TerrainGenerator().generate(settings);
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(terrain)).substring(0, 16);
    }

    @Test
    void aSeedGivesTraxxsTerrain() throws Exception {
        assertEquals("98caea784a9a1de5", digest(Settings.DEFAULT));
        assertEquals("c6e59d682769c59a", digest(new Settings(false, 77, 120, 200, 90, 0)));
        assertEquals("e14ce569484694df", digest(new Settings(true, 5, 100, 50, 20, 40)));
        assertEquals("dee4f416b3b4d586", digest(new Settings(true, 200, 100, 10, 255, 0)));
    }
}
