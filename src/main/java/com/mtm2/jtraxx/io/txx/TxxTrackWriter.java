package com.mtm2.jtraxx.io.txx;

import com.mtm2.jtraxx.domain.track.TrackDocument;
import com.mtm2.jtraxx.domain.track.AnimatedTexture;
import com.mtm2.jtraxx.domain.track.ArenaParameters;
import com.mtm2.jtraxx.domain.track.TrackBox;
import com.mtm2.jtraxx.domain.track.TrackCourse;
import com.mtm2.jtraxx.domain.track.TrackCourseSegment;
import com.mtm2.jtraxx.domain.track.TrackGroundBox;
import com.mtm2.jtraxx.domain.track.TrackModel;
import com.mtm2.jtraxx.domain.track.TrackPalette;
import com.mtm2.jtraxx.domain.track.TrackSound;
import com.mtm2.jtraxx.domain.track.TrackTerrain;
import com.mtm2.jtraxx.domain.track.TrackTexture;
import com.mtm2.jtraxx.domain.track.TrackTruck;
import com.mtm2.jtraxx.io.stock.StockAssets;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Writer for Traxx {@code .txx} files, V2, field for field as {@code CTrackPOD::SaveBinary} in Traxx 1.5.12.
 */
public final class TxxTrackWriter {
    private static final int MISCFLAG_FOGMAP = 0x00000001;
    private static final int MISCFLAG_SUNPOS = 0x00000002;
    private static final int TERRAIN_FLAG_RAW = 0x0001;
    private static final int TERRAIN_FLAG_CLR = 0x0002;
    private static final int TERRAIN_FLAG_LTE = 0x0004;
    private static final int BOXFLAG_CONT = 0x00000001;
    private static final int BOXFLAG_IMPACT = 0x00000002;
    private static final int TERRAIN_FLAG_COMPRESSED = 0x8000;
    private static final int PALETTE_SIZE = 256 * 3;
    private static final int CELLS = 256 * 256;
    private static final int ANIMATION_FRAMES = 8;
    /** Size of most name buffers in Traxx, their NUL included. */
    private static final int NAME_FIELD = 32;

