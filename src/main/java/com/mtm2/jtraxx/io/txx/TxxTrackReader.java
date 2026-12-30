package com.mtm2.jtraxx.io.txx;

import com.mtm2.jtraxx.domain.track.TrackTerrain;
import com.mtm2.jtraxx.app.LoadProgressListener;
import com.mtm2.jtraxx.app.TrackLoadPolicy;
import com.mtm2.jtraxx.app.TrackLoadResult;
import com.mtm2.jtraxx.domain.track.TrackDocument;
import com.mtm2.jtraxx.domain.track.AnimatedTexture;
import com.mtm2.jtraxx.domain.track.TrackBox;
import com.mtm2.jtraxx.domain.track.TrackCourse;
import com.mtm2.jtraxx.domain.track.TrackCourseSegment;
import com.mtm2.jtraxx.domain.track.TrackGroundBox;
import com.mtm2.jtraxx.domain.track.TrackModel;
import com.mtm2.jtraxx.domain.track.TrackSound;
import com.mtm2.jtraxx.domain.track.TrackPalette;
import com.mtm2.jtraxx.domain.track.TrackTexture;
import com.mtm2.jtraxx.domain.track.TrackTruck;
import com.mtm2.jtraxx.domain.track.TrackDocument.TrackType;
import com.mtm2.jtraxx.io.tex.FolderAssets;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Set;

/**
 * Reader for Traxx working `.txx` files.
 */
public final class TxxTrackReader {

    /**
     * JTraxx3 0.7 and older wrote the track name where Traxx keeps the comment, and the comment where it keeps the
     * name. Set this property to true to open one of their files with the two put back in place.
     */
    public static final String SWAPPED_STRINGS_PROPERTY = "jtraxx.txx.swappedStrings";

    private static final int MISCFLAG_FOGMAP = 0x00000001;
    private static final int MISCFLAG_SUNPOS = 0x00000002;
    private static final int TERRAIN_FLAG_RAW = 0x0001;
    private static final int TERRAIN_FLAG_CLR = 0x0002;
    private static final int TERRAIN_FLAG_LTE = 0x0004;
    private static final int TERRAIN_FLAG_COMPRESSED = 0x8000;
    private static final int BOXFLAG_CONT = 0x00000001;
    private static final int BOXFLAG_IMPACT = 0x00000002;
    private static final int LEGACY_PALETTE_SIZE = 256 * 3;
    private final LoadProgressListener progressListener;
    private final Path configuredArtFolder;
    private final Path configuredModelsFolder;

    public TxxTrackReader() {
        this(LoadProgressListener.NONE);
    }

    public TxxTrackReader(LoadProgressListener progressListener) {
        this(progressListener, null, null);
    }

    public TxxTrackReader(LoadProgressListener progressListener, Path configuredArtFolder, Path configuredModelsFolder) {
        this.progressListener = progressListener != null ? progressListener : LoadProgressListener.NONE;
        this.configuredArtFolder = configuredArtFolder;
        this.configuredModelsFolder = configuredModelsFolder;
    }

    public TrackDocument read(Path path) throws IOException {
        return readWithReport(path).document();
    }

    public TrackLoadResult readWithReport(Path path) throws IOException {
        return readWithReport(Files.readAllBytes(path), path.getFileName().toString(), path.getParent());
    }

