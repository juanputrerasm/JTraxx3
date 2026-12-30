package com.mtm2.jtraxx.io.podtrack;

import com.mtm2.jtraxx.domain.track.TrackDocument;
import com.mtm2.jtraxx.domain.track.TrackGroundBox;
import com.mtm2.jtraxx.domain.track.TrackModel;
import com.mtm2.jtraxx.domain.track.TrackSound;
import com.mtm2.jtraxx.domain.track.TextureSource;
import com.mtm2.jtraxx.domain.track.TrackTexture;
import com.mtm2.jtraxx.io.pod.PodArchiveWriter;
import com.mtm2.jtraxx.io.stock.StockAssets;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;

/**
 * Writes a track as a POD that MTM1 or MTM2 loads: the entries {@code CTrackPOD::Save} of Traxx 1.5.12 writes, in its
 * order.
 */
public final class PodTrackExporter {
    private static final int CELLS = 256 * 256;
    private static final int SOUND_CONTINUOUS = 0x00000001;
    private static final byte[] LOOP_WHOLE_SOUND = "1 0 0\r\n".getBytes(StandardCharsets.US_ASCII);

    private final PodArchiveWriter archiveWriter = new PodArchiveWriter();

    /** Writes {@code track} with the textures it holds. Returns what is wrong with the result, if anything. */
    public List<String> write(TrackDocument track, Path podPath) throws IOException {
        return write(track, podPath, null);
    }

    /**
     * Writes {@code track}, taking each texture and its palette from {@code artFolder} when it is there: the ones in
     * memory have had their colours matched to the track's palette.
     */
    public List<String> write(TrackDocument track, Path podPath, Path artFolder) throws IOException {
        List<String> problems = new ArrayList<>();
        List<PodArchiveWriter.Blob> entries = entries(track, artFolder, problems);
        archiveWriter.write(podPath, track.getComment(), entries);
        return problems;
    }

    static List<PodArchiveWriter.Blob> entries(TrackDocument track, Path artFolder, List<String> problems) throws IOException {
        return new Entries(track, artFolder, problems).build();
    }

    private static final class Entries {
        private final TrackDocument track;
        private final Path artFolder;
        private final List<String> problems;
        private final String prefix;
        private final byte[] palette;
        private final List<PodArchiveWriter.Blob> list = new ArrayList<>();

        Entries(TrackDocument track, Path artFolder, List<String> problems) {
            this.track = track;
            this.artFolder = artFolder != null && Files.isDirectory(artFolder) ? artFolder : null;
            this.problems = problems;
            this.prefix = track.getPrefix();
            byte[] own = track.getPalette().getActData();
            this.palette = own != null ? Arrays.copyOf(own, 768) : StockAssets.metalcr2Palette();
        }

        List<PodArchiveWriter.Blob> build() throws IOException {
            add("ART\\", ".ACT", palette);
            add("ART\\", ".RAW", new byte[4096]);
            for (TrackTexture texture : track.getTextures()) {
                addTexture(texture);
            }
            for (TrackTexture texture : track.getModelTextures()) {
                addTexture(texture);
            }
            addData();
            addFog();
            add("LEVELS\\", ".LVL", TrackTextFiles.lvl(track));
            for (TrackModel model : track.getModels()) {
                addModel(model);
            }
            if (track.getBackdrop() != null) {
                addModel(track.getBackdrop());
            }
            addSounds();
            addMusic();
            addPictures();
            add("WORLD\\", ".SIT", TrackTextFiles.sit(track));
            if (track.getTextData() != null && track.getTextData().length > 0) {
                add("WORLD\\", ".TXT", track.getTextData());
            }
            return list;
        }

        private void add(String folder, String extension, byte[] data) {
            add(folder + prefix + extension, data);
        }

        private void add(String name, byte[] data) {
            list.add(new PodArchiveWriter.Blob(name, data));
        }

        /** The {@code .ACT} a texture was made with, then its {@code .RAW}. */
        private void addTexture(TrackTexture texture) throws IOException {
            String name = inFolder("ART\\", texture.getName());
            String actName = name.replaceFirst("(?i)\\.RAW$", ".ACT");
            byte[] pixels = readArt(name);
            if (pixels != null) {
                byte[] act = readArt(actName);
                add(actName, act != null ? Arrays.copyOf(act, 768) : StockAssets.metalcr2Palette());
                add(name, pixels);
                return;
            }
            TextureSource source = texture.getSource();
            if (source != null) {
                add(actName, source.palette());
                add(name, source.pixels());
                return;
            }
            pixels = texture.getData();
            if (pixels == null || pixels.length == 0) {
                // Left out by Traxx. A black tile keeps the POD loadable.
                problems.add("Texture " + name + " has no picture");
                pixels = new byte[Math.max(64, texture.getWidth()) * Math.max(64, texture.getHeight())];
            } else if (texture.isBad()) {
                problems.add("Texture " + name + " could not be loaded");
            } else if (artFolder != null) {
                problems.add("Texture " + name + " is not in the ART folder; its colours are the track's");
            }
            add(actName, palette);
            add(name, pixels);
        }

