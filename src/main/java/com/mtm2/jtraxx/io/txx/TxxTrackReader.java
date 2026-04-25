package com.mtm2.jtraxx.io.txx;

import com.mtm2.jtraxx.app.LoadProgressListener;
import com.mtm2.jtraxx.app.TrackLoadResult;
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
import com.mtm2.jtraxx.domain.track.TrackDocument.TrackType;
import com.mtm2.jtraxx.domain.track.TrackModelPolygon;
import com.mtm2.jtraxx.io.pod.TrackModelBinDecoder;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Reader for Traxx working `.txx` files.
 */
public final class TxxTrackReader {

    private static final int MISCFLAG_FOGMAP = 0x00000001;
    private static final int MISCFLAG_SUNPOS = 0x00000002;
    private static final int TERRAIN_FLAG_RAW = 0x0001;
    private static final int TERRAIN_FLAG_CLR = 0x0002;
    private static final int TERRAIN_FLAG_LTE = 0x0004;
    private static final int TERRAIN_FLAG_COMPRESSED = 0x8000;
    private static final int BOXFLAG_CONT = 0x00000001;
    private static final int BOXFLAG_IMPACT = 0x00000002;
    private static final int LEGACY_PALETTE_SIZE = 256 * 3;
    private static final int LEGACY_RENDERABLE_PALETTE_COLORS = 246;
    /** Fallback RGB triplets when a texture's companion {@code .ACT} is missing (matches POD loader default). */
    private static final byte[] DEFAULT_TEXTURE_PALETTE = Base64.getDecoder().decode(
            "AAAACAgIEBAQGRkZISEhKSkpMTExOjo6QkJCSkpKUlJSWlpaY2Nja2trc3Nze3t7hISEjIyMlJSUnJycpaWlra2ttbW1vb29xcXFzs7O1tbW3t7e5ubm7+/v9/f3////BQUFCgkJDg0NExISGBgXHRwaIyEeKCgjLS0mMjMqNzkuOj4xPUQ1QEs4QVA7Q1g/SWBFUGpLVXJRWntWYINcZo1ibJZncZ1ueaN2gqp/ibCHkbaPmLyXocKhqciprcytBgYGCwoKEA8PFBMTGRgYHxwcJSEgKiUlLykoNS0sOzIwQTY0Rzs4TT46U0M+WkhBYU1Ga1VMdFtRf2NWimtblHJfn3lkp4NsrYt0tJV9u52GwaWOyK6Xzrih1L+p2sezDgAAKQUBRAkDXw4EehMFlRgGsBwIyyEJ0j0M2FkQ33QT5ZAW7KwZ8sgd+eMg//8jABQUBh4UDCgUEjIUGDwUHkYVI1AVKVoVL2QVNW4VUIYnap45hbdLn89cuudu1P+APz8IT08KXl4Mbm4OfX0Qjo4Snp4Ur68Wv78Yz88a398c7+8e//8g//9N//95//+mPwgITwoKXgwMbg4OfRAQjhISnhQUrxYWvxgYzxoa3xwc7x4e/yEh/01N/3p6/6amQgsLUREOYRkQcCERgS0WkTUYoDwZsUIbv0we1lMZ71wS+WgY/3cj/5hP/7l6/9qmCAg/CgpPDAxeDg5uEBB9EhKOFBSeFhavGBi/GhrPHBzfHh7vICD/TU3/eXn/pqb/Mwg/QwpPUgxeYg5ucRB9ghKOkhSeoxavsxi/wRrPzhzf3B7v6SD/8E3/+Hn+/6b+CD8ICk8KDF4MDm4OEH0QEo4SFJ4UFq8WGL8YGs8aHN8cHu8eI/8jT/9Pev96pv+mGFpzIXOEKYyMMZycOaWlQq2tSr21Usa9Ws7GY9bGY9bOc97Oe+fehO/ehPfnnP/3AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA");

