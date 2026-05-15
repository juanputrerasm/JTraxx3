package com.mtm2.jtraxx.io.sit;

import com.mtm2.jtraxx.domain.track.TrackTerrain;
import com.mtm2.jtraxx.app.TrackLoadPolicy;
import com.mtm2.jtraxx.app.LoadProgressListener;
import com.mtm2.jtraxx.app.TrackLoadResult;
import com.mtm2.jtraxx.domain.track.TrackDocument;
import com.mtm2.jtraxx.io.sit.SitTrackOriginDetector;
import com.mtm2.jtraxx.domain.track.TrackBox;
import com.mtm2.jtraxx.domain.track.TrackCourse;
import com.mtm2.jtraxx.domain.track.TrackCourseSegment;
import com.mtm2.jtraxx.domain.track.TrackGroundBox;
import com.mtm2.jtraxx.domain.track.TrackTexture;
import com.mtm2.jtraxx.domain.track.TrackTruck;
import com.mtm2.jtraxx.domain.track.TrackDocument.TrackType;
import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.EOFException;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * Loads TrackEd text `.SIT` tracks that reference sibling LEVELS and DATA folders.
 */
public final class TrackEdSitLoader {
    private static final int TERRAIN_SIZE = 256 * 256;
    private static final int LEGACY_PALETTE_SIZE = 256 * 3;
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

    private final LoadProgressListener progressListener;

    public TrackEdSitLoader() {
        this(LoadProgressListener.NONE);
    }

    public TrackEdSitLoader(LoadProgressListener progressListener) {
        this.progressListener = progressListener != null ? progressListener : LoadProgressListener.NONE;
    }

    public TrackLoadResult loadWithReport(Path sitPath) throws IOException {
        progress("Reading SIT file", 5);
        byte[] sitBytes = Files.readAllBytes(sitPath);
        if (indexOfTraxxBinary(sitBytes) >= 0) {
            throw new IOException("This SIT contains an embedded Traxx binary payload; open the exported TXX/POD instead.");
        }

        Path root = resolveTrackedRoot(sitPath);
        TrackDocument document = new TrackDocument();
        document.setSourceName(sitPath.getFileName().toString());
        document.setTrackOrigin(SitTrackOriginDetector.fromSitLines(iso8859Lines(sitBytes)));
        document.setVersionFlags(document.getVersionFlags() | 0x00000001);
        List<String> warnings = new ArrayList<>();

        try (BufferedReader sit = new BufferedReader(new InputStreamReader(
                new ByteArrayInputStream(sitBytes), StandardCharsets.ISO_8859_1))) {
            String lvlFile = readLine(sit).trim();
            if (lvlFile.isBlank()) {
                throw new IOException("SIT is missing the LVL filename on the first line.");
            }
            document.setPrefix(prefixFromLvlFileName(lvlFile));
            progress("Reading LVL file", 15);
            loadLvl(root, lvlFile, document, warnings);
            progress("Reading SIT metadata", 55);
            parseSitTail(sit, document);
            padTrucks(document);
        }
        progress("SIT track loaded", 95);
        return new TrackLoadResult(
                document,
                warnings,
                TrackLoadPolicy.editable(TrackLoadPolicy.SourceKind.SIT));
    }

    public static Path resolveTrackedRoot(Path sitPath) throws IOException {
        Path cur = sitPath.toAbsolutePath().normalize().getParent();
        while (cur != null) {
            if (Files.isDirectory(cur.resolve("LEVELS")) && Files.isDirectory(cur.resolve("DATA"))) {
                return cur;
            }
            cur = cur.getParent();
        }
        throw new IOException("Could not find LEVELS and DATA folders above " + sitPath);
    }

