package com.mtm2.jtraxx.io.txx;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mtm2.jtraxx.app.TrackLoadPolicy;
import com.mtm2.jtraxx.app.TrackLoadResult;
import com.mtm2.jtraxx.domain.track.TrackDocument;
import com.mtm2.jtraxx.domain.track.TrackTerrain;
import com.mtm2.jtraxx.domain.track.TrackTexture;
import org.junit.jupiter.api.Test;

class TxxRoundTripTest {
    @Test
    void writesAndReadsMinimalSyntheticTrack() throws Exception {
        TrackDocument source = new TrackDocument();
        source.setTrackName("Round Trip");
        source.setPrefix("ROUND");
        source.setLocaleName("Testville");
        source.setWaterLevel(17);
        source.getPalette().setName("TEST.ACT");
        source.getPalette().setActData(new byte[256 * 3]);
        source.getTerrain().setRawData(new byte[256 * 256]);
        TrackTerrain.applyBlobInference(source.getTerrain(), null, null);
        TrackTexture tex = new TrackTexture();
        tex.setName("GRASS.RAW");
        tex.setWidth(64);
        tex.setHeight(64);
        tex.setData(new byte[64 * 64]);
        source.getTextures().add(tex);

        byte[] payload = new TxxTrackWriter().writeToBytes(source);
        TrackLoadResult result = new TxxTrackReader().readWithReport(payload, "round.txx", null);
        TrackDocument read = result.document();

        assertEquals("Round Trip", read.getTrackName());
        assertEquals("ROUND", read.getPrefix());
        assertEquals("Testville", read.getLocaleName());
        assertEquals(17, read.getWaterLevel());
        assertEquals(256, read.getTerrain().getGridSize());
        assertEquals(1, read.getTextures().size());
        assertEquals("GRASS.RAW", read.getTextures().get(0).getName());
        assertEquals(TrackLoadPolicy.SourceKind.TXX, result.loadPolicy().sourceKind());
        assertTrue(result.loadPolicy().isEditable());
        assertTrue(result.loadPolicy().canSaveTxx());
        assertTrue(result.loadPolicy().canWritePod());
    }
}