    /** MTM2 system palette entries 246–255 after {@code CTrackPODPalette::Load} (RGB bytes). */
    private static final byte[][] MTM2_SYSTEM_PAL_RGB = {
            {(byte) 224, (byte) 224, (byte) 224},
            {(byte) 160, (byte) 160, (byte) 164},
            {(byte) 128, (byte) 128, (byte) 128},
            {(byte) 255, 0, 0},
            {0, (byte) 255, 0},
            {(byte) 255, (byte) 255, 0},
            {0, 0, (byte) 255},
            {(byte) 255, 0, (byte) 255},
            {0, (byte) 255, (byte) 255},
            {(byte) 255, (byte) 255, (byte) 255},
    };
    private final TrackModelBinDecoder modelDecoder = new TrackModelBinDecoder();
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
        // CTrackPOD::LoadBinary reads four strings (comment, prefix, track_name, locale). Some TXX sources store the
        // visible title in the first slot and notes in the third; by default we map first → track name and third →
        // comment. Set -Djtraxx.txx.strictStrings=true for exact C++ field names (first → comment, third → track name).
        String firstString = reader.readLengthPrefixedCString();
        document.setPrefix(reader.readLengthPrefixedCString());
        String thirdString = reader.readLengthPrefixedCString();
        document.setLocaleName(reader.readLengthPrefixedCString());
        boolean strictStrings = Boolean.parseBoolean(System.getProperty("jtraxx.txx.strictStrings", "false"));
        if (strictStrings) {
            document.setComment(firstString);
            document.setTrackName(thirdString);
        } else {
            document.setTrackName(firstString);
            document.setComment(thirdString);
        }
        document.setTrackType(TrackType.fromLegacyValue(reader.readInt32()));
        document.setWaterLevel(reader.readInt32());
        document.setVersionFlags(reader.readInt32());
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
        applyMtm2SystemPaletteSlots(actRgb);
        document.getPalette().setActData(actRgb);