    public TrackLoadResult readWithReport(byte[] payload, String sourceName, Path assetRoot) throws IOException {
        progress("Reading TXX file", 5);
        LegacyBinaryReader reader = new LegacyBinaryReader(payload);
        String header = reader.readFixedAscii(10);
        int version = switch (header) {
            case "TRAXXV1" -> 1;
            case "TRAXXV2" -> 2;
            default -> 0;
        };
        if (version < 1) {
            throw new IOException("Unsupported Traxx binary header: " + header);
        }

        TrackDocument document = new TrackDocument();
        document.setSourceName(sourceName);
        document.setComment(reader.readLengthPrefixedCString());
        document.setPrefix(reader.readLengthPrefixedCString());
        document.setTrackName(reader.readLengthPrefixedCString());
        document.setLocaleName(reader.readLengthPrefixedCString());
        if (Boolean.getBoolean(SWAPPED_STRINGS_PROPERTY)) {
            String comment = document.getTrackName();
            document.setTrackName(document.getComment());
            document.setComment(comment);
        }
        document.setTrackType(TrackType.fromLegacyValue(reader.readInt32()));
        document.setWaterLevel(reader.readInt32());
        document.setVersionFlags(reader.readInt32());
        document.setMtm2(document.isMtm2());
        document.setAmbientSound(reader.readInt32());
        int weatherMask = reader.readInt32();
        document.setWeatherMask(weatherMask == 0 ? 0xFFFF : weatherMask);

        // Matches CTrackPOD::LoadBinary: small_bmp (logo) then large_bmp (track map).
        document.setSmallBitmap(readOptionalBlob(reader));
        document.setLargeBitmap(readOptionalBlob(reader));
        document.setMusicData(readOptionalBlob(reader));
        document.setTextData(readOptionalBlob(reader));

        document.getPalette().setName(reader.readLengthPrefixedCString());
        byte[] actRgb = reader.readBytes(LEGACY_PALETTE_SIZE);
        TrackPalette.applySystemColours(actRgb);
        document.getPalette().setActData(actRgb);

        int textureCount = reader.readInt32();
        for (int i = 0; i < textureCount; i++) {
            progress("Reading texture entry " + (i + 1) + "/" + Math.max(1, textureCount), scaleProgress(i, textureCount, 12, 20));
            TrackTexture texture = new TrackTexture();
            String textureName = reader.readLengthPrefixedCString();
            texture.setName(textureName.isEmpty() ? "ERROR" : textureName);
            texture.setWidth(64);
            texture.setHeight(64);
            if (version > 1) {
                texture.setType(reader.readInt32());
                texture.setDepth(reader.readInt32());
                reader.readInt32();
            }
            document.getTextures().add(texture);
        }

        int modelCount = reader.readInt32();
        for (int i = 0; i < modelCount; i++) {
            progress("Reading model entry " + (i + 1) + "/" + Math.max(1, modelCount), scaleProgress(i, modelCount, 21, 28));
            TrackModel model = new TrackModel();
            model.setName(reader.readLengthPrefixedCString());
            document.getModels().add(model);
        }

        progress("Reading box objects", 30);
        int boxCount = reader.readInt32();
        for (int i = 0; i < boxCount; i++) {
            document.getBoxes().add(readBox(reader));
        }

        progress("Reading courses", 38);
        readCourse(reader, document.getPrimaryCourse());
        int extendedCourseCount = reader.readInt32();
        for (int i = 0; i < extendedCourseCount; i++) {
            TrackCourse course = new TrackCourse();
            readCourse(reader, course);
            document.getExtendedCourses().add(course);
        }

        progress("Reading terrain", 46);
        readTerrain(reader, document);

        progress("Reading trucks", 58);
        for (int i = 0; i < 9; i++) {
            document.getTrucks().add(readTruck(reader));
        }

        progress("Reading backdrop", 64);
        readBackdrop(reader, document);

        int miscFlags = reader.readInt32();
        if ((miscFlags & MISCFLAG_FOGMAP) != 0) {
            document.setFogMap(reader.readBytes(32768));
        }

        progress("Reading ground boxes", 70);
        int groundBoxCount = reader.readInt32();
        for (int i = 0; i < groundBoxCount; i++) {
            document.getGroundBoxes().add(readGroundBox(reader));
        }

        progress("Reading sounds", 76);
        int soundCount = reader.readInt32();
        for (int i = 0; i < soundCount; i++) {
            TrackSound sound = new TrackSound();
            sound.setName(reader.readLengthPrefixedCString());
            int size = reader.readInt32();
            sound.setFlags(reader.readInt32());
            sound.setData(reader.readBytes(size));
            document.getSounds().add(sound);
        }

        progress("Reading animated textures", 82);
        int animatedTextureCount = reader.readInt32();
        for (int i = 0; i < animatedTextureCount; i++) {
            AnimatedTexture animatedTexture = new AnimatedTexture();
            animatedTexture.setPeriod(reader.readInt32());
            int frameCount = reader.readInt32();
            for (int frame = 0; frame < 8; frame++) {
                int textureIndex = reader.readInt32();
                if (frame < frameCount && textureIndex >= 0 && textureIndex < document.getTextures().size()) {
                    animatedTexture.getFrameTextureNames().add(document.getTextures().get(textureIndex).getName());
                }
            }
            document.getAnimatedTextures().add(animatedTexture);
        }

        if ((miscFlags & MISCFLAG_SUNPOS) != 0) {
            document.setSunVector(readIntTriplet(reader));
            document.setShadowIntensity(reader.readInt32());
            document.setSunPosition(readIntTriplet(reader));
            document.setSunIntensity(reader.readInt32());
        }

        progress("Loading external ART and MODELS", 86);
        List<String> warnings = hydrateExternalAssets(document, assetRoot);
        progress("TXX track loaded", 95);
        return new TrackLoadResult(
                document,
                warnings,
                TrackLoadPolicy.editable(TrackLoadPolicy.SourceKind.TXX));
    }

