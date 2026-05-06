package com.mtm2.jtraxx.io.def;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import com.mtm2.jtraxx.app.LoadProgressListener;
import com.mtm2.jtraxx.domain.track.TrackDocument;
import com.mtm2.jtraxx.domain.track.TrackDocument.TrackOrigin;
import com.mtm2.jtraxx.io.bin.TrackModelBinDecoder;
import com.mtm2.jtraxx.io.pod.PodArchiveGroup;
import com.mtm2.jtraxx.io.pod.PodArchiveReader;
import com.mtm2.jtraxx.io.pod.PodArchiveWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class TvDefLoaderTest {

    @Test
    void terminalVelocity_defWorldCoords_wrapToroidallyInsteadOfClamp() {
        TrackDocument document = new TrackDocument();
        document.getTerrain().setGridSize(256);
        document.setTrackOrigin(TrackOrigin.TERMINAL_VELOCITY);
        int extent = document.trackWorldExtent();
        int oneCell = 1 << 20;
        int[] negOne = TvDefLoader.tvFamilyDefWorldToLegacyTriplet(document, -oneCell, 0, 0);
        assertEquals(Math.floorMod(255 * 64 + 32, extent), negOne[0]);
        assertEquals(32, negOne[1]);
        int[] wrapGrid = TvDefLoader.tvFamilyDefWorldToLegacyTriplet(document, 256 << 20, 0, 0);
        assertEquals(32, wrapGrid[0]);
        assertEquals(32, wrapGrid[1]);
    }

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

    @Test
    void hellbender_mceilgun_sample_matchesExplicitWorldOrigin() {
        TrackDocument document = new TrackDocument();
        document.getTerrain().setGridSize(256);
        document.setTrackOrigin(TrackOrigin.HELLBENDER);
        // MCEILGUN: terrain flip, toroidal cell wrap, full-grid gameplay remap.
        document.setHellbenderWorldBounds(-437.4, -241.138671875, 2000.0, 2000.0);
        int[] p = TvDefLoader.tvFamilyDefWorldToLegacyTriplet(document, -23838640, 0, -2360560);
        assertEquals(640, p[0]);
        assertEquals(1664, p[1]);
        assertEquals(0, p[2]);
    }

    @Test
    void hellbender_defCoords_16_16_plusZeroOrigin_twoTerrainSteps() {
        TrackDocument document = new TrackDocument();
        document.getTerrain().setGridSize(256);
        document.setTrackOrigin(TrackOrigin.HELLBENDER);
        double span = (256 - 1) * HellbenderFlightTerrainDefMapper.GROUND_XZ_SCALE;
        document.setHellbenderWorldBounds(0.0, 0.0, span, span);
        // cellIdx 2 → terrain editor 16192 → full-grid flip → 128.
        int[] p = TvDefLoader.tvFamilyDefWorldToLegacyTriplet(document, 1048576, 32768, 1048576);
        assertEquals(128, p[0]);
        assertEquals(128, p[1]);
        assertEquals(1, p[2]); // 32768 >> 15
    }

    @Test
    void retailHellbenderFloat_defLoads292Placements() throws Exception {
        Path gamePod = Path.of("D:\\juegos\\Hellbender\\system\\game.pod");
        assumeTrue(Files.isRegularFile(gamePod), "Install Hellbender game.pod to run this integration check.");

        TrackDocument document = new TrackDocument();
        document.setTrackOrigin(TrackOrigin.HELLBENDER);
        PodArchiveGroup group = PodArchiveGroup.single(new PodArchiveReader().read(gamePod));
        TvDefLoader.loadObjects(document, group, "FLOAT.DEF", new TrackModelBinDecoder(), LoadProgressListener.NONE);

        assertEquals(293, document.getBoxes().size());
    }
}
