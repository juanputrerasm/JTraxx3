package com.mtm2.jtraxx.domain.track;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.mtm2.jtraxx.app.TrackFileService;
import java.util.List;
import org.junit.jupiter.api.Test;

class TrackIntegrityTest {
    @Test
    void listsWhatANewTrackLacks() {
        assertEquals(List.of(
                "Track name not specified.",
                "Music MOD/WAV not specified.",
                "Backdrop model not specified.",
                "Main course segments not specified.",
                "Extended courses not specified.",
                "Checkpoints not specified."), TrackIntegrity.check(new TrackFileService().createNewTrack(true)));
    }

    @Test
    void acceptsACompleteTrackAndNamesBadArt() {
        TrackDocument track = new TrackFileService().createNewTrack(true);
        track.setTrackName("Mine");
        track.setMusicData(new byte[] {1});
        track.setBackdrop(new TrackModel());
        track.getPrimaryCourse().getSegments().add(new TrackCourseSegment());
        track.getExtendedCourses().addAll(List.of(new TrackCourse(), new TrackCourse()));
        TrackBox checkpoint = new TrackBox();
        checkpoint.setType(6);
        track.getBoxes().add(checkpoint);
        assertEquals(List.of(), TrackIntegrity.check(track));

        TrackTexture lost = new TrackTexture();
        lost.setName("ART\\LOST.RAW");
        track.getTextures().add(lost);
        TrackModel model = new TrackModel();
        model.setName("MODELS\\SIGN.BIN");
        model.getAnimatedTextureNames().add("sign2.raw");
        track.getModels().add(model);
        assertEquals(List.of("Bad texture ART\\LOST.RAW", "Missing model texture SIGN2.RAW (MODELS\\SIGN.BIN)"), TrackIntegrity.check(track));
    }
}