    private byte[] readOptionalBlob(LegacyBinaryReader reader) throws IOException {
        int length = reader.readInt32();
        return length > 0 ? reader.readBytes(length) : null;
    }

    private void readCourse(LegacyBinaryReader reader, TrackCourse course) throws IOException {
        int segmentCount = reader.readInt32();
        for (int i = 0; i < segmentCount; i++) {
            TrackCourseSegment segment = new TrackCourseSegment();
            segment.setStart(readIntTriplet(reader));
            segment.setEnd(readIntTriplet(reader));
            segment.setSpeedLimit(reader.readInt32());
            segment.setTrackWidth(reader.readInt32());
            segment.setSpare(new int[] {reader.readInt32(), reader.readInt32()});
            course.getSegments().add(segment);
        }
    }

    private void readTerrain(LegacyBinaryReader reader, TrackDocument document) throws IOException {
        int flags = reader.readUInt16();
        byte[] raw = new byte[256 * 256];
        Arrays.fill(raw, (byte) 100);
        byte[] clr = new byte[256 * 256 * 2];
        byte[] lte = new byte[256 * 256 * 7];

        if ((flags & TERRAIN_FLAG_COMPRESSED) != 0) {
            if ((flags & TERRAIN_FLAG_RAW) != 0) {
                decodeRunLengthPlane(reader, raw, 1, 0);
            }
            if ((flags & TERRAIN_FLAG_CLR) != 0) {
                decodeRunLengthPlane(reader, clr, 2, 0);
                decodeRunLengthPlane(reader, clr, 2, 1);
            }
            if ((flags & TERRAIN_FLAG_LTE) != 0) {
                for (int plane = 0; plane < 7; plane++) {
                    decodeRunLengthPlane(reader, lte, 7, plane);
                }
            }
        } else {
            if ((flags & TERRAIN_FLAG_RAW) != 0) {
                raw = reader.readBytes(raw.length);
            }
            if ((flags & TERRAIN_FLAG_CLR) != 0) {
                clr = reader.readBytes(clr.length);
            }
            if ((flags & TERRAIN_FLAG_LTE) != 0) {
                lte = reader.readBytes(lte.length);
            }
        }

        document.getTerrain().setRawData(raw);
        document.getTerrain().setClrData(clr);
        document.getTerrain().setLteData((flags & TERRAIN_FLAG_LTE) != 0 ? lte : null);
        TrackTerrain.applyBlobInference(
                document.getTerrain(), document.getTerrain().getClrData(), document.getTerrain().getLteData());
    }

    private void decodeRunLengthPlane(LegacyBinaryReader reader, byte[] target, int stride, int planeOffset)
            throws IOException {
        int index = planeOffset;
        while (true) {
            int runLength = reader.readUnsignedByte();
            if (runLength == 0) {
                return;
            }
            byte value = (byte) reader.readUnsignedByte();
            for (int i = 0; i < runLength; i++) {
                if (index >= target.length) {
                    throw new IOException("Compressed terrain plane overflow");
                }
                target[index] = value;
                index += stride;
            }
        }
    }

    private TrackBox readBox(LegacyBinaryReader reader) throws IOException {
        TrackBox box = new TrackBox();
        box.setPosition(readIntTriplet(reader));
        box.setTheta(reader.readFloat32());
        box.setPhi(reader.readFloat32());
        box.setPsi(reader.readFloat32());
        box.setLength(reader.readInt32());
        box.setWidth(reader.readInt32());
        box.setHeight(reader.readInt32());
        box.setMass(reader.readFloat32());
        box.setBvel(readFloatTriplet(reader));
        box.setP(reader.readFloat32());
        box.setQ(reader.readFloat32());
        box.setR(reader.readFloat32());
        box.setType(reader.readInt32());
        box.setFlags(reader.readInt32());
        box.setPriority(reader.readInt32());
        box.setCheckpointSequence(reader.readInt32());
        box.setHeightAboveGround(reader.readInt32());

        int sounds = reader.readInt32();
        box.setSoundContinuous((sounds & BOXFLAG_CONT) != 0 ? reader.readFixedAscii(12) : "NULL.WAV");
        box.setSoundImpact((sounds & BOXFLAG_IMPACT) != 0 ? reader.readFixedAscii(12) : "NULL.WAV");
        box.setzFraction(reader.readInt16());
        reader.readInt16();
        box.setModelName(reader.readLengthPrefixedCString());
        if (box.getType() == 98) {
            box.setCrushName(reader.readLengthPrefixedCString());
            box.setCrushX(reader.readFloat32());
            box.setCrushY(reader.readFloat32());
            box.setCrushZ(reader.readFloat32());
        }
        return box;
    }

