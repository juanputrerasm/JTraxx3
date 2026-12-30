package com.mtm2.jtraxx.io.podtrack;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mtm2.jtraxx.app.TrackFileService;
import com.mtm2.jtraxx.domain.track.AnimatedTexture;
import com.mtm2.jtraxx.domain.track.TrackBox;
import com.mtm2.jtraxx.domain.track.TrackDocument;
import com.mtm2.jtraxx.domain.track.TrackModel;
import com.mtm2.jtraxx.domain.track.TrackSound;
import com.mtm2.jtraxx.domain.track.TrackTexture;
import com.mtm2.jtraxx.io.pod.PodArchiveWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** The entries and text of a written POD, checked against {@code CTrackPOD::Save} (Traxx 1.5.12). */
class PodTrackExporterTest {
    private static TrackDocument newTrack(boolean mtm2) {
        TrackDocument track = new TrackFileService().createNewTrack(mtm2);
        track.setPrefix("MYTRACK8");
        return track;
    }

    private static List<PodArchiveWriter.Blob> write(TrackDocument track, Path art, List<String> problems) throws IOException {
        return PodTrackExporter.entries(track, art, problems);
    }

    private static List<PodArchiveWriter.Blob> write(TrackDocument track) throws IOException {
        List<String> problems = new ArrayList<>();
        List<PodArchiveWriter.Blob> entries = write(track, null, problems);
        assertEquals(List.of(), problems);
        return entries;
    }

    private static byte[] entry(List<PodArchiveWriter.Blob> entries, String name) {
        return entries.stream().filter(e -> e.name().equals(name)).findFirst().orElseThrow().data();
    }

    private static List<String> lines(List<PodArchiveWriter.Blob> entries, String name) {
        String text = new String(entry(entries, name), StandardCharsets.ISO_8859_1);
        assertTrue(text.endsWith("\r\n"));
        return List.of(text.substring(0, text.length() - 2).split("\r\n", -1));
    }

    private static List<String> after(List<String> lines, String heading, int count) {
        int at = lines.indexOf(heading);
        assertTrue(at >= 0, heading);
        return lines.subList(at + 1, at + 1 + count);
    }

    @Test
    void newMtm2TrackHasEveryEntryInOrder() throws IOException {
        List<String> names = write(newTrack(true)).stream().map(PodArchiveWriter.Blob::name).toList();
        String[] data = {".ANI", ".CL0", ".CL1", ".CL2", ".CLR", ".LTE", ".PUP", ".RA0", ".RA1", ".RA2", ".RA3", ".RA4", ".RA5", ".RAW", ".TEX", ".TTY", ".TXT"};
        List<String> expected = new ArrayList<>(List.of("ART\\MYTRACK8.ACT", "ART\\MYTRACK8.RAW"));
        Arrays.stream(data).map(extension -> "DATA\\MYTRACK8" + extension).forEach(expected::add);
        expected.addAll(List.of("DATA\\NULL", "DATA\\ZERO.RAW", "FOG\\MYTRACK8.MAP", "LEVELS\\MYTRACK8.LVL",
                "UI\\MYTRACKL.BMP", "UI\\MYTRACKS.BMP", "WORLD\\MYTRACK8.SIT"));
        assertEquals(expected, names);
    }

    @Test
    void mtm1AndMtm2Differ() throws IOException {
        TrackDocument mtm1 = newTrack(false);
        mtm1.setWaterLevel(20);
        List<PodArchiveWriter.Blob> one = write(mtm1);
        assertEquals(List.of("4", "mytrack8.txt"), lines(one, "LEVELS\\MYTRACK8.LVL").subList(0, 2));
        assertEquals(List.of("aliensky.raw", "earthsky.act"), lines(one, "LEVELS\\MYTRACK8.LVL").subList(10, 12));
        assertFalse(lines(one, "LEVELS\\MYTRACK8.LVL").contains("!waterHeight"));
        assertFalse(lines(one, "WORLD\\MYTRACK8.SIT").contains("!ambient sound,track length,weather mask"));
        assertEquals(7936, entry(one, "FOG\\MYTRACK8.MIX").length);
        assertEquals(4096, entry(one, "FOG\\MYTRACK8.LTE").length);

        TrackDocument mtm2 = newTrack(true);
        mtm2.setWaterLevel(20);
        List<PodArchiveWriter.Blob> two = write(mtm2);
        assertEquals("0", lines(two, "LEVELS\\MYTRACK8.LVL").get(0));
        assertEquals(List.of("80"), after(lines(two, "LEVELS\\MYTRACK8.LVL"), "!waterHeight", 1));
        assertEquals(List.of("14,5000.000000,65535"),
                after(lines(two, "WORLD\\MYTRACK8.SIT"), "!ambient sound,track length,weather mask", 1));
    }

