package com.mtm2.jtraxx.io.txx;

import com.mtm2.jtraxx.domain.track.TrackDocument;
import com.mtm2.jtraxx.domain.track.TrackDocument.AnimatedTexture;
import com.mtm2.jtraxx.domain.track.TrackDocument.TrackBox;
import com.mtm2.jtraxx.domain.track.TrackDocument.TrackCourse;
import com.mtm2.jtraxx.domain.track.TrackDocument.TrackCourseSegment;
import com.mtm2.jtraxx.domain.track.TrackDocument.TrackGroundBox;
import com.mtm2.jtraxx.domain.track.TrackDocument.TrackModel;
import com.mtm2.jtraxx.domain.track.TrackDocument.TrackSound;
import com.mtm2.jtraxx.domain.track.TrackDocument.TrackTexture;
import com.mtm2.jtraxx.domain.track.TrackDocument.TrackTruck;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Locale;

/**
 * Writer for Traxx working `.txx` files matching {@link TxxTrackReader}'s V2 field order.
 */
public final class TxxTrackWriter {
    private static final int MISCFLAG_FOGMAP = 0x00000001;
    private static final int MISCFLAG_SUNPOS = 0x00000002;
    private static final int TERRAIN_FLAG_RAW = 0x0001;
    private static final int TERRAIN_FLAG_CLR = 0x0002;
    private static final int TERRAIN_FLAG_LTE = 0x0004;
    private static final int BOXFLAG_CONT = 0x00000001;
    private static final int BOXFLAG_IMPACT = 0x00000002;
    private static final int PALETTE_SIZE = 256 * 3;

