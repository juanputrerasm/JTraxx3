package com.mtm2.jtraxx.io.def;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.mtm2.jtraxx.app.LoadProgressListener;
import com.mtm2.jtraxx.domain.track.TrackDocument;
import com.mtm2.jtraxx.domain.track.TrackDocument.TrackOrigin;
import com.mtm2.jtraxx.io.bin.TrackModelBinDecoder;
import com.mtm2.jtraxx.io.pod.PodArchiveGroup;
import com.mtm2.jtraxx.io.pod.PodArchiveReader;
import com.mtm2.jtraxx.io.pod.PodArchiveWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class TvDefLoaderTest {

    @Test
    void hellbenderStyle_txtCollisionProxy_parsesDefinitionsAndPlacements(@TempDir Path temp) throws Exception {
        byte[] defBytes =
                """
                3
                0,0,0,0,0,0,a.bin,cube.bin
                gap
                0,0,0,0,0,0,sprite.txt,cube.bin
                gap
                0,0,0,0,0,0,z.bin,cube.bin
                gap
                2
                0,4096,1048576,32768,1048576,0,0,0
                2,4096,2097152,32768,2097152,0,0,0
                """
                        .getBytes(StandardCharsets.ISO_8859_1);

        Path pod = temp.resolve("hb.pod");
        new PodArchiveWriter()
                .write(
                        pod,
                        "test",
                        List.of(new PodArchiveWriter.Blob("DATA\\TEST.DEF", defBytes)));

        TrackDocument document = new TrackDocument();
        document.setTrackOrigin(TrackOrigin.HELLBENDER);
        PodArchiveGroup group = PodArchiveGroup.single(new PodArchiveReader().read(pod));
        TvDefLoader.loadObjects(document, group, "TEST.DEF", new TrackModelBinDecoder(), LoadProgressListener.NONE);

        assertEquals(2, document.getBoxes().size());
        assertEquals("A.BIN", document.getBoxes().get(0).getModelName());
        assertEquals("Z.BIN", document.getBoxes().get(1).getModelName());
    }
}
