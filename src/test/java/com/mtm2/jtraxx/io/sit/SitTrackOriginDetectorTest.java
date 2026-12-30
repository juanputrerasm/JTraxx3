package com.mtm2.jtraxx.io.sit;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.mtm2.jtraxx.domain.track.TrackDocument.TrackOrigin;
import org.junit.jupiter.api.Test;

class SitTrackOriginDetectorTest {
    @Test
    void detectsEmbeddedTraxxMagicVersion() {
        assertEquals(TrackOrigin.MTM1, SitTrackOriginDetector.fromEmbeddedTraxxMagic("xxTRAXXV1".getBytes(), 2));
        assertEquals(TrackOrigin.MTM2, SitTrackOriginDetector.fromEmbeddedTraxxMagic("xxTRAXXV2".getBytes(), 2));
    }
}
