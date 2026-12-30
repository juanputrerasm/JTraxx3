package com.mtm2.jtraxx.io.txx;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mtm2.jtraxx.domain.track.TrackDocument;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** The TXX layout, laid out by hand from {@code CTrackPOD::LoadBinary} and {@code SaveBinary} (Traxx 1.5.12). */
class TxxFormatTest {
    /** Builds a file independently of the writer under test. */
    private static final class Txx {
        final ByteArrayOutputStream out = new ByteArrayOutputStream();

        Txx ints(int... values) {
            for (int v : values) out.writeBytes(little(4).putInt(v).array());
            return this;
        }

        Txx floats(float... values) {
            for (float v : values) out.writeBytes(little(4).putFloat(v).array());
            return this;
        }

        Txx shorts(int... values) {
            for (int v : values) out.writeBytes(little(2).putShort((short) v).array());
            return this;
        }

        Txx raw(byte[] bytes) {
            out.writeBytes(bytes);
            return this;
        }

        /** {@code text} padded with NULs to {@code size}. */
        Txx field(String text, int size) {
            return raw(java.util.Arrays.copyOf(text.getBytes(StandardCharsets.ISO_8859_1), size));
        }

        Txx string(String text) {
            out.write(text.length() + 1);
            return field(text, text.length() + 1);
        }

        /** {@code count} cells of one value, run-length coded. */
        Txx runs(int count, int value) {
            for (; count > 0; count -= 255) {
                out.write(Math.min(count, 255));
                out.write(value);
            }
            out.write(0);
            return this;
        }

        private static ByteBuffer little(int size) {
            return ByteBuffer.allocate(size).order(ByteOrder.LITTLE_ENDIAN);
        }
    }

    private static byte[] palette() {
        byte[] palette = new byte[768];
        for (int i = 0; i < 738; i++) palette[i] = (byte) (i / 3);
        int[] system = {224, 224, 224, 160, 160, 164, 128, 128, 128, 255, 0, 0, 0, 255, 0, 255, 255, 0, 0, 0, 255, 255, 0, 255, 0, 255, 255, 255, 255, 255};
        for (int i = 0; i < 30; i++) palette[738 + i] = (byte) system[i];
        return palette;
    }

    /** A track that uses every record, as Traxx would save it; {@code version} 1 has no texture types. */
    private static byte[] track(int version, boolean arena, boolean mtm2) {
        Txx t = new Txx();
        t.field("TRAXXV" + version, 10);
        t.string("A comment").string("PREFIX").string("My Track").string("Santiago");
        t.ints(3, 17, mtm2 ? 1 : 0, 14, 0x1234);
        t.ints(3).raw(new byte[] {1, 2, 3}).ints(0).ints(2).raw(new byte[] {9, 8}).ints(0);
        t.string("OWN.ACT").raw(palette());
        t.ints(2);
        for (String name : List.of("GRASS.RAW", "ROCK.RAW")) {
            t.string(name);
            if (version > 1) t.ints(4, 7, 0);
        }
        t.ints(1).string("TREE.BIN");
        t.ints(2);
        for (int type : new int[] {0, 98}) {
            t.ints(100, 200, 300).floats(0.5f, 1, 1.5f).ints(64, 32, 16).floats(12, 1, 2, 3, 4, 5, 6);
            t.ints(type, 0x10001, 2, 5, 40, 3).field("HUM.WAV", 12).field("ABCDEFGH.WAV", 12).shorts(-3, 0).string("TREE.BIN");
            if (type == 98) t.string("FLAT.BIN").floats(7, 8, 9);
        }
        t.ints(1, 1, 2, 3, 4, 5, 6, 90, 16, 77, 78);
        t.ints(1).ints(0);
        t.shorts(0x8007).runs(65536, 100);
        t.runs(65536, 1).runs(65536, 0x20);
        for (int i = 0; i < 7; i++) t.runs(65536, 0xED);
        for (int i = 0; i < 9; i++) t.ints(8192, 8192, 100).floats(0, 1, 0).ints(i, 0, 0, 0, 0).string("TRUCK" + i);
        if (arena) {
            t.out.write(32);
            t.field("STADIUM.BIN", 24).shorts(19, 18, 126, 125);
        } else {
            t.string("HILLS.BIN");
        }
        // A palette of the track's own is number 16.
        byte[] fog = new byte[32768];
        fog[0] = (byte) (mtm2 ? 16 : 0);
        t.ints(3).raw(fog);
        t.ints(1).ints(10, 20, 1, 1).raw(new byte[] {(byte) 100, (byte) 200}).shorts(1, 2, 3, 0x1004, 5, 6);
        t.ints(1).string("SOUND\\HUM.WAV").ints(4, 1).raw(new byte[] {'R', 'I', 'F', 'F'});
        t.ints(1).ints(5, 2, 0, 1, 0, 0, 0, 0, 0, 0);
        t.ints(-1, -2, -3, 32768, 4, 5, 6, 64000);
        return t.out.toByteArray();
    }

    private static TrackDocument read(byte[] bytes) throws IOException {
        return new TxxTrackReader().readWithReport(bytes, "test.txx", null).document();
    }