    private TrackTruck readTruck(LegacyBinaryReader reader) throws IOException {
        TrackTruck truck = new TrackTruck();
        truck.setPosition(readIntTriplet(reader));
        truck.setTheta(reader.readFloat32());
        truck.setPhi(reader.readFloat32());
        truck.setPsi(reader.readFloat32());
        truck.setCourse(reader.readInt32());
        reader.skip(16);
        truck.setName(reader.readLengthPrefixedCString());
        return truck;
    }

    private void readBackdrop(LegacyBinaryReader reader, TrackDocument document) throws IOException {
        int length = reader.readUnsignedByte();
        if (length == 0) {
            return;
        }
        byte[] raw = reader.readBytes(length);
        String name = cString(raw);
        if (name.isEmpty()) {
            return;
        }

        TrackModel backdrop = new TrackModel();
        backdrop.setName(name);
        backdrop.setBackdrop(true);
        document.setBackdrop(backdrop);

        if (length == 32) {
            document.getArena().setArena(true);
            document.getArena().setX(readInt16(raw, 30));
            document.getArena().setY(readInt16(raw, 28));
            document.getArena().setSx(readInt16(raw, 26));
            document.getArena().setSy(readInt16(raw, 24));
        }
    }

    private TrackGroundBox readGroundBox(LegacyBinaryReader reader) throws IOException {
        TrackGroundBox groundBox = new TrackGroundBox();
        groundBox.setX(reader.readInt32());
        groundBox.setY(reader.readInt32());
        groundBox.setWidth(reader.readInt32());
        groundBox.setHeight(reader.readInt32());
        groundBox.setLower(reader.readUnsignedByte());
        groundBox.setUpper(reader.readUnsignedByte());
        int[] faceTexture = new int[6];
        for (int i = 0; i < faceTexture.length; i++) {
            faceTexture[i] = reader.readUInt16();
        }
        groundBox.setFaceTexture(faceTexture);
        groundBox.setMidX((groundBox.getX() << 6) + (groundBox.getWidth() << 5));
        groundBox.setMidY((groundBox.getY() << 6) + (groundBox.getHeight() << 5));
        groundBox.setMidZ((groundBox.getLower() + groundBox.getUpper()) >> 1);
        return groundBox;
    }

    private int[] readIntTriplet(LegacyBinaryReader reader) throws IOException {
        return new int[] { reader.readInt32(), reader.readInt32(), reader.readInt32() };
    }

    private float[] readFloatTriplet(LegacyBinaryReader reader) throws IOException {
        return new float[] { reader.readFloat32(), reader.readFloat32(), reader.readFloat32() };
    }

    private String cString(byte[] bytes) {
        int end = 0;
        while (end < bytes.length && bytes[end] != 0) {
            end++;
        }
        return new String(bytes, 0, end, java.nio.charset.StandardCharsets.ISO_8859_1);
    }

    private int readInt16(byte[] bytes, int offset) {
        return (short) ((bytes[offset] & 0xFF) | ((bytes[offset + 1] & 0xFF) << 8));
    }

    private List<String> hydrateExternalAssets(TrackDocument document, Path root) {
        if (root == null && (configuredArtFolder == null || configuredModelsFolder == null)) {
            return List.of("ART\\ and MODELS\\ folders are unavailable because the TXX file has no parent folder.");
        }

        return FolderAssets.load(
                document,
                configuredArtFolder != null ? configuredArtFolder : root.resolve("ART"),
                configuredModelsFolder != null ? configuredModelsFolder : root.resolve("MODELS"),
                progressListener);
    }

    private void progress(String message, int percent) {
        progressListener.onProgress(message, percent);
    }

    private static int scaleProgress(int index, int total, int start, int end) {
        if (total <= 1) {
            return end;
        }
        return start + Math.round((index / (float) (total - 1)) * (end - start));
    }
}


