package com.mtm2.jtraxx.io.podtrack;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import com.mtm2.jtraxx.domain.track.TrackDocument.TrackOrigin;
import com.mtm2.jtraxx.io.pod.PodArchiveReader;
import com.mtm2.jtraxx.io.pod.PodArchiveWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class TvFamilyPodOriginDetectorTest {

    @Test
    void tvLikePodWithoutHbSignals_yieldsTerminalVelocity(@TempDir Path temp) throws Exception {
        Path pod = temp.resolve("a.pod");
        new PodArchiveWriter()
                .write(
                        pod,
                        "TV 1.2 CD-ROM",
                        List.of(new PodArchiveWriter.Blob("X.LVL", minimalLvlBytes())));
        var archive = new PodArchiveReader().read(pod);
        assertEquals(TrackOrigin.TERMINAL_VELOCITY, TvFamilyPodOriginDetector.fromPodArchive(archive));
    }

    @Test
    void lvlWithNewGroundAdditions_yieldsHellbender(@TempDir Path temp) throws Exception {
        byte[] lvl =
                (";\n".repeat(25) + "!New ground additions\nnull\nnull\n").getBytes(StandardCharsets.ISO_8859_1);
        Path pod = temp.resolve("b.pod");
        new PodArchiveWriter()
                .write(
                        pod,
                        "Fury3 Rel 26",
                        List.of(new PodArchiveWriter.Blob("DATA\\M.LVL", lvl)));
        var archive = new PodArchiveReader().read(pod);
        assertEquals(TrackOrigin.HELLBENDER, TvFamilyPodOriginDetector.fromPodArchive(archive));
    }

    @Test
    void gltEntry_yieldsHellbender(@TempDir Path temp) throws Exception {
        Path pod = temp.resolve("c.pod");
        new PodArchiveWriter()
                .write(
                        pod,
                        "no comment",
                        List.of(
                                new PodArchiveWriter.Blob("TERRAIN.RAW", new byte[] { 1 }),
                                new PodArchiveWriter.Blob("TERRAIN.GLT", new byte[] { 2 })));
        var archive = new PodArchiveReader().read(pod);
        assertEquals(TrackOrigin.HELLBENDER, TvFamilyPodOriginDetector.fromPodArchive(archive));
    }

    @Test
    void ra0Ra1Cl0Triplet_yieldsHellbender(@TempDir Path temp) throws Exception {
        Path pod = temp.resolve("d.pod");
        new PodArchiveWriter()
                .write(
                        pod,
                        "no comment",
                        List.of(
                                new PodArchiveWriter.Blob("TERRAIN.RA0", new byte[256]),
                                new PodArchiveWriter.Blob("TERRAIN.RA1", new byte[256]),
                                new PodArchiveWriter.Blob("TERRAIN.CL0", new byte[256 * 12])));
        var archive = new PodArchiveReader().read(pod);
        assertEquals(TrackOrigin.HELLBENDER, TvFamilyPodOriginDetector.fromPodArchive(archive));
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "D:\\juegos\\TV\\cdrom.pod",
                "D:\\juegos\\FURY3\\SYSTEM\\fury3.pod",
                "D:\\juegos\\Hellbender\\system\\game.pod"
            })
    void retailPods_matchObservedOrigins(String absolutePath) throws Exception {
        Path p = Path.of(absolutePath);
        assumeTrue(Files.isRegularFile(p), "Optional local retail POD not present: " + absolutePath);
        var archive = new PodArchiveReader().read(p);
        TrackOrigin origin = TvFamilyPodOriginDetector.fromPodArchive(archive);
        if (absolutePath.toLowerCase().contains("hellbender")) {
            assertEquals(TrackOrigin.HELLBENDER, origin);
        } else {
            assertEquals(TrackOrigin.TERMINAL_VELOCITY, origin);
        }
    }

    private static byte[] minimalLvlBytes() {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 22; i++) {
            sb.append("line").append(i).append('\n');
        }
        return sb.toString().getBytes(StandardCharsets.ISO_8859_1);
    }
}