    @Test
    void sitPutsEachKindOfObjectInItsSection() throws IOException {
        TrackDocument track = newTrack(true);
        for (int type : new int[] {0, 99, 98}) {
            TrackBox box = new TrackBox();
            box.setType(type);
            box.setPosition(new int[] {101, 203, 50});
            box.setzFraction((short) 16);
            box.setPhi(-0.001f);
            box.setMass(1500);
            box.setBvel(new float[] {1, 2, 3});
            box.setModelName("MODELS\\CAR.BIN");
            box.setCrushName("MODELS\\CARF.BIN");
            box.setCrushX(1);
            box.setCrushY(2);
            box.setCrushZ(-3);
            box.setSoundImpact("CRASH.WAV");
            track.getBoxes().add(box);
        }
        List<String> sit = lines(write(track), "WORLD\\MYTRACK8.SIT");
        String stars = "*********************************************";
        // x.125 is a tie: Visual C++ of the time rounded it up.
        assertEquals(List.of("1", stars, "ipos", "50.50,100.13,101.50", "theta,phi,psi", "0.00,-0.00,0.00", "length,width,height",
                "64.00,64.00,20.00", "mass", "1500.000000", "bvel", "1.00,3.00,2.00", "p,q,r", "0.00,0.00,0.00", "*** Boxes ***"),
                after(sit, "*** Ramps ***", 15));
        List<String> box = after(sit, "*** Boxes ***", 20);
        assertEquals(List.of("model", "CAR.BIN", "mass"), box.subList(6, 9));
        assertEquals(List.of("@sound effect entries", "CRASH.WAV", "NULL.WAV", "0,0"), after(sit, "priority", 5).subList(1, 5));
        assertEquals(List.of("1", stars, "ipos", "50.50,100.13,101.50", "ipos2", "51.50,97.13,103.50", "theta,phi,psi", "0.00,-0.00,0.00",
                "modelName", "CAR.BIN", "cabModelName", "CARF.BIN"), after(sit, "*** Top Crush ***", 12));
    }

    @Test
    void arenaIsAStadiumAndNotABackdrop() throws IOException {
        TrackDocument track = newTrack(true);
        TrackModel model = new TrackModel();
        model.setName("ARENA.BIN");
        model.setData(new byte[] {1});
        track.setBackdrop(model);
        List<String> sit = lines(write(track), "WORLD\\MYTRACK8.SIT");
        assertEquals(List.of("stadiumFlag,stadiumModelName", "0,none", "*** Backdrop ***", "backdropType,backdropCount", "0,1",
                "backdropModelName", "ARENA.BIN"), after(sit, "*** Stadium ***", 7));
        track.getArena().setArena(true);
        track.getArena().setX(120);
        List<PodArchiveWriter.Blob> entries = write(track);
        assertEquals(List.of("!stadiumFlag,x,z,sx,sz,stadiumModelName", "1,120,127,18,18,ARENA.BIN", "*** Backdrop ***",
                "backdropType,backdropCount", "0,0", "backdropModelName", ""),
                after(lines(entries, "WORLD\\MYTRACK8.SIT"), "*** Stadium ***", 7));
        assertEquals(1, entry(entries, "MODELS\\ARENA.BIN").length);
    }

    @Test
    void musicAndSounds() throws IOException {
        TrackDocument track = newTrack(true);
        TrackSound sound = new TrackSound();
        sound.setName("SOUND\\HUM.WAV");
        sound.setFlags(1);
        sound.setData(new byte[] {5});
        track.getSounds().add(sound);
        track.setMusicData("RIFF....".getBytes(StandardCharsets.US_ASCII));
        List<PodArchiveWriter.Blob> entries = write(track);
        List<String> names = entries.stream().map(PodArchiveWriter.Blob::name).filter(n -> n.startsWith("SOUND")).toList();
        assertEquals(List.of("SOUND\\HUM.KLP", "SOUND\\HUM.WAV", "SOUND\\MYTRACK8.KLP", "SOUND\\MYTRACK8.WAV"), names);
        assertEquals("mytrack8.wav", lines(entries, "LEVELS\\MYTRACK8.LVL").get(14));

        track.setMusicData("MUSIC\\VOODOO.wav\0".getBytes(StandardCharsets.US_ASCII));
        assertEquals("voodoo.wav", lines(write(track), "LEVELS\\MYTRACK8.LVL").get(14));
        track.setMusicData("M.K.".getBytes(StandardCharsets.US_ASCII));
        assertEquals(4, entry(write(track), "MUSIC\\MYTRACK8.MOD").length);
    }

    @Test
    void texturesComeFromTheArtFolder(@TempDir Path art) throws IOException {
        byte[] original = new byte[4096];
        Arrays.fill(original, (byte) 7);
        Files.write(art.resolve("grass.raw"), original);
        Files.write(art.resolve("GRASS.ACT"), new byte[768]);
        TrackDocument track = newTrack(true);
        for (String name : List.of("ART\\GRASS.RAW", "ART\\LOST.RAW")) {
            TrackTexture texture = new TrackTexture();
            texture.setName(name);
            texture.setWidth(64);
            texture.setHeight(64);
            texture.setType(4);
            texture.setDepth(2);
            texture.setData(new byte[4096]);
            track.getTextures().add(texture);
        }
        AnimatedTexture animation = new AnimatedTexture();
        animation.setPeriod(2);
        animation.getFrameTextureNames().addAll(List.of("ART\\GRASS.RAW", "ART\\LOST.RAW"));
        track.getAnimatedTextures().add(animation);

        List<String> problems = new ArrayList<>();
        List<PodArchiveWriter.Blob> entries = write(track, art, problems);
        assertArrayEquals(original, entry(entries, "ART\\GRASS.RAW"));
        assertArrayEquals(new byte[768], entry(entries, "ART\\GRASS.ACT"));
        // Its pixels were matched to the track's palette, so that is the palette it needs.
        assertArrayEquals(track.getPalette().getActData(), entry(entries, "ART\\LOST.ACT"));
        assertEquals(1, problems.size());
        assertEquals(List.of("2", "GRASS.RAW", "LOST.RAW"), lines(entries, "DATA\\MYTRACK8.TEX"));
        assertEquals(List.of("2", "GRASS.RAW,402", "LOST.RAW,402"), lines(entries, "DATA\\MYTRACK8.TTY"));
        assertEquals(List.of("1", "GRASS.RAW", "2,130", "GRASS.RAW", "LOST.RAW"), lines(entries, "DATA\\MYTRACK8.ANI"));
    }
}
