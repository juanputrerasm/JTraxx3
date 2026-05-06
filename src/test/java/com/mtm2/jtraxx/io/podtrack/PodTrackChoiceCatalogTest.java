package com.mtm2.jtraxx.io.podtrack;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.util.List;
import org.junit.jupiter.api.Test;

class PodTrackChoiceCatalogTest {
    @Test
    void findsEmbeddedTraxxMagic() {
        assertEquals(2, PodTrackChoiceCatalog.indexOfTraxxBinary("xxTRAXXV1".getBytes(StandardCharsets.ISO_8859_1)));
        assertEquals(2, PodTrackChoiceCatalog.indexOfTraxxBinary("xxTRAXXV2".getBytes(StandardCharsets.ISO_8859_1)));
        assertEquals(-1, PodTrackChoiceCatalog.indexOfTraxxBinary("xxTRAXXV3".getBytes(StandardCharsets.ISO_8859_1)));
    }

    @Test
    void decodesLegacyLinesAndTrimsCarriageReturns() {
        assertEquals(
                List.of("one", "two", ""),
                PodTrackChoiceCatalog.linesFromBytes("one\r\ntwo\r\n".getBytes(StandardCharsets.ISO_8859_1)));
    }

    @Test
    void detectsTunnelFlightLevelByTerrainSlot() {
        assertTrue(PodTrackChoiceCatalog.tvFamilyLvlTerrainSlotIsTunnel(bytes("intro\nterrain.tnl\nlevel.tnl\n")));
        assertFalse(PodTrackChoiceCatalog.tvFamilyLvlTerrainSlotIsTunnel(bytes("intro\nterrain.raw\nlevel.raw\n")));
        assertFalse(PodTrackChoiceCatalog.tvFamilyLvlTerrainSlotIsTunnel(bytes("intro\nterrain.tnl\n")));
    }

    private static byte[] bytes(String text) {
        return text.getBytes(StandardCharsets.ISO_8859_1);
    }
}