    /** Saves through a temporary file beside {@code path}, so a failed save leaves the old file as it was. */
    public void write(TrackDocument document, Path path) throws IOException {
        byte[] bytes = writeToBytes(document);
        Path folder = path.toAbsolutePath().getParent();
        Files.createDirectories(folder);
        Path temporary = folder.resolve(path.getFileName() + ".tmp");
        try {
            Files.write(temporary, bytes);
            Files.move(temporary, path, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(temporary);
        }
    }

    public byte[] writeToBytes(TrackDocument document) {
        ByteArrayOutputStream out = new ByteArrayOutputStream(1024 * 1024);
        writeFixedAscii(out, "TRAXXV2", 10);
        writeString(out, document.getComment(), 80);
        writeString(out, document.getPrefix(), 9);
        writeString(out, document.getTrackName(), NAME_FIELD);
        writeString(out, document.getLocaleName(), NAME_FIELD);
        writeInt32(out, document.getTrackType().legacyValue());
        writeInt32(out, document.getWaterLevel());
        writeInt32(out, document.isMtm2() ? document.getVersionFlags() | 1 : document.getVersionFlags() & ~1);
        writeInt32(out, document.getAmbientSound());
        writeInt32(out, document.getWeatherMask());
        writeBlob(out, document.getSmallBitmap());
        writeBlob(out, document.getLargeBitmap());
        writeBlob(out, document.getMusicData());
        writeBlob(out, document.getTextData());

        writeString(out, document.getPalette().getName(), NAME_FIELD);
        byte[] actData = document.getPalette().getActData();
        byte[] palette = actData != null ? Arrays.copyOf(actData, PALETTE_SIZE) : new byte[PALETTE_SIZE];
        TrackPalette.applySystemColours(palette);
        out.writeBytes(palette);

        writeInt32(out, document.getTextures().size());
        for (TrackTexture texture : document.getTextures()) {
            writeString(out, texture.getName(), NAME_FIELD);
            writeInt32(out, texture.getType());
            writeInt32(out, texture.getDepth());
            writeInt32(out, 0);
        }

        writeInt32(out, document.getModels().size());
        for (TrackModel model : document.getModels()) {
            writeString(out, model.getName(), NAME_FIELD);
        }

        writeInt32(out, document.getBoxes().size());
        for (TrackBox box : document.getBoxes()) {
            writeBox(out, box);
        }

        writeCourse(out, document.getPrimaryCourse());
        writeInt32(out, document.getExtendedCourses().size());
        for (TrackCourse course : document.getExtendedCourses()) {
            writeCourse(out, course);
        }

        writeTerrain(out, document);
        for (int i = 0; i < 9; i++) {
            writeTruck(out, i < document.getTrucks().size() ? document.getTrucks().get(i) : new TrackTruck());
        }
        writeBackdrop(out, document);

        int miscFlags = 0;
        if (document.getFogMap() != null) {
            miscFlags |= MISCFLAG_FOGMAP;
        }
        miscFlags |= MISCFLAG_SUNPOS;
        writeInt32(out, miscFlags);
        if ((miscFlags & MISCFLAG_FOGMAP) != 0) {
            byte[] fogMap = Arrays.copyOf(document.getFogMap(), 32768);
            if (document.isMtm2() && fogMap[0] == 0) {
                fogMap[0] = (byte) StockAssets.paletteNumber(document.getPalette().getActData());
            }
            out.writeBytes(fogMap);
        }

        writeInt32(out, document.getGroundBoxes().size());
        for (TrackGroundBox groundBox : document.getGroundBoxes()) {
            writeGroundBox(out, groundBox);
        }

        List<TrackSound> sounds = usedSounds(document);
        writeInt32(out, sounds.size());
        for (TrackSound sound : sounds) {
            writeString(out, sound.getName(), NAME_FIELD);
            byte[] data = sound.getData() != null ? sound.getData() : new byte[0];
            writeInt32(out, data.length);
            writeInt32(out, sound.getFlags());
            out.writeBytes(data);
        }

        writeInt32(out, document.getAnimatedTextures().size());
        for (AnimatedTexture animatedTexture : document.getAnimatedTextures()) {
            writeInt32(out, animatedTexture.getPeriod());
            int[] frames = animatedTexture.getFrameTextureNames().stream()
                    .mapToInt(name -> textureIndex(document, name))
                    .filter(index -> index >= 0)
                    .limit(ANIMATION_FRAMES)
                    .toArray();
            writeInt32(out, frames.length);
            for (int index : Arrays.copyOf(frames, ANIMATION_FRAMES)) {
                writeInt32(out, index);
            }
        }

        writeIntTriplet(out, document.getSunVector());
        writeInt32(out, document.getShadowIntensity());
        writeIntTriplet(out, document.getSunPosition());
        writeInt32(out, document.getSunIntensity());
        return out.toByteArray();
    }

    private static void writeBox(ByteArrayOutputStream out, TrackBox box) {
        writeIntTriplet(out, box.getPosition());
        writeFloat32(out, box.getTheta());
        writeFloat32(out, box.getPhi());
        writeFloat32(out, box.getPsi());
        writeInt32(out, box.getLength());
        writeInt32(out, box.getWidth());
        writeInt32(out, box.getHeight());
        writeFloat32(out, box.getMass());
        writeFloatTriplet(out, box.getBvel());
        writeFloat32(out, box.getP());
        writeFloat32(out, box.getQ());
        writeFloat32(out, box.getR());
        writeInt32(out, box.getType());
        writeInt32(out, box.getFlags());
        writeInt32(out, box.getPriority());
        writeInt32(out, box.getCheckpointSequence());
        writeInt32(out, box.getHeightAboveGround());
        // Traxx always stores both names, "NULL.WAV" included.
        String continuous = soundName(box.getSoundContinuous());
        String impact = soundName(box.getSoundImpact());
        writeInt32(out, BOXFLAG_CONT | BOXFLAG_IMPACT);
        writeFixedAscii(out, continuous, 12);
        writeFixedAscii(out, impact, 12);
        writeInt16(out, box.getzFraction());
        writeInt16(out, 0);
        writeString(out, box.getModelName(), NAME_FIELD);
        if (box.getType() == 98) {
            writeString(out, box.getCrushName(), NAME_FIELD);
            writeFloat32(out, box.getCrushX());
            writeFloat32(out, box.getCrushY());
            writeFloat32(out, box.getCrushZ());
        }
    }

    private static void writeCourse(ByteArrayOutputStream out, TrackCourse course) {
        writeInt32(out, course.getSegments().size());
        for (TrackCourseSegment segment : course.getSegments()) {
            writeIntTriplet(out, segment.getStart());
            writeIntTriplet(out, segment.getEnd());
            writeInt32(out, segment.getSpeedLimit());
            writeInt32(out, segment.getTrackWidth());
            writeInt32(out, segment.getSpare()[0]);
            writeInt32(out, segment.getSpare()[1]);
        }
    }

    /** Each plane run-length coded, as Traxx saves it: count (1..255) and value, ended by a zero count. */
    private static void writeTerrain(ByteArrayOutputStream out, TrackDocument document) {
        TrackTerrain terrain = document.getTerrain();
        int flags = TERRAIN_FLAG_COMPRESSED
                | (terrain.getRawData() != null ? TERRAIN_FLAG_RAW : 0)
                | (terrain.getClrData() != null ? TERRAIN_FLAG_CLR : 0)
                | (terrain.getLteData() != null ? TERRAIN_FLAG_LTE : 0);
        writeInt16(out, flags);
        writePlanes(out, terrain.getRawData(), 1);
        writePlanes(out, terrain.getClrData(), 2);
        writePlanes(out, terrain.getLteData(), 7);
    }

    private static void writePlanes(ByteArrayOutputStream out, byte[] data, int bytesPerCell) {
        if (data == null) {
            return;
        }
        byte[] cells = data.length == CELLS * bytesPerCell ? data : Arrays.copyOf(data, CELLS * bytesPerCell);
        for (int plane = 0; plane < bytesPerCell; plane++) {
            int cell = 0;
            while (cell < CELLS) {
                byte value = cells[cell * bytesPerCell + plane];
                int run = 1;
                while (run < 255 && cell + run < CELLS && cells[(cell + run) * bytesPerCell + plane] == value) {
                    run++;
                }
                out.write(run);
                out.write(value);
                cell += run;
            }
            out.write(0);
        }
    }

    private static void writeTruck(ByteArrayOutputStream out, TrackTruck truck) {
        writeIntTriplet(out, truck.getPosition());
        writeFloat32(out, truck.getTheta());
        writeFloat32(out, truck.getPhi());
        writeFloat32(out, truck.getPsi());
        writeInt32(out, truck.getCourse());
        out.writeBytes(new byte[16]);
        writeString(out, truck.getName(), 20);
    }

    private static void writeBackdrop(ByteArrayOutputStream out, TrackDocument document) {
        TrackModel backdrop = document.getBackdrop();
        if (backdrop == null || backdrop.getName() == null || backdrop.getName().isBlank()) {
            writeString(out, "", NAME_FIELD);
            return;
        }
        ArenaParameters arena = document.getArena();
        if (!arena.isArena()) {
            writeString(out, backdrop.getName(), NAME_FIELD);
            return;
        }
        // An arena's position and size sit at the end of the 32-byte name field, which leaves the name 24 bytes.
        out.write(32);
        writeCString(out, backdrop.getName(), 24);
        writeInt16(out, arena.getSy());
        writeInt16(out, arena.getSx());
        writeInt16(out, arena.getY());
        writeInt16(out, arena.getX());
    }

    /** Only sounds a box still names: Traxx drops the others when it saves. */
    private static List<TrackSound> usedSounds(TrackDocument document) {
        Set<String> used = new HashSet<>();
        for (TrackBox box : document.getBoxes()) {
            used.add(("SOUND\\" + soundName(box.getSoundContinuous())).toUpperCase(Locale.ROOT));
            used.add(("SOUND\\" + soundName(box.getSoundImpact())).toUpperCase(Locale.ROOT));
        }
        return document.getSounds().stream()
                .filter(sound -> sound.getName() != null && used.contains(sound.getName().toUpperCase(Locale.ROOT)))
                .toList();
    }

    private static String soundName(String name) {
        return name == null || name.isEmpty() ? "NULL.WAV" : name;
    }

    private static void writeGroundBox(ByteArrayOutputStream out, TrackGroundBox groundBox) {
        writeInt32(out, groundBox.getX());
        writeInt32(out, groundBox.getY());
        writeInt32(out, groundBox.getWidth());
        writeInt32(out, groundBox.getHeight());
        out.write(groundBox.getLower() & 0xFF);
        out.write(groundBox.getUpper() & 0xFF);
        int[] faceTexture = groundBox.getFaceTexture();
        for (int i = 0; i < 6; i++) {
            writeInt16(out, faceTexture != null && i < faceTexture.length ? faceTexture[i] : 0);
        }
    }

    private static void writeBlob(ByteArrayOutputStream out, byte[] data) {
        writeInt32(out, data != null ? data.length : 0);
        if (data != null && data.length > 0) {
            out.writeBytes(data);
        }
    }

    /** A length byte and a C string with its NUL, cut to what Traxx's {@code field}-byte buffer can hold. */
    private static void writeString(ByteArrayOutputStream out, String value, int field) {
        int length = Math.min(value != null ? value.length() : 0, field - 1) + 1;
        out.write(length);
        writeCString(out, value, length);
    }

    /** {@code value} in a {@code field}-byte buffer, always ended by a NUL. */
    private static void writeCString(ByteArrayOutputStream out, String value, int field) {
        writeFixedAscii(out, value != null && value.length() > field - 1 ? value.substring(0, field - 1) : value, field);
    }

    private static void writeFixedAscii(ByteArrayOutputStream out, String value, int length) {
        byte[] bytes = value != null ? value.getBytes(StandardCharsets.ISO_8859_1) : new byte[0];
        int copyLength = Math.min(bytes.length, length);
        out.write(bytes, 0, copyLength);
        if (copyLength < length) {
            out.writeBytes(new byte[length - copyLength]);
        }
    }

    private static void writeIntTriplet(ByteArrayOutputStream out, int[] values) {
        writeInt32(out, values != null && values.length > 0 ? values[0] : 0);
        writeInt32(out, values != null && values.length > 1 ? values[1] : 0);
        writeInt32(out, values != null && values.length > 2 ? values[2] : 0);
    }

    private static void writeFloatTriplet(ByteArrayOutputStream out, float[] values) {
        writeFloat32(out, values != null && values.length > 0 ? values[0] : 0);
        writeFloat32(out, values != null && values.length > 1 ? values[1] : 0);
        writeFloat32(out, values != null && values.length > 2 ? values[2] : 0);
    }

    private static void writeInt16(ByteArrayOutputStream out, int value) {
        out.write(value & 0xFF);
        out.write((value >>> 8) & 0xFF);
    }

    private static void writeInt32(ByteArrayOutputStream out, int value) {
        out.write(value & 0xFF);
        out.write((value >>> 8) & 0xFF);
        out.write((value >>> 16) & 0xFF);
        out.write((value >>> 24) & 0xFF);
    }

    private static void writeFloat32(ByteArrayOutputStream out, float value) {
        writeInt32(out, Float.floatToIntBits(value));
    }

    private static int textureIndex(TrackDocument document, String textureName) {
        String normalized = textureName != null ? textureName.trim().toUpperCase(Locale.ROOT) : "";
        for (int i = 0; i < document.getTextures().size(); i++) {
            String candidate = document.getTextures().get(i).getName();
            if (candidate != null && candidate.trim().toUpperCase(Locale.ROOT).equals(normalized)) {
                return i;
            }
        }
        return -1;
    }
}

