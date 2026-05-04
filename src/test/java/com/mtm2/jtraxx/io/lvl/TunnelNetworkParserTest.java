package com.mtm2.jtraxx.io.lvl;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

import com.mtm2.jtraxx.domain.track.FlightTunnelLink;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

class TunnelNetworkParserTest {
    @Test
    void parsesDeclaredTunnelSegmentCornerLine() {
        StringBuilder data = new StringBuilder("1\n");
        data.append("1,2,3,4,5\n");
        for (int i = 0; i < 18; i++) {
            data.append("0\n");
        }

        FlightTunnelLink link =
                TunnelNetworkParser.parse("LEVELS\\A.LVL", "DATA\\A.TNL", data.toString().getBytes(StandardCharsets.ISO_8859_1));

        assertEquals("LEVELS\\A.LVL", link.getSourceLvlEntryName());
        assertEquals("DATA\\A.TNL", link.getTnlTitle());
        assertEquals(1, link.getDeclaredSegmentCount());
        assertEquals(1, link.getSegmentCornerLines().size());
        assertArrayEquals(new int[] {1, 2, 3, 4, 5}, link.getSegmentCornerLines().get(0));
    }
}
