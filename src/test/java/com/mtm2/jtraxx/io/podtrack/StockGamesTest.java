package com.mtm2.jtraxx.io.podtrack;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import com.mtm2.jtraxx.app.TrackDocumentLoader;
import com.mtm2.jtraxx.app.TrackLoadResult;
import com.mtm2.jtraxx.domain.track.TrackDocument;
import com.mtm2.jtraxx.domain.track.TrackDocument.TrackOrigin;
import com.mtm2.jtraxx.io.pod.PodArchive;
import com.mtm2.jtraxx.io.pod.PodArchiveReader;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Loads tracks of the games in {@code ~/games}, or the folder {@code -Djtraxx.games} names. Skipped without them. */
class StockGamesTest {
    private static final Path GAMES = Path.of(System.getProperty("jtraxx.games", System.getProperty("user.home") + "/games"));

    private static TrackDocument load(String file, int track) throws IOException {
        Path path = GAMES.resolve(file);
        assumeTrue(Files.isRegularFile(path), "no " + path);
        TrackLoadResult result = new TrackDocumentLoader().loadWithReport(path, track);
        assertEquals(List.of(), result.warnings());
        return result.document();
    }

    /** Traxx 1.5.12 wrote this POD. Written again it has the same files, but for four models and their textures that nothing uses. Models come in another order. */
    @Test
    void aTraxxPodIsWrittenBackAsItWas(@TempDir Path folder) throws IOException {
        TrackDocument track = load("mtm2/Zo0NKitchen2.pod", 0);
        Path out = folder.resolve("out.pod");
        assertEquals(List.of(), new PodTrackExporter().write(track, out));
        PodArchive before = new PodArchiveReader().read(GAMES.resolve("mtm2/Zo0NKitchen2.pod"));
        PodArchive after = new PodArchiveReader().read(out);
        assertEquals(before.getComment(), after.getComment());
        List<String> missing = new ArrayList<>(before.getEntries().stream().map(PodArchive.Entry::name).toList());
        after.getEntries().forEach(entry -> assertTrue(missing.remove(entry.name()), entry.name()));
        assertEquals(18, missing.size());
        assertTrue(missing.stream().allMatch(name -> name.matches("(ART|MODELS)\\\\.*")), missing.toString());
        for (PodArchive.Entry entry : after.getEntries()) {
            PodArchive.Entry old = before.getEntries().stream().filter(e -> e.name().equals(entry.name())).findFirst().orElseThrow();
            assertArrayEquals(before.getEntryBytes(old), after.getEntryBytes(entry), entry.name());
        }
    }

    @Test
    void mtm1() throws IOException {
        TrackDocument track = load("mtm1/GAME.POD", 0);
        assertEquals(TrackOrigin.MTM1, track.getTrackOrigin());
        assertEquals(464, track.getBoxes().size());
        assertEquals(170, track.getTextures().size());
    }

    @Test
    void cartRoadLiesOnTheGround() throws IOException {
        TrackDocument track = load("cpr/LAGUNA.POD", 0);
        assertEquals(TrackOrigin.CPR, track.getTrackOrigin());
        assertEquals(33, track.getRaceTrackTextures().size() > 0 ? track.getTextures().size() : 0);
        for (int i : new int[] {40, 300}) {
            double[] feet = track.getRaceTrackSurfaces().get(i).anchor();
            int cell = Math.floorMod((int) (feet[0] / 32), 256) + 256 * Math.floorMod((int) (feet[2] / 32), 256);
            assertEquals(feet[1] / 2, track.getTerrain().sampleHeight(cell), 3);
        }
    }

    @Test
    void terminalVelocityLandAndTunnel() throws IOException {
        TrackDocument land = load("tv/CDROM.POD", 45);
        assertEquals(TrackOrigin.TERMINAL_VELOCITY, land.getTrackOrigin());
        assertEquals(374, land.getBoxes().size());
        assertNotNull(land.getSkyTexture());
        TrackDocument tunnel = load("tv/CDROM.POD", 0);
        assertFalse(tunnel.getTunnel().segments().isEmpty());
        assertEquals(8, tunnel.getBoxes().size());
    }

    @Test
    void hellbenderWithItsCavern() throws IOException {
        TrackDocument track = load("hb/system/GAME.POD", 5);
        assertEquals(TrackOrigin.HELLBENDER, track.getTrackOrigin());
        assertNotNull(track.getCavern());
        assertTrue(track.getBoxes().stream().anyMatch(box -> box.isHellbenderUndergroundHidden()));
        assertEquals(19, track.getAnimatedTextures().size());
    }
}