    @Test
    void readsEveryFieldWhereTraxxPutsIt() throws IOException {
        TrackDocument track = read(track(2, true, true));
        assertEquals("A comment", track.getComment());
        assertEquals("My Track", track.getTrackName());
        assertEquals("Santiago", track.getLocaleName());
        assertEquals(TrackDocument.TrackOrigin.MTM2, track.getTrackOrigin());
        assertEquals(7, track.getTextures().get(1).getDepth());
        assertEquals("ABCDEFGH.WAV", track.getBoxes().get(1).getSoundImpact());
        assertEquals("FLAT.BIN", track.getBoxes().get(1).getCrushName());
        assertEquals("STADIUM.BIN", track.getBackdrop().getName());
        assertTrue(track.getArena().isArena());
        assertEquals(List.of(125, 126, 18, 19),
                List.of(track.getArena().getX(), track.getArena().getY(), track.getArena().getSx(), track.getArena().getSy()));
        assertEquals(List.of("GRASS.RAW", "ROCK.RAW"), track.getAnimatedTextures().get(0).getFrameTextureNames());
        assertEquals(TrackDocument.TrackOrigin.MTM1, read(track(2, false, false)).getTrackOrigin());
    }

    @Test
    void savesWhatTraxxSaves() throws IOException {
        for (boolean arena : new boolean[] {true, false}) {
            for (boolean mtm2 : new boolean[] {true, false}) {
                byte[] file = track(2, arena, mtm2);
                assertArrayEquals(file, new TxxTrackWriter().writeToBytes(read(file)));
            }
        }
    }

    @Test
    void noBackdropIsAnEmptyString() throws IOException {
        TrackDocument track = read(track(2, false, true));
        int withName = new TxxTrackWriter().writeToBytes(track).length;
        track.setBackdrop(null);
        byte[] file = new TxxTrackWriter().writeToBytes(track);
        assertEquals(withName - "HILLS.BIN".length(), file.length);
        assertEquals(1, read(file).getGroundBoxes().size());
    }

    @Test
    void upgradesVersion1() throws IOException {
        TrackDocument track = read(track(1, false, true));
        assertEquals("ROCK.RAW", track.getTextures().get(1).getName());
        assertEquals(64000, track.getSunIntensity());
        TrackDocument again = read(new TxxTrackWriter().writeToBytes(track));
        assertEquals("My Track", again.getTrackName());
        assertEquals("HILLS.BIN", again.getBackdrop().getName());
    }

    @Test
    void opensOldJTraxxFilesWithTheOption() throws IOException {
        System.setProperty(TxxTrackReader.SWAPPED_STRINGS_PROPERTY, "true");
        try {
            TrackDocument track = read(track(2, false, true));
            assertEquals("A comment", track.getTrackName());
            assertEquals("My Track", track.getComment());
        } finally {
            System.clearProperty(TxxTrackReader.SWAPPED_STRINGS_PROPERTY);
        }
    }

    @Test
    void cutsNamesToTraxxsBuffers() throws IOException {
        TrackDocument track = read(track(2, true, true));
        track.setTrackName("N".repeat(60));
        track.setPrefix("LONGPREFIX");
        track.getBackdrop().setName("B".repeat(40));
        TrackDocument again = read(new TxxTrackWriter().writeToBytes(track));
        assertEquals("N".repeat(31), again.getTrackName());
        assertEquals("LONGPREF", again.getPrefix());
        assertEquals("B".repeat(23), again.getBackdrop().getName());
        assertEquals(125, again.getArena().getX());
    }

    @Test
    void dropsSoundsNoObjectUses() throws IOException {
        TrackDocument track = read(track(2, true, true));
        track.getBoxes().forEach(box -> box.setSoundContinuous("NULL.WAV"));
        assertTrue(read(new TxxTrackWriter().writeToBytes(track)).getSounds().isEmpty());
        assertEquals(1, track.getSounds().size(), "the open document keeps it");
    }

    @Test
    void aFailedSaveLeavesTheOldFile(@TempDir Path folder) throws IOException {
        Path file = folder.resolve("track.txx");
        TrackDocument track = read(track(2, true, true));
        new TxxTrackWriter().write(track, file);
        new TxxTrackWriter().write(track, file);
        try (Stream<Path> files = Files.list(folder)) {
            assertEquals(List.of(file), files.toList());
        }
        assertArrayEquals(track(2, true, true), Files.readAllBytes(file));
    }

    /**
     * Files in {@code -Djtraxx.txx.samples=<folder>} (V2 tracks written by JSTraxx or Traxx itself) must save back
     * unchanged.
     */
    @Test
    void samplesRoundTrip() throws IOException {
        String samples = System.getProperty("jtraxx.txx.samples");
        Assumptions.assumeTrue(samples != null);
        try (Stream<Path> files = Files.list(Path.of(samples))) {
            List<Path> list = files.sorted().toList();
            assertFalse(list.isEmpty());
            for (Path file : list) {
                byte[] bytes = Files.readAllBytes(file);
                byte[] saved = new TxxTrackWriter().writeToBytes(read(bytes));
                int at = java.util.Arrays.mismatch(bytes, saved);
                assertEquals(-1, at, file.getFileName() + ": " + bytes.length + " bytes became " + saved.length + ", first difference at " + at);
            }
            System.out.println(list.size() + " TXX samples saved back unchanged");
        }
    }
}