    private void loadLvl(Path root, String lvlFile, TrackDocument document, List<String> warnings) throws IOException {
        Path lvlPath = resolveCaseTolerant(root.resolve("LEVELS"), lvlFile);
        if (!Files.isRegularFile(lvlPath)) {
            throw new IOException("LEVELS file not found: " + lvlPath);
        }
        try (BufferedReader lvl = Files.newBufferedReader(lvlPath, StandardCharsets.ISO_8859_1)) {
            readLine(lvl);
            readLine(lvl);
            String rawFile = upper(readLine(lvl));
            readTerrainPayload(root.resolve("DATA"), rawFile, document, warnings);

            String clrFile = upper(readLine(lvl));
            Path clrPath = resolveCaseTolerant(root.resolve("DATA"), clrFile);
            document.getTerrain().setClrName(clrFile);
            document.getTerrain().setClrData(trimPayload(Files.readAllBytes(clrPath), TERRAIN_SIZE * 2, "CLR", clrPath));

            String actFile = upper(readLine(lvl));
            Path actPath = resolveCaseTolerant(root.resolve("DATA"), actFile);
            if (Files.isRegularFile(actPath)) {
                byte[] act = Arrays.copyOf(Files.readAllBytes(actPath), LEGACY_PALETTE_SIZE);
                applyMtm2SystemPaletteSlots(act);
                document.getPalette().setName(actFile);
                document.getPalette().setActData(act);
            } else {
                warnings.add("DATA\\" + actFile);
            }

            String texFile = upper(readLine(lvl));
            readTexFile(root.resolve("DATA"), texFile, document, warnings);

            for (int i = 0; i < 8; i++) {
                readLine(lvl);
            }
            String musicOrFogLine = readLine(lvl);
            String fogLine = readLine(lvl);
            String lteFile = upper(readLine(lvl));
            readOptionalBlob(root.resolve("DATA"), musicOrFogLine, document::setMusicData, warnings);
            readOptionalBlob(root.resolve("DATA"), fogLine, document::setFogFog, warnings);
            Path ltePath = resolveCaseTolerant(root.resolve("DATA"), lteFile);
            document.getTerrain().setLteName(lteFile);
            document.getTerrain().setLteData(trimPayload(Files.readAllBytes(ltePath), TERRAIN_SIZE * 7, "LTE", ltePath));
            TrackTerrain.applyBlobInference(
                    document.getTerrain(), document.getTerrain().getClrData(), document.getTerrain().getLteData());

            document.setSunVector(parseIntegerTriplet(readLine(lvl), document.getSunVector()));
            document.setShadowIntensity(atoiFirst(readLine(lvl)));
            document.setSunPosition(parseIntegerTriplet(readLine(lvl), document.getSunPosition()));
            document.setSunIntensity(atoiFirst(readLine(lvl)));
            document.setLevelValue(atoiFirst(readLine(lvl)));

            String maybeWater = lvl.readLine();
            while (maybeWater != null) {
                if ("!waterHeight".equals(maybeWater.trim())) {
                    document.setWaterLevel(atoiFirst(readLine(lvl)) / 4);
                    break;
                }
                maybeWater = lvl.readLine();
            }
        }
    }

    private void readTerrainPayload(Path dataFolder, String rawFile, TrackDocument document, List<String> warnings)
            throws IOException {
        Path rawPath = resolveCaseTolerant(dataFolder, rawFile);
        document.getTerrain().setRawName(rawFile);
        document.getTerrain().setRawData(trimPayload(Files.readAllBytes(rawPath), TERRAIN_SIZE, "RAW", rawPath));

        String stem = stripExtension(rawFile);
        Path ra0Path = resolveCaseTolerant(dataFolder, stem + ".RA0");
        Path ra1Path = resolveCaseTolerant(dataFolder, stem + ".RA1");
        Path cl0Path = resolveCaseTolerant(dataFolder, stem + ".CL0");
        if (Files.isRegularFile(ra0Path) && Files.isRegularFile(ra1Path) && Files.isRegularFile(cl0Path)) {
            rebuildGroundBoxes(
                    document,
                    trimPayload(Files.readAllBytes(ra0Path), TERRAIN_SIZE, "RA0", ra0Path),
                    trimPayload(Files.readAllBytes(ra1Path), TERRAIN_SIZE, "RA1", ra1Path),
                    trimPayload(Files.readAllBytes(cl0Path), TERRAIN_SIZE * 12, "CL0", cl0Path));
        } else {
            warnings.add("DATA\\" + stem + ".RA0/.RA1/.CL0");
        }
    }

