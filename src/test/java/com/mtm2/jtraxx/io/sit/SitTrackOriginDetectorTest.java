package com.mtm2.jtraxx.io.sit;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.mtm2.jtraxx.domain.track.TrackDocument.TrackOrigin;
import java.util.List;
import org.junit.jupiter.api.Test;

class SitTrackOriginDetectorTest {
    @Test
    void detectsMtm2AmbientWeatherBlock() {
        assertEquals(
                TrackOrigin.MTM2,
                SitTrackOriginDetector.fromSitLines(List.of("header", "!ambient sound,track length,weather mask")));
    }

    @Test
    void detectsCprSpecificFieldsBeforeMtmFallback() {
        assertEquals(TrackOrigin.CPR, SitTrackOriginDetector.fromSitLines(List.of("vehicleFile = truck")));
    }

    @Test
    void detectsEmbeddedTraxxMagicVersion() {
        assertEquals(TrackOrigin.MTM1, SitTrackOriginDetector.fromEmbeddedTraxxMagic("xxTRAXXV1".getBytes(), 2));
        assertEquals(TrackOrigin.MTM2, SitTrackOriginDetector.fromEmbeddedTraxxMagic("xxTRAXXV2".getBytes(), 2));
    }
}
