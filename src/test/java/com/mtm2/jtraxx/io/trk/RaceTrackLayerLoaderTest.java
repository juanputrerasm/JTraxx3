package com.mtm2.jtraxx.io.trk;

import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mtm2.jtraxx.domain.track.TrackDocument;
import com.mtm2.jtraxx.io.pod.PodArchiveGroup;
import com.mtm2.jtraxx.io.pod.PodArchiveReader;
import com.mtm2.jtraxx.io.pod.PodArchiveWriter;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class RaceTrackLayerLoaderTest {
    @Test
    void loadsTrkWithZeroSurfacesWithoutError(@TempDir Path temp) throws Exception {
        String trkText = """
                CRaceTrack.trackCount
                0
                """;
        Path pod = temp.resolve("track.pod");
        new PodArchiveWriter()
                .write(
                        pod,
                        "test",
                        List.of(new PodArchiveWriter.Blob("DATA\\MTEST.TRK", trkText.getBytes(java.nio.charset.StandardCharsets.ISO_8859_1))));

        TrackDocument document = new TrackDocument();
        PodArchiveGroup group = PodArchiveGroup.single(new PodArchiveReader().read(pod));
        RaceTrackLayerLoader.load(document, group, "MTEST.RAW");

        assertTrue(document.getRaceTrackSurfaces().isEmpty());
    }
}