    private void readTexFile(Path dataFolder, String texFile, TrackDocument document, List<String> warnings)
            throws IOException {
        Path texPath = resolveCaseTolerant(dataFolder, texFile);
        if (!Files.isRegularFile(texPath)) {
            warnings.add("DATA\\" + texFile);
            return;
        }
        try (BufferedReader tex = Files.newBufferedReader(texPath, StandardCharsets.ISO_8859_1)) {
            int count = atoiFirst(readLine(tex));
            for (int i = 0; i < count; i++) {
                TrackTexture texture = new TrackTexture();
                texture.setName(upper(readLine(tex)).trim());
                texture.setWidth(64);
                texture.setHeight(64);
                document.getTextures().add(texture);
            }
        }

        Path ttyPath = resolveCaseTolerant(dataFolder, replaceExtension(texFile, ".TTY"));
        if (!Files.isRegularFile(ttyPath)) {
            warnings.add("DATA\\" + replaceExtension(texFile, ".TTY"));
            return;
        }
        try (BufferedReader tty = Files.newBufferedReader(ttyPath, StandardCharsets.ISO_8859_1)) {
            int count = atoiFirst(readLine(tty));
            for (int i = 0; i < count; i++) {
                String line = upper(readLine(tty));
                int comma = line.indexOf(',');
                if (comma < 0) {
                    continue;
                }
                String name = line.substring(0, comma).trim();
                int value = atoiFirst(line.substring(comma + 1));
                findTexture(document, name).ifPresent(texture -> {
                    texture.setType(value / 100);
                    texture.setDepth(value % 100);
                });
            }
        }
    }

    private void parseSitTail(BufferedReader sit, TrackDocument document) throws IOException {
        readUntilLineIs(sit, "!Race Track Name");
        document.setTrackName(applyTrackNameSuffix(readLine(sit)));

        readUntilLineIs(sit, "Race Track Locale");
        document.setLocaleName(readLine(sit).trim());

        readUntilLineIs(sit, "Track Race Type");
        document.setTrackType(TrackType.fromLegacyValue(atoiFirst(readLine(sit))));

        while (true) {
            String line = readLine(sit);
            if ("*** Your Truck (Not used anymore) ***".equals(line)) {
                break;
            }
            if ("!ambient sound,track length,weather mask".equals(line)) {
                String value = readLine(sit);
                document.setAmbientSound(atoiFirst(value));
                String[] parts = value.split(",");
                if (parts.length >= 3) {
                    document.setWeatherMask(atoiFirst(parts[2]));
                }
            }
        }

        document.getTrucks().clear();
        document.getTrucks().add(readTruckSlot(sit, false));

        readUntilLineIs(sit, "*** Vehicles ***");
        int vehicleCount = atoiFirst(readLine(sit));
        for (int i = 0; i < vehicleCount; i++) {
            skipStarSeparator(sit);
            document.getTrucks().add(readTruckSlot(sit, true));
        }

        readUntilLineIs(sit, "*** Boxes ***");
        parseBoxes(sit, document);
        readUntilLineIs(sit, "*** Course ***");
        readLine(sit);
        int mainSegments = atoiFirst(readLine(sit));
        parseCourseSegments(sit, document.getPrimaryCourse(), mainSegments);

        if (readUntilLineIsOptional(sit, "@*********** Extended Course Definitions *************")) {
            int extendedCount = Math.min(4, atoiFirst(readLine(sit)));
            for (int i = 0; i < extendedCount; i++) {
                readLine(sit);
                int segmentCount = atoiFirst(readLine(sit));
                if (segmentCount > 0) {
                    TrackCourse course = new TrackCourse();
                    parseCourseSegments(sit, course, segmentCount);
                    document.getExtendedCourses().add(course);
                }
            }
        }

        if (readUntilLineIsOptional(sit, "*** Stadium ***")) {
            readLine(sit);
            String arena = readLine(sit).trim();
            String[] parts = arena.split(",");
            if (parts.length >= 4) {
                document.getArena().setArena(true);
                document.getArena().setX(atoiFirst(parts[0]));
                document.getArena().setY(atoiFirst(parts[1]));
                document.getArena().setSx(atoiFirst(parts[2]));
                document.getArena().setSy(atoiFirst(parts[3]));
            }
        }
    }