    public void write(TrackDocument document, Path path) throws IOException {
        byte[] bytes = writeToBytes(document);
        Path parent = path.getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }
        Files.write(path, bytes);
    }

    public byte[] writeToBytes(TrackDocument document) {
        ByteArrayOutputStream out = new ByteArrayOutputStream(1024 * 1024);
        writeFixedAscii(out, "TRAXXV2", 10);
        writeString(out, document.getTrackName());
        writeString(out, document.getPrefix());
        writeString(out, document.getComment());
        writeString(out, document.getLocaleName());
        writeInt32(out, document.getTrackType().legacyValue());
        writeInt32(out, document.getWaterLevel());
        writeInt32(out, document.getVersionFlags());
        writeInt32(out, document.getAmbientSound());
        writeInt32(out, document.getWeatherMask());
        writeBlob(out, document.getSmallBitmap());
        writeBlob(out, document.getLargeBitmap());
        writeBlob(out, document.getMusicData());
        writeBlob(out, document.getTextData());

        writeString(out, document.getPalette().getName());
        byte[] palette = document.getPalette().getActData();
        out.writeBytes(palette != null && palette.length >= PALETTE_SIZE
                ? Arrays.copyOf(palette, PALETTE_SIZE)
                : new byte[PALETTE_SIZE]);

        writeInt32(out, document.getTextures().size());
        for (TrackTexture texture : document.getTextures()) {
            writeString(out, texture.getName());
            writeInt32(out, texture.getType());
            writeInt32(out, texture.getDepth());
            writeInt32(out, 0);
        }

        writeInt32(out, document.getModels().size());
        for (TrackModel model : document.getModels()) {
            writeString(out, model.getName());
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
        if (document.getFogMap() != null && document.getFogMap().length >= 32768) {
            miscFlags |= MISCFLAG_FOGMAP;
        }
        miscFlags |= MISCFLAG_SUNPOS;
        writeInt32(out, miscFlags);
        if ((miscFlags & MISCFLAG_FOGMAP) != 0) {
            out.writeBytes(Arrays.copyOf(document.getFogMap(), 32768));
        }

        writeInt32(out, document.getGroundBoxes().size());
        for (TrackGroundBox groundBox : document.getGroundBoxes()) {
            writeGroundBox(out, groundBox);
        }

        writeInt32(out, document.getSounds().size());
        for (TrackSound sound : document.getSounds()) {
            writeString(out, sound.getName());
            byte[] data = sound.getData() != null ? sound.getData() : new byte[0];
            writeInt32(out, data.length);
            writeInt32(out, sound.getFlags());
            out.writeBytes(data);
        }

        writeInt32(out, document.getAnimatedTextures().size());
        for (AnimatedTexture animatedTexture : document.getAnimatedTextures()) {
            writeInt32(out, animatedTexture.getPeriod());
            writeInt32(out, Math.min(8, animatedTexture.getFrameTextureNames().size()));
            for (int i = 0; i < 8; i++) {
                int textureIndex = i < animatedTexture.getFrameTextureNames().size()
                        ? textureIndex(document, animatedTexture.getFrameTextureNames().get(i))
                        : -1;
                writeInt32(out, textureIndex);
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
        int sounds = 0;
        if (box.getSoundContinuous() != null && !"NULL.WAV".equalsIgnoreCase(box.getSoundContinuous())) {
            sounds |= BOXFLAG_CONT;
        }
        if (box.getSoundImpact() != null && !"NULL.WAV".equalsIgnoreCase(box.getSoundImpact())) {
            sounds |= BOXFLAG_IMPACT;
        }
        writeInt32(out, sounds);
        if ((sounds & BOXFLAG_CONT) != 0) {
            writeFixedAscii(out, box.getSoundContinuous(), 12);
        }
        if ((sounds & BOXFLAG_IMPACT) != 0) {
            writeFixedAscii(out, box.getSoundImpact(), 12);
        }
        writeInt16(out, box.getzFraction());
        writeInt16(out, 0);
        writeString(out, box.getModelName());
        if (box.getType() == 98) {
            writeString(out, box.getCrushName());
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
            writeInt32(out, 0);
            writeInt32(out, 0);
        }
    }

    private static void writeTerrain(ByteArrayOutputStream out, TrackDocument document) {
        int flags = 0;
        if (document.getTerrain().getRawData() != null) {
            flags |= TERRAIN_FLAG_RAW;
        }
        if (document.getTerrain().getClrData() != null) {
            flags |= TERRAIN_FLAG_CLR;
        }
        if (document.getTerrain().getLteData() != null) {
            flags |= TERRAIN_FLAG_LTE;
        }
        writeInt16(out, flags);
        if ((flags & TERRAIN_FLAG_RAW) != 0) {
            out.writeBytes(Arrays.copyOf(document.getTerrain().getRawData(), 256 * 256));
        }
        if ((flags & TERRAIN_FLAG_CLR) != 0) {
            out.writeBytes(Arrays.copyOf(document.getTerrain().getClrData(), 256 * 256 * 2));
        }
        if ((flags & TERRAIN_FLAG_LTE) != 0) {
            out.writeBytes(Arrays.copyOf(document.getTerrain().getLteData(), 256 * 256 * 7));
        }
    }

    private static void writeTruck(ByteArrayOutputStream out, TrackTruck truck) {
        writeIntTriplet(out, truck.getPosition());
        writeFloat32(out, truck.getTheta());
        writeFloat32(out, truck.getPhi());
        writeFloat32(out, truck.getPsi());
        writeInt32(out, truck.getCourse());
        out.writeBytes(new byte[16]);
        writeString(out, truck.getName());
    }

    private static void writeBackdrop(ByteArrayOutputStream out, TrackDocument document) {
        TrackModel backdrop = document.getBackdrop();
        if (backdrop == null || backdrop.getName() == null || backdrop.getName().isBlank()) {
            out.write(0);
            return;
        }
        byte[] bytes = backdrop.getName().getBytes(StandardCharsets.ISO_8859_1);
        int length = Math.min(31, bytes.length);
        out.write(length);
        out.write(bytes, 0, length);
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

    private static void writeString(ByteArrayOutputStream out, String value) {
        byte[] bytes = value != null ? value.getBytes(StandardCharsets.ISO_8859_1) : new byte[0];
        int length = Math.min(255, bytes.length + 1);
        out.write(length);
        if (length > 1) {
            out.write(bytes, 0, length - 1);
        }
        out.write(0);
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
