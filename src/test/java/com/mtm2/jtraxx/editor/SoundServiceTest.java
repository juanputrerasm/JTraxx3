package com.mtm2.jtraxx.editor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

import com.mtm2.jtraxx.app.TrackFileService;
import com.mtm2.jtraxx.domain.track.TrackBox;
import com.mtm2.jtraxx.domain.track.TrackDocument;
import org.junit.jupiter.api.Test;

class SoundServiceTest {
    private final TrackDocument document = new TrackFileService().createNewTrack(true);
    private final TrackBox box = new TrackBox();

    @Test
    void aSoundOfTheGameNeedsNoFile() {
        assertNull(SoundService.assign(document, box, false, "airhorn", new byte[4]));
        assertEquals("AIRHORN.WAV", box.getSoundImpact());
        assertEquals(0, document.getSounds().size());
        SoundService.assign(document, box, false, "", null);
        assertEquals("NULL.WAV", box.getSoundImpact());
    }

    @Test
    void aSoundOfTheTracksOwnPlaysOneWayOnly() {
        assertNull(SoundService.assign(document, box, true, "MyLongSoundName.wav", new byte[] {1, 2}));
        assertEquals("MYLONGSO.WAV", box.getSoundContinuous());
        assertEquals("SOUND\\MYLONGSO.WAV", document.getSounds().get(0).getName());
        assertEquals(1, document.getSounds().get(0).getFlags());
        assertNotNull(SoundService.assign(document, box, false, "MYLONGSO", null));
        assertEquals("NULL.WAV", box.getSoundImpact());
        assertEquals(1, document.getSounds().size());
    }
}