    private void parseBoxes(BufferedReader sit, TrackDocument document) throws IOException {
        int count = atoiFirst(readLine(sit));
        int checkpoint = 0;
        document.getBoxes().clear();
        for (int i = 0; i < count; i++) {
            skipStarSeparator(sit);
            readLine(sit);
            int[] position = parseLegacyIpos(readLine(sit));
            readLine(sit);
            float[] angles = parseTripleFloat(readLine(sit));
            String dimensionKind = readLine(sit).trim();
            int length = 64;
            int width = 64;
            int height = 64;
            String modelName = "";
            if ("model".equalsIgnoreCase(dimensionKind)) {
                modelName = upper(readLine(sit)).trim();
            } else if ("length,width,height".equalsIgnoreCase(dimensionKind)) {
                readLine(sit);
                int[] dimensions = parseTripleInt(readLine(sit));
                length = dimensions[0];
                width = dimensions[1];
                height = dimensions[2];
            } else {
                readLine(sit);
            }
            readLine(sit);
            float mass = parseFloat(readLine(sit));
            readLine(sit);
            float[] bvel = parseTripleFloat(readLine(sit));
            readLine(sit);
            float[] pqr = parseTripleFloat(readLine(sit));
            readLine(sit);
            String typeFlags = readLine(sit);
            int type = atoiFirst(typeFlags);
            int flags = atoiSecondCommaInt(typeFlags);
            readLine(sit);
            int priority = atoiFirst(readLine(sit));

            TrackBox box = new TrackBox();
            box.setPosition(position);
            box.setTheta(angles[0]);
            box.setPhi(angles[1]);
            box.setPsi(angles[2]);
            box.setLength(length);
            box.setWidth(width);
            box.setHeight(height);
            box.setMass(mass);
            box.setBvel(bvel);
            box.setP(pqr[0]);
            box.setQ(pqr[1]);
            box.setR(pqr[2]);
            box.setType(type);
            box.setFlags(flags);
            box.setPriority(priority);
            box.setCheckpointSequence(type == 6 ? checkpoint++ : 0);
            box.setModelName(modelName);
            document.getBoxes().add(box);
        }
    }

    private TrackTruck readTruckSlot(BufferedReader sit, boolean aiSlot) throws IOException {
        readLine(sit);
        TrackTruck truck = new TrackTruck();
        truck.setName(readLine(sit).trim());
        readLine(sit);
        truck.setPosition(parseLegacyIpos(readLine(sit)));
        readLine(sit);
        readLine(sit);
        readLine(sit);
        float[] angles = parseTripleFloat(readLine(sit));
        truck.setTheta(angles[0]);
        truck.setPhi(angles[1]);
        truck.setPsi(angles[2]);
        if (aiSlot) {
            while (!readLine(sit).startsWith("!ap.courseToFollow")) {
                // Skip AI parameters until course reference.
            }
            truck.setCourse(atoiFirst(readLine(sit)));
        }
        return truck;
    }

    private void parseCourseSegments(BufferedReader sit, TrackCourse course, int count) throws IOException {
        course.getSegments().clear();
        for (int i = 0; i < count; i++) {
            skipStarSeparator(sit);
            readLine(sit);
            readLine(sit);
            readLine(sit);
            int[] start = parseLegacyIpos(readLine(sit));
            readLine(sit);
            int[] end = parseLegacyIpos(readLine(sit));
            readLine(sit);
            readLine(sit);
            readLine(sit);
            String speedWidth = readLine(sit);

            TrackCourseSegment segment = new TrackCourseSegment();
            segment.setStart(start);
            segment.setEnd(end);
            segment.setSpeedLimit(atoiFirst(speedWidth));
            segment.setTrackWidth(atoiSecondCommaInt(speedWidth));
            course.getSegments().add(segment);
        }
    }