        int textureCount = reader.readInt32();
        for (int i = 0; i < textureCount; i++) {
            progress("Reading texture entry " + (i + 1) + "/" + Math.max(1, textureCount), scaleProgress(i, textureCount, 12, 20));
            TrackTexture texture = new TrackTexture();
            texture.setName(reader.readLengthPrefixedCString());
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
        return new TrackLoadResult(document, warnings);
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
            reader.readInt32();
            reader.readInt32();
            course.getSegments().add(segment);
        }
    }

    private void readTerrain(LegacyBinaryReader reader, TrackDocument document) throws IOException {
        int flags = reader.readUInt16();
        byte[] raw = new byte[256 * 256];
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

        document.getTerrain().setRawData((flags & TERRAIN_FLAG_RAW) != 0 ? raw : null);
        document.getTerrain().setClrData((flags & TERRAIN_FLAG_CLR) != 0 ? clr : null);
        document.getTerrain().setLteData((flags & TERRAIN_FLAG_LTE) != 0 ? lte : null);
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
        box.setSoundContinuous((sounds & BOXFLAG_CONT) != 0 ? trimNulls(reader.readBytes(12)) : "NULL.WAV");
        box.setSoundImpact((sounds & BOXFLAG_IMPACT) != 0 ? trimNulls(reader.readBytes(12)) : "NULL.WAV");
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
        String name = trimNulls(raw);
        if (name.isBlank()) {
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

    private String trimNulls(byte[] bytes) {
        int end = 0;
        while (end < bytes.length && bytes[end] != 0) {
            end++;
        }
        return new String(bytes, 0, end, java.nio.charset.StandardCharsets.ISO_8859_1)
                .trim()
                .toUpperCase(Locale.ROOT);
    }

    private int readInt16(byte[] bytes, int offset) {
        return (short) ((bytes[offset] & 0xFF) | ((bytes[offset + 1] & 0xFF) << 8));
    }

    private List<String> hydrateExternalAssets(TrackDocument document, Path root) {
        if (root == null && (configuredArtFolder == null || configuredModelsFolder == null)) {
            return List.of("ART\\ and MODELS\\ folders are unavailable because the TXX file has no parent folder.");
        }

        Path artFolder = configuredArtFolder != null ? configuredArtFolder : root.resolve("ART");
        Path modelsFolder = configuredModelsFolder != null ? configuredModelsFolder : root.resolve("MODELS");
        Set<String> missing = new LinkedHashSet<>();

        int textureTotal = Math.max(1, document.getTextures().size());
        for (int i = 0; i < document.getTextures().size(); i++) {
            TrackTexture texture = document.getTextures().get(i);
            progress("Loading texture " + texture.getName(), scaleProgress(i, textureTotal, 86, 90));
            hydrateTexture(document, texture, artFolder, "ART", missing);
        }

        int modelTotal = Math.max(1, document.getModels().size() + (document.getBackdrop() != null ? 1 : 0));
        for (int i = 0; i < document.getModels().size(); i++) {
            TrackModel model = document.getModels().get(i);
            progress("Loading model " + model.getName(), scaleProgress(i, modelTotal, 90, 94));
            hydrateModel(document, model, modelsFolder, artFolder, missing);
        }

        if (document.getBackdrop() != null) {
            progress("Loading backdrop model " + document.getBackdrop().getName(), 94);
            hydrateModel(document, document.getBackdrop(), modelsFolder, artFolder, missing);
        }

        return new ArrayList<>(missing);
    }

    private void hydrateTexture(
            TrackDocument document,
            TrackTexture texture,
            Path folder,
            String folderName,
            Set<String> missing) {
        if (texture.getName() == null || texture.getName().isBlank()) {
            return;
        }
        byte[] existing = texture.getData();
        if (existing != null
                && existing.length > 0
                && texture.getWidth() >= 1
                && texture.getHeight() >= 1) {
            return;
        }
        Path file = folder.resolve(stripRedundantFolderPrefix(texture.getName(), folderName)).normalize();
        if (!Files.exists(file)) {
            missing.add(folderName + "\\" + texture.getName());
            return;
        }
        try {
            byte[] data = Files.readAllBytes(file);
            texture.setData(data);
            if (data.length == 4096) {
                texture.setWidth(64);
                texture.setHeight(64);
            } else if (data.length == 65536) {
                texture.setWidth(256);
                texture.setHeight(256);
            }
            remapTexturePixelsToTrackPalette(document, folder, texture);
        } catch (IOException ex) {
            missing.add(folderName + "\\" + texture.getName() + " (" + ex.getMessage() + ")");
        }
    }

    private void hydrateModel(
            TrackDocument document,
            TrackModel model,
            Path modelsFolder,
            Path artFolder,
            Set<String> missing) {
        if (model.getName() == null || model.getName().isBlank()) {
            return;
        }
        Path file = modelsFolder.resolve(stripRedundantFolderPrefix(model.getName(), "MODELS")).normalize();
        if (!Files.exists(file)) {
            missing.add("MODELS\\" + model.getName());
            return;
        }
        try {
            model.setData(Files.readAllBytes(file));
            modelDecoder.decodeInto(model);
            registerModelTextures(document, model, artFolder, missing);
        } catch (IOException ex) {
            missing.add("MODELS\\" + model.getName() + " (" + ex.getMessage() + ")");
        }
    }

    private void registerModelTextures(
            TrackDocument document,
            TrackModel model,
            Path artFolder,
            Set<String> missing) {
        for (TrackModelPolygon polygon : model.getPolygons()) {
            if (polygon.textureName() != null && !polygon.textureName().isBlank()) {
                hydrateModelTexture(document, polygon.textureName(), artFolder, missing);
            }
        }
        for (String animatedTextureName : model.getAnimatedTextureNames()) {
            if (animatedTextureName != null && !animatedTextureName.isBlank()) {
                hydrateModelTexture(document, animatedTextureName, artFolder, missing);
            }
        }
    }

    private void hydrateModelTexture(
            TrackDocument document,
            String requestedName,
            Path artFolder,
            Set<String> missing) {
        TrackTexture texture = findOrCreateTexture(document.getModelTextures(), requestedName, true);
        hydrateTexture(document, texture, artFolder, "ART", missing);
    }

    private TrackTexture findOrCreateTexture(List<TrackTexture> textures, String textureName, boolean modelTexture) {
        String normalized = normalizeResourceKey(textureName);
        for (TrackTexture texture : textures) {
            if (normalizeResourceKey(texture.getName()).equals(normalized)) {
                return texture;
            }
        }
        TrackTexture texture = new TrackTexture();
        texture.setName(textureName);
        texture.setModelTexture(modelTexture);
        textures.add(texture);
        return texture;
    }

    private String normalizeResourceKey(String value) {
        return value == null ? "" : value.replace('/', '\\').trim().toUpperCase(Locale.ROOT);
    }

    private static void applyMtm2SystemPaletteSlots(byte[] rgb768) {
        if (rgb768 == null || rgb768.length != LEGACY_PALETTE_SIZE) {
            return;
        }
        for (int i = 0; i < MTM2_SYSTEM_PAL_RGB.length; i++) {
            int o = (246 + i) * 3;
            System.arraycopy(MTM2_SYSTEM_PAL_RGB[i], 0, rgb768, o, 3);
        }
    }

    private static String replaceTextureExtension(String textureName, String newExtensionWithDot) {
        if (textureName == null || textureName.isBlank()) {
            return newExtensionWithDot;
        }
        String n = textureName.replace('/', '\\').trim();
        int dot = n.lastIndexOf('.');
        if (dot < 0) {
            return n + newExtensionWithDot;
        }
        return n.substring(0, dot) + newExtensionWithDot;
    }

    private byte[] loadCompanionActPalette(Path artFolder, String textureName) {
        String actRelative = replaceTextureExtension(textureName, ".ACT");
        Path actPath = artFolder.resolve(stripRedundantFolderPrefix(actRelative, "ART")).normalize();
        if (!Files.exists(actPath)) {
            return DEFAULT_TEXTURE_PALETTE;
        }
        try {
            byte[] bytes = Files.readAllBytes(actPath);
            if (bytes.length >= LEGACY_PALETTE_SIZE) {
                return Arrays.copyOf(bytes, LEGACY_PALETTE_SIZE);
            }
        } catch (IOException ignored) {
        }
        return DEFAULT_TEXTURE_PALETTE;
    }

    private void remapTexturePixelsToTrackPalette(TrackDocument document, Path artFolder, TrackTexture texture) {
        byte[] target = document.getPalette().getActData();
        byte[] data = texture.getData();
        if (target == null
                || target.length < LEGACY_PALETTE_SIZE
                || data == null
                || texture.getWidth() < 1
                || texture.getHeight() < 1) {
            return;
        }
        byte[] source = loadCompanionActPalette(artFolder, texture.getName());
        byte[] pixelMap = new byte[256];
        for (int i = 0; i < 256; i++) {
            int sourceR = Byte.toUnsignedInt(source[i * 3]);
            int sourceG = Byte.toUnsignedInt(source[i * 3 + 1]);
            int sourceB = Byte.toUnsignedInt(source[i * 3 + 2]);
            int bestMatch = 0;
            int bestDistance = Integer.MAX_VALUE;
            for (int j = 0; j < LEGACY_RENDERABLE_PALETTE_COLORS; j++) {
                int dr = Byte.toUnsignedInt(target[j * 3]) - sourceR;
                int dg = Byte.toUnsignedInt(target[j * 3 + 1]) - sourceG;
                int db = Byte.toUnsignedInt(target[j * 3 + 2]) - sourceB;
                int distance = dr * dr + dg * dg + db * db;
                if (distance < bestDistance) {
                    bestDistance = distance;
                    bestMatch = j;
                }
            }
            pixelMap[i] = (byte) bestMatch;
        }
        for (int i = 0; i < data.length; i++) {
            data[i] = pixelMap[Byte.toUnsignedInt(data[i])];
        }
    }

    /**
     * Texture/model names in TXX sometimes include the ART\\ or MODELS\\ prefix even though resolution
     * already starts inside that folder; strip one or more redundant prefixes.
     */
    private static String stripRedundantFolderPrefix(String name, String folderName) {
        if (name == null || name.isBlank()) {
            return "";
        }
        String normalized = name.replace('/', '\\').trim();
        String prefix = folderName.toUpperCase(Locale.ROOT) + "\\";
        String upper = normalized.toUpperCase(Locale.ROOT);
        while (upper.startsWith(prefix)) {
            normalized = normalized.substring(prefix.length());
            upper = normalized.toUpperCase(Locale.ROOT);
        }
        return normalized;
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