        private byte[] readArt(String name) throws IOException {
            if (artFolder == null) {
                return null;
            }
            String file = TrackTextFiles.bareName(name);
            Path path = artFolder.resolve(file);
            if (!Files.isRegularFile(path)) {
                path = null;
                try (Stream<Path> files = Files.list(artFolder)) {
                    path = files.filter(p -> p.getFileName().toString().equalsIgnoreCase(file)).findFirst().orElse(null);
                }
            }
            return path == null ? null : Files.readAllBytes(path);
        }

        private void addData() {
            byte[] lower = new byte[CELLS];
            byte[] upper = new byte[CELLS];
            byte[] faces = new byte[CELLS * 12];
            for (TrackGroundBox box : track.getGroundBoxes()) {
                int cell = box.getX() + (box.getY() << 8);
                if (cell < 0 || cell >= CELLS) {
                    continue;
                }
                lower[cell] = (byte) box.getLower();
                upper[cell] = (byte) box.getUpper();
                for (int face = 0; face < 6; face++) {
                    int texture = box.getFaceTexture()[face];
                    faces[cell * 12 + face * 2] = (byte) texture;
                    faces[cell * 12 + face * 2 + 1] = (byte) (texture >> 8);
                }
            }
            add("DATA\\", ".ANI", TrackTextFiles.ani(track));
            add("DATA\\", ".CL0", faces);
            add("DATA\\", ".CL1", new byte[CELLS * 4]);
            add("DATA\\", ".CL2", new byte[CELLS * 12]);
            add("DATA\\", ".CLR", plane(track.getTerrain().getClrData(), 2));
            add("DATA\\", ".LTE", plane(track.getTerrain().getLteData(), 7));
            add("DATA\\", ".PUP", new byte[0]);
            add("DATA\\", ".RA0", lower);
            add("DATA\\", ".RA1", upper);
            for (int i = 2; i <= 5; i++) {
                add("DATA\\", ".RA" + i, new byte[CELLS]);
            }
            add("DATA\\", ".RAW", plane(track.getTerrain().getRawData(), 1));
            add("DATA\\", ".TEX", TrackTextFiles.tex(track));
            add("DATA\\", ".TTY", TrackTextFiles.tty(track));
            add("DATA\\", ".TXT", new byte[0]);
            add("DATA\\NULL", new byte[0]);
            add("DATA\\ZERO.RAW", new byte[78]);
        }

        private static byte[] plane(byte[] data, int bytesPerCell) {
            return Arrays.copyOf(data != null ? data : new byte[0], CELLS * bytesPerCell);
        }

        private void addFog() {
            byte[] map = track.getFogMap() != null ? Arrays.copyOf(track.getFogMap(), 32768) : StockAssets.metalcr2FogMap();
            // Traxx keeps its palette number here; the game wants a colour.
            map[0] = 0;
            add("FOG\\", ".MAP", map);
            if (!track.isMtm2()) {
                add("FOG\\", ".MIX", own(track.getFogMix(), StockAssets.metalcr2FogMix()));
                add("FOG\\", ".FOG", own(track.getFogFog(), StockAssets.defaultFogFog()));
                add("FOG\\", ".LTE", own(track.getFogLte(), StockAssets.defaultFogLte()));
            }
        }

        private static byte[] own(byte[] data, byte[] stock) {
            return data != null && data.length == stock.length ? data : stock;
        }

        private void addModel(TrackModel model) {
            String name = inFolder("MODELS\\", model.getName());
            if (model.getData() == null || model.getData().length == 0) {
                problems.add("Model " + name + " has no data");
            }
            add(name, model.getData() != null ? model.getData() : new byte[0]);
        }

        private void addSounds() {
            for (TrackSound sound : track.getSounds()) {
                String name = inFolder("SOUND\\", sound.getName());
                if ((sound.getFlags() & SOUND_CONTINUOUS) != 0 && name.indexOf('.') >= 0) {
                    add(name.substring(0, name.indexOf('.')) + ".KLP", LOOP_WHOLE_SOUND);
                }
                add(name, sound.getData() != null ? sound.getData() : new byte[0]);
            }
        }

        private void addMusic() {
            byte[] music = track.getMusicData();
            if (music == null || music.length == 0 || TrackTextFiles.isStockMusic(music)) {
                return;
            }
            if (TrackTextFiles.isWave(music)) {
                add("SOUND\\", ".KLP", LOOP_WHOLE_SOUND);
                add("SOUND\\", ".WAV", music);
            } else {
                add("MUSIC\\", ".MOD", music);
            }
        }

        private void addPictures() {
            String picture = "UI\\" + prefix.substring(0, Math.min(7, prefix.length()));
            byte[] icon = track.getLargeBitmap();
            if (icon != null && icon.length > 1 && icon[0] == 'B' && icon[1] == 'M') {
                add(picture + "L.BMP", icon);
            }
            if (track.getSmallBitmap() != null && track.getSmallBitmap().length > 0) {
                add(picture + "S.BMP", track.getSmallBitmap());
            }
        }

        private static String inFolder(String folder, String name) {
            String text = name == null ? "" : name;
            return text.toUpperCase(Locale.ROOT).startsWith(folder) ? text : folder + text;
        }
    }
}