    private void rebuildGroundBoxes(TrackDocument document, byte[] ra0, byte[] ra1, byte[] cl0) {
        document.getGroundBoxes().clear();
        for (int p = 0; p < TERRAIN_SIZE; p++) {
            int upper = Byte.toUnsignedInt(ra1[p]);
            if (upper <= 0) {
                continue;
            }
            int x = p & 0xFF;
            int y = p >>> 8;
            TrackGroundBox box = new TrackGroundBox();
            box.setX(x);
            box.setY(y);
            box.setWidth(1);
            box.setHeight(1);
            box.setLower(Byte.toUnsignedInt(ra0[p]));
            box.setUpper(upper);
            int[] faceTexture = new int[6];
            int base = p * 12;
            for (int i = 0; i < faceTexture.length; i++) {
                int offset = base + i * 2;
                faceTexture[i] = Byte.toUnsignedInt(cl0[offset]) | (Byte.toUnsignedInt(cl0[offset + 1]) << 8);
            }
            box.setFaceTexture(faceTexture);
            box.setMidX((x << 6) + 32);
            box.setMidY((y << 6) + 32);
            box.setMidZ((box.getLower() + box.getUpper()) >> 1);
            document.getGroundBoxes().add(box);
        }
    }

    private static void readOptionalBlob(Path folder, String name, BlobConsumer consumer, List<String> warnings) {
        String normalized = upper(name).trim();
        if (normalized.isBlank() || "NONE".equals(normalized) || "NULL".equals(normalized)) {
            return;
        }
        Path path = resolveCaseTolerant(folder, normalized);
        if (!Files.isRegularFile(path)) {
            warnings.add("DATA\\" + normalized);
            return;
        }
        try {
            consumer.accept(Files.readAllBytes(path));
        } catch (IOException ex) {
            warnings.add("DATA\\" + normalized + " (" + ex.getMessage() + ")");
        }
    }

    private static byte[] trimPayload(byte[] data, int length, String label, Path path) throws IOException {
        if (data.length < length) {
            throw new IOException(label + " too small: " + path);
        }
        return data.length == length ? data : Arrays.copyOf(data, length);
    }

    private static Path resolveCaseTolerant(Path folder, String name) {
        Path direct = folder.resolve(name);
        if (Files.exists(direct)) {
            return direct;
        }
        try (var stream = Files.list(folder)) {
            String normalized = name.replace('/', '\\').toUpperCase(Locale.ROOT);
            return stream
                    .filter(path -> path.getFileName().toString().replace('/', '\\').toUpperCase(Locale.ROOT).equals(normalized))
                    .findFirst()
                    .orElse(direct);
        } catch (IOException ex) {
            return direct;
        }
    }

    private static java.util.Optional<TrackTexture> findTexture(TrackDocument document, String name) {
        String normalized = upper(name).trim();
        return document.getTextures().stream()
                .filter(texture -> upper(texture.getName()).trim().equals(normalized))
                .findFirst();
    }

    private static String prefixFromLvlFileName(String lvlFile) {
        String base = stripExtension(lvlFile).toUpperCase(Locale.ROOT);
        return base.substring(0, Math.min(7, base.length())) + "2";
    }

    private static String applyTrackNameSuffix(String rawName) {
        String value = rawName.trim();
        return value.length() < 31 ? value + "2" : value.substring(0, 30) + "2";
    }

    private static String stripExtension(String name) {
        int dot = name.lastIndexOf('.');
        return dot >= 0 ? name.substring(0, dot) : name;
    }

    private static String replaceExtension(String name, String extension) {
        return stripExtension(name) + extension;
    }

    private static int[] parseLegacyIpos(String line) {
        String[] parts = line.split(",");
        int x = 2 * (int) Double.parseDouble(parts[0].trim());
        if (x < 0) {
            x += 16384;
        }
        int z = (int) (Double.parseDouble(parts[1].trim()) / 2.0);
        int y = 2 * (int) Double.parseDouble(parts[2].trim());
        if (y < 0) {
            y += 16384;
        }
        return new int[] { x, y, z };
    }

    private static int[] parseIntegerTriplet(String line, int[] fallback) {
        try {
            return parseTripleInt(line);
        } catch (Exception ex) {
            return fallback;
        }
    }

    private static int[] parseTripleInt(String line) {
        String[] parts = line.split(",");
        return new int[] { atoiFirst(parts[0]), atoiFirst(parts[1]), atoiFirst(parts[2]) };
    }

    private static float[] parseTripleFloat(String line) {
        String[] parts = line.split(",");
        return new float[] { parseFloat(parts[0]), parseFloat(parts[1]), parseFloat(parts[2]) };
    }

    private static float parseFloat(String value) {
        return (float) Double.parseDouble(value.trim());
    }

    private static int atoiFirst(String value) {
        String text = value.trim();
        int end = 0;
        while (end < text.length() && "-0123456789.".indexOf(text.charAt(end)) >= 0) {
            end++;
        }
        return end == 0 ? 0 : (int) Double.parseDouble(text.substring(0, end));
    }

    private static int atoiSecondCommaInt(String line) {
        int comma = line.indexOf(',');
        return comma < 0 ? 0 : atoiFirst(line.substring(comma + 1));
    }

    private static void padTrucks(TrackDocument document) {
        while (document.getTrucks().size() < 9) {
            document.getTrucks().add(new TrackTruck());
        }
    }

    private static void skipStarSeparator(BufferedReader reader) throws IOException {
        while (!readLine(reader).startsWith("********")) {
            // Skip section detail until the next legacy star separator.
        }
    }

    private static void readUntilLineIs(BufferedReader reader, String expected) throws IOException {
        if (!readUntilLineIsOptional(reader, expected)) {
            throw new EOFException("Expected SIT line: " + expected);
        }
    }

    private static boolean readUntilLineIsOptional(BufferedReader reader, String expected) throws IOException {
        String line;
        while ((line = reader.readLine()) != null) {
            if (expected.equals(line)) {
                return true;
            }
        }
        return false;
    }

    private static String readLine(BufferedReader reader) throws IOException {
        String line = reader.readLine();
        if (line == null) {
            throw new EOFException("Unexpected end of SIT/LVL text");
        }
        return line;
    }

    private static String upper(String value) {
        return value == null ? "" : value.trim().toUpperCase(Locale.ROOT);
    }

    private static List<String> iso8859Lines(byte[] data) {
        String text = new String(data, StandardCharsets.ISO_8859_1);
        return Arrays.stream(text.split("\n", -1))
                .map(line -> line.endsWith("\r") ? line.substring(0, line.length() - 1) : line)
                .toList();
    }

    private static int indexOfTraxxBinary(byte[] bytes) {
        if (bytes == null || bytes.length < 7) {
            return -1;
        }
        for (int i = 0; i <= bytes.length - 7; i++) {
            if (bytes[i] == 'T'
                    && bytes[i + 1] == 'R'
                    && bytes[i + 2] == 'A'
                    && bytes[i + 3] == 'X'
                    && bytes[i + 4] == 'X'
                    && bytes[i + 5] == 'V'
                    && (bytes[i + 6] == '1' || bytes[i + 6] == '2')) {
                return i;
            }
        }
        return -1;
    }

    private static void applyMtm2SystemPaletteSlots(byte[] rgb768) {
        if (rgb768 == null || rgb768.length != LEGACY_PALETTE_SIZE) {
            return;
        }
        for (int i = 0; i < MTM2_SYSTEM_PAL_RGB.length; i++) {
            int offset = (246 + i) * 3;
            System.arraycopy(MTM2_SYSTEM_PAL_RGB[i], 0, rgb768, offset, 3);
        }
    }

    private void progress(String message, int percent) {
        progressListener.onProgress(message, percent);
    }

    @FunctionalInterface
    private interface BlobConsumer {
        void accept(byte[] data) throws IOException;
    }
}


