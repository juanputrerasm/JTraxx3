package com.mtm2.jtraxx.io.sit;

import com.mtm2.jtraxx.domain.track.TrackTerrain;
import com.mtm2.jtraxx.app.LoadProgressListener;
import com.mtm2.jtraxx.domain.track.TrackDocument;
import com.mtm2.jtraxx.domain.track.TrackBox;
import com.mtm2.jtraxx.domain.track.TrackBoxObjectType;
import com.mtm2.jtraxx.domain.track.TrackCourse;
import com.mtm2.jtraxx.domain.track.TrackCourseSegment;
import com.mtm2.jtraxx.domain.track.TrackTruck;
import com.mtm2.jtraxx.domain.track.TrackDocument.TrackType;
import com.mtm2.jtraxx.io.sit.SitTrackOriginDetector;
import com.mtm2.jtraxx.io.pod.PodArchive;
import com.mtm2.jtraxx.io.podtrack.PodModelAssetLoader;
import com.mtm2.jtraxx.io.raw.GroundBoxLayerLoader;
import com.mtm2.jtraxx.io.tex.TexTextureListLoader;
import com.mtm2.jtraxx.io.trk.RaceTrackLayerLoader;
import com.mtm2.jtraxx.io.tty.TtyMetadataLoader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * Loads .SIT entries embedded in POD archives.
 */
public final class PodSitTrackLoader {
    private final LoadProgressListener progressListener;
    private final GroundBoxLayerLoader groundBoxLayerLoader;
    private final PodModelAssetLoader modelAssetLoader;
    private final RaceTrackLayerLoader raceTrackLayerLoader;
    private final TexTextureListLoader texTextureListLoader;
    private final TtyMetadataLoader ttyMetadataLoader;

    public PodSitTrackLoader(
            LoadProgressListener progressListener,
            GroundBoxLayerLoader groundBoxLayerLoader,
            PodModelAssetLoader modelAssetLoader,
            TexTextureListLoader texTextureListLoader,
            TtyMetadataLoader ttyMetadataLoader) {
        this.progressListener = progressListener != null ? progressListener : LoadProgressListener.NONE;
        this.groundBoxLayerLoader =
                groundBoxLayerLoader != null ? groundBoxLayerLoader : new GroundBoxLayerLoader(this.progressListener);
        this.modelAssetLoader = modelAssetLoader;
        this.raceTrackLayerLoader = new RaceTrackLayerLoader();
        this.texTextureListLoader =
                texTextureListLoader != null ? texTextureListLoader : new TexTextureListLoader(this.progressListener);
        this.ttyMetadataLoader = ttyMetadataLoader != null ? ttyMetadataLoader : new TtyMetadataLoader();
    }

    public void load(TrackDocument document, PodArchive archive, PodArchive.Entry sitEntry) throws IOException {
        List<String> lines = toLines(archive.getEntryBytes(sitEntry));
        if (lines.isEmpty()) {
            throw new IOException("SIT entry is empty: " + sitEntry.name());
        }

        document.setTrackOrigin(SitTrackOriginDetector.fromSitLines(lines));

        String lvlName = upper(lines.get(0));
        document.setPrefix(prefixFromName(lvlName));

        archive.findEntry(lvlName)
                .or(() -> archive.findEntryByTitle(lvlName))
                .ifPresent(entry -> parseLvl(document, archive, entry));

        readValueAfterLabel(lines, "!Race Track Name").ifPresent(document::setTrackName);
        readValueAfterLabel(lines, "Race Track Locale").ifPresent(document::setLocaleName);
        readValueAfterLabel(lines, "Track Race Type")
                .map(Integer::parseInt)
                .map(TrackType::fromLegacyValue)
                .ifPresent(document::setTrackType);

        readValueAfterLabel(lines, "Track Logo .BMP file")
                .map(this::upper)
                .flatMap(archive::findEntryByTitle)
                .map(archive::getEntryBytes)
                .ifPresent(document::setSmallBitmap);
        readValueAfterLabel(lines, "Track Map .BMP file")
                .map(this::upper)
                .flatMap(archive::findEntryByTitle)
                .map(archive::getEntryBytes)
                .ifPresent(document::setLargeBitmap);

        int ambientIndex = indexOfLine(lines, "!ambient sound,track length,weather mask");
        if (ambientIndex >= 0 && ambientIndex + 1 < lines.size()) {
            String[] parts = lines.get(ambientIndex + 1).split(",", -1);
            if (parts.length >= 3) {
                document.setVersionFlags(document.getVersionFlags() | 0x00000001);
                document.setAmbientSound(parseInt(parts[0], document.getAmbientSound()));
                document.setWeatherMask(parseInt(parts[2], document.getWeatherMask()));
            }
        }

        progress("Reading truck definitions", 55);
        parsePrimaryTruck(document, lines);
        parseVehicles(document, lines);
        progress("Reading ramp boxes", 65);
        parseRamps(document, archive, lines);
        progress("Reading box objects", 72);
        parseBoxes(document, archive, lines);
        progress("Reading courses", 82);
        parseCourses(document, lines);
        progress("Reading stadium data", 88);
        parseStadium(document, archive, lines);
        progress("Reading backdrop", 92);
        parseBackdrop(document, archive, lines);
    }

    private void parseLvl(TrackDocument document, PodArchive archive, PodArchive.Entry lvlEntry) {
        progress("Reading level data", 18);
        List<String> lines = toLines(archive.getEntryBytes(lvlEntry));
        if (lines.size() < 22) {
            return;
        }

        resolveByTitle(archive, lines.get(1)).map(archive::getEntryBytes).ifPresent(document::setTextData);

        resolveDataEntry(archive, lines.get(2)).ifPresent(entry -> {
            document.getTerrain().setRawName(upper(lines.get(2)));
            document.getTerrain().setRawData(archive.getEntryBytes(entry));
        });
        resolveByTitle(archive, lines.get(3)).ifPresent(entry -> {
            document.getTerrain().setClrName(upper(lines.get(3)));
            document.getTerrain().setClrData(archive.getEntryBytes(entry));
        });
        resolveByTitle(archive, lines.get(4)).ifPresent(entry -> {
            document.getPalette().setName(entry.name());
            document.getPalette().setActData(archive.getEntryBytes(entry));
            String fogMapName = upper(entry.name().replace(".ACT", ".MAP"));
            archive.findEntry("FOG\\" + fogMapName.substring(fogMapName.lastIndexOf('\\') + 1))
                    .or(() -> archive.findEntryByTitle(fogMapName))
                    .map(archive::getEntryBytes)
                    .ifPresent(document::setFogMap);
        });

        progress("Reading terrain and palette", 28);
        resolveByTitle(archive, lines.get(5)).ifPresent(entry -> texTextureListLoader.load(document, archive, entry));
        String ttyName = upper(lines.get(5)).replace(".TEX", ".TTY");
        resolveByTitle(archive, ttyName)
                .map(archive::getEntryBytes)
                .ifPresent(bytes -> ttyMetadataLoader.load(document, bytes));

        resolveByTitle(archive, lines.get(14)).map(archive::getEntryBytes).ifPresent(document::setMusicData);
        resolveByTitle(archive, lines.get(15)).map(archive::getEntryBytes).ifPresent(document::setFogFog);
        resolveByTitle(archive, lines.get(16)).ifPresent(entry -> {
            document.getTerrain().setLteName(upper(lines.get(16)));
            document.getTerrain().setLteData(archive.getEntryBytes(entry));
        });

        document.setSunVector(parseIntegerTriplet(lines.get(17), document.getSunVector()));
        document.setShadowIntensity(parseInt(lines.get(18), document.getShadowIntensity()));
        document.setSunPosition(parseIntegerTriplet(lines.get(19), document.getSunPosition()));
        document.setSunIntensity(parseInt(lines.get(20), document.getSunIntensity()));
        document.setLevelValue(parseInt(lines.get(21), document.getLevelValue()));

        int waterIndex = indexOfLine(lines, "!waterHeight");
        if (waterIndex >= 0 && waterIndex + 1 < lines.size()) {
            document.setWaterLevel(parseInt(lines.get(waterIndex + 1), document.getWaterLevel()) / 4);
        }

        TrackTerrain.applyBlobInference(
                document.getTerrain(),
                document.getTerrain().getClrData(),
                document.getTerrain().getLteData());

        groundBoxLayerLoader.load(document, archive, lines.get(2));
        raceTrackLayerLoader.load(document, archive, lines.get(2));
    }

    private void parsePrimaryTruck(TrackDocument document, List<String> lines) {
        int start = indexOfLine(lines, "*** Your Truck (Not used anymore) ***");
        if (start < 0) {
            return;
        }
        TrackTruck truck = new TrackTruck();
        parseTruckBlock(document, lines, start + 1, truck, false);
        document.getTrucks().add(truck);
    }

    private void parseVehicles(TrackDocument document, List<String> lines) {
        int section = indexOfLine(lines, "*** Vehicles ***");
        if (section < 0 || section + 1 >= lines.size()) {
            return;
        }
        int nVehicles = parseInt(lines.get(section + 1), 0);
        int cursor = section + 2;
        for (int i = 0; i < nVehicles; i++) {
            cursor = nextBlockStart(lines, cursor);
            if (cursor < 0) {
                return;
            }
            TrackTruck truck = new TrackTruck();
            parseTruckBlock(document, lines, cursor, truck, true);
            document.getTrucks().add(truck);
            cursor++;
        }
    }

    private void parseTruckBlock(
            TrackDocument document, List<String> lines, int blockStart, TrackTruck truck, boolean includeCourse) {
        int truckFileLabel = indexOfLine(lines, "truckFile", blockStart);
        if (truckFileLabel >= 0 && truckFileLabel + 1 < lines.size()) {
            truck.setName(lines.get(truckFileLabel + 1));
        }
        int iposLabel = indexOfLine(lines, "ipos", blockStart);
        if (iposLabel >= 0 && iposLabel + 1 < lines.size()) {
            truck.setPosition(parseLegacyWorldTriplet(document, lines.get(iposLabel + 1)));
        }
        int angleLabel = indexOfLine(lines, "theta,phi,psi", blockStart);
        if (angleLabel >= 0 && angleLabel + 1 < lines.size()) {
            float[] angles = parseFloatTriplet(lines.get(angleLabel + 1));
            truck.setTheta(angles[0]);
            truck.setPhi(angles[1]);
            truck.setPsi(angles[2]);
        }
        if (includeCourse) {
            int courseLabel = indexOfLinePrefix(lines, "!ap.courseToFollow", blockStart);
            if (courseLabel >= 0 && courseLabel + 1 < lines.size()) {
                truck.setCourse(parseInt(lines.get(courseLabel + 1), 0));
            }
        }
    }

    private void parseRamps(TrackDocument document, PodArchive archive, List<String> lines) {
        int section = indexOfLine(lines, "*** Ramps ***");
        if (section < 0 || section + 1 >= lines.size()) {
            return;
        }
        int count = parseInt(lines.get(section + 1), 0);
        parseBoxSection(document, archive, lines, section + 2, count, true);
    }

    private void parseBoxes(TrackDocument document, PodArchive archive, List<String> lines) {
        int section = indexOfLine(lines, "*** Boxes ***");
        if (section < 0 || section + 1 >= lines.size()) {
            return;
        }
        int count = parseInt(lines.get(section + 1), 0);
        parseBoxSection(document, archive, lines, section + 2, count, false);
    }

    private void parseBoxSection(
            TrackDocument document,
            PodArchive archive,
            List<String> lines,
            int startCursor,
            int count,
            boolean ramps) {
        int checkpointSequence = 0;
        int cursor = startCursor;
        for (int i = 0; i < count; i++) {
            cursor = nextBlockStart(lines, cursor);
            if (cursor < 0) {
                return;
            }
            TrackBox box = new TrackBox();
            int iposLabel = indexOfLine(lines, "ipos", cursor);
            if (iposLabel >= 0 && iposLabel + 1 < lines.size()) {
                int[] position = parseLegacyWorldTriplet(document, lines.get(iposLabel + 1));
                box.setPosition(position);
                box.setzFraction(parseLegacyZFraction(document, lines.get(iposLabel + 1), position[2]));
            }
            int anglesLabel = indexOfLine(lines, "theta,phi,psi", cursor);
            if (anglesLabel >= 0 && anglesLabel + 1 < lines.size()) {
                float[] angles = parseFloatTriplet(lines.get(anglesLabel + 1));
                box.setTheta(angles[0]);
                box.setPhi(angles[1]);
                box.setPsi(angles[2]);
            }

            int modelLabel = indexOfLine(lines, "model", cursor);
            int dimensionsLabel = indexOfLine(lines, "length,width,height", cursor);
            if (modelLabel >= 0 && modelLabel + 1 < lines.size() && (dimensionsLabel < 0 || modelLabel < dimensionsLabel)) {
                String modelName = upper(lines.get(modelLabel + 1));
                box.setModelName(modelName);
                modelAssetLoader.hydrateModelStub(document, archive, modelName, false);
            } else if (dimensionsLabel >= 0 && dimensionsLabel + 1 < lines.size()) {
                float[] size = parseFloatTriplet(lines.get(dimensionsLabel + 1));
                box.setLength((int) size[0]);
                box.setWidth((int) size[1]);
                box.setHeight((int) size[2]);
            }

            int massLabel = indexOfLine(lines, "mass", cursor);
            if (massLabel >= 0 && massLabel + 1 < lines.size()) {
                box.setMass(parseFloat(lines.get(massLabel + 1), 0f));
            }
            int bvelLabel = indexOfLine(lines, "bvel", cursor);
            if (bvelLabel >= 0 && bvelLabel + 1 < lines.size()) {
                float[] raw = parseFloatTriplet(lines.get(bvelLabel + 1));
                box.setBvel(new float[] { raw[0], raw[2], raw[1] });
            }
            int pqrLabel = indexOfLine(lines, "p,q,r", cursor);
            if (pqrLabel >= 0 && pqrLabel + 1 < lines.size()) {
                float[] pqr = parseFloatTriplet(lines.get(pqrLabel + 1));
                box.setP(pqr[0]);
                box.setQ(pqr[1]);
                box.setR(pqr[2]);
            }

            if (ramps) {
                box.setType(TrackBoxObjectType.TYPE_RAMP);
            } else {
                int typeFlagsLabel = indexOfLine(lines, "!type,flags", cursor);
                if (typeFlagsLabel >= 0 && typeFlagsLabel + 1 < lines.size()) {
                    String[] parts = lines.get(typeFlagsLabel + 1).split(",", -1);
                    box.setType(parts.length > 0 ? parseInt(parts[0], 0) : 0);
                    box.setFlags(parts.length > 1 ? parseInt(parts[1], 0) : 0);
                    if (box.getType() == 6) {
                        box.setCheckpointSequence(checkpointSequence++);
                    }
                }
                int priorityLabel = indexOfLine(lines, "priority", cursor);
                if (priorityLabel >= 0 && priorityLabel + 1 < lines.size()) {
                    box.setPriority(parseInt(lines.get(priorityLabel + 1), 0));
                }
            }
            document.getBoxes().add(box);
            cursor++;
        }
    }

    private void parseCourses(TrackDocument document, List<String> lines) {
        int courseSection = indexOfLine(lines, "*** Course ***");
        if (courseSection >= 0 && courseSection + 2 < lines.size()) {
            int primaryCount = parseLeadingInt(lines.get(courseSection + 2), 0);
            parseCourseBlocks(document, lines, courseSection + 3, primaryCount, document.getPrimaryCourse());
        }

        int extSection = indexOfLine(lines, "@*********** Extended Course Definitions *************");
        if (extSection < 0 || extSection + 1 >= lines.size()) {
            return;
        }

        int cursor = extSection + 2;
        int nextCourses = parseInt(lines.get(extSection + 1), 0);
        for (int i = 0; i < nextCourses && cursor < lines.size(); i++) {
            TrackCourse course = new TrackCourse();
            if (cursor + 1 >= lines.size()) {
                break;
            }
            int count = parseLeadingInt(lines.get(cursor + 1), 0);
            cursor = parseCourseBlocks(document, lines, cursor + 2, count, course);
            if (!course.getSegments().isEmpty()) {
                document.getExtendedCourses().add(course);
            }
        }
    }

    private int parseCourseBlocks(TrackDocument document, List<String> lines, int startCursor, int count, TrackCourse course) {
        int cursor = startCursor;
        for (int i = 0; i < count; i++) {
            cursor = nextBlockStart(lines, cursor);
            if (cursor < 0) {
                return lines.size();
            }
            TrackCourseSegment segment = new TrackCourseSegment();
            int cstartLabel = indexOfLine(lines, "cstart", cursor);
            if (cstartLabel >= 0 && cstartLabel + 1 < lines.size()) {
                segment.setStart(parseLegacyWorldTriplet(document, lines.get(cstartLabel + 1)));
            }
            int cendLabel = indexOfLine(lines, "cend", cursor);
            if (cendLabel >= 0 && cendLabel + 1 < lines.size()) {
                segment.setEnd(parseLegacyWorldTriplet(document, lines.get(cendLabel + 1)));
            }
            int speedWidthLabel = indexOfLine(lines, "&cSpeedLimit,cTrackWidth", cursor);
            if (speedWidthLabel >= 0 && speedWidthLabel + 1 < lines.size()) {
                String[] parts = lines.get(speedWidthLabel + 1).split(",", -1);
                segment.setSpeedLimit(parts.length > 0 ? (int) parseFloat(parts[0], 0f) : 0);
                segment.setTrackWidth(parts.length > 1 ? (int) parseFloat(parts[1], 0f) : 0);
            }
            course.getSegments().add(segment);
            cursor++;
        }
        return cursor;
    }

    private void parseStadium(TrackDocument document, PodArchive archive, List<String> lines) {
        int section = indexOfLine(lines, "*** Stadium ***");
        if (section < 0 || section + 2 >= lines.size()) {
            return;
        }
        String header = lines.get(section + 1);
        String value = lines.get(section + 2);
        if (header.startsWith("!stadiumFlag") || header.startsWith("stadiumFlag")) {
            String[] parts = value.split(",", -1);
            if (parts.length > 0 && parseInt(parts[0], 0) != 0) {
                document.getArena().setArena(true);
                if (parts.length >= 5) {
                    document.getArena().setX(parseInt(parts[1], document.getArena().getX()));
                    document.getArena().setY(parseInt(parts[2], document.getArena().getY()));
                    document.getArena().setSx(parseInt(parts[3], document.getArena().getSx()));
                    document.getArena().setSy(parseInt(parts[4], document.getArena().getSy()));
                }
                if (parts.length >= 6) {
                    document.setBackdrop(modelAssetLoader.hydrateModelStub(document, archive, upper(parts[5]), true));
                } else if (parts.length >= 2) {
                    document.setBackdrop(modelAssetLoader.hydrateModelStub(document, archive, upper(parts[1]), true));
                }
            }
        }
    }

    private void parseBackdrop(TrackDocument document, PodArchive archive, List<String> lines) {
        if (document.getArena().isArena()) {
            return;
        }
        int section = indexOfLine(lines, "*** Backdrop ***");
        if (section < 0 || section + 4 >= lines.size()) {
            return;
        }
        String countLine = lines.get(section + 2);
        int comma = countLine.indexOf(',');
        int backdropCount = comma >= 0 ? parseInt(countLine.substring(comma + 1), 0) : 0;
        if (backdropCount < 1) {
            return;
        }
        String modelName = upper(lines.get(section + 4));
        if (!modelName.isBlank()) {
            document.setBackdrop(modelAssetLoader.hydrateModelStub(document, archive, modelName, true));
        }
    }

    private Optional<PodArchive.Entry> resolveDataEntry(PodArchive archive, String title) {
        String upper = upper(title);
        return archive.findEntry("DATA\\" + upper).or(() -> archive.findEntryByTitle(upper));
    }

    private Optional<PodArchive.Entry> resolveByTitle(PodArchive archive, String title) {
        String upper = upper(title);
        return archive.findEntry(upper).or(() -> archive.findEntryByTitle(upper));
    }

    private List<String> toLines(byte[] data) {
        String text = new String(data, StandardCharsets.ISO_8859_1);
        return Arrays.stream(text.split("\n", -1))
                .map(line -> line.endsWith("\r") ? line.substring(0, line.length() - 1) : line)
                .toList();
    }

    private Optional<String> readValueAfterLabel(List<String> lines, String label) {
        int index = indexOfLine(lines, label);
        if (index >= 0 && index + 1 < lines.size()) {
            return Optional.of(lines.get(index + 1));
        }
        return Optional.empty();
    }

    private int indexOfLine(List<String> lines, String value) {
        return indexOfLine(lines, value, 0);
    }

    private int indexOfLine(List<String> lines, String value, int startIndex) {
        for (int i = Math.max(0, startIndex); i < lines.size(); i++) {
            if (lines.get(i).equals(value)) {
                return i;
            }
        }
        return -1;
    }

    private int indexOfLinePrefix(List<String> lines, String prefix, int startIndex) {
        for (int i = Math.max(0, startIndex); i < lines.size(); i++) {
            if (lines.get(i).startsWith(prefix)) {
                return i;
            }
        }
        return -1;
    }

    private int nextBlockStart(List<String> lines, int startIndex) {
        for (int i = Math.max(0, startIndex); i < lines.size(); i++) {
            if (lines.get(i).startsWith("********")) {
                return i;
            }
        }
        return -1;
    }

    private int[] parseLegacyWorldTriplet(TrackDocument document, String value) {
        String[] parts = value.split(",", -1);
        int[] result = new int[3];
        float verticalDivisor = legacyVerticalDivisor(document);
        if (parts.length >= 3) {
            int x = 2 * (int) parseFloat(parts[0], 0f);
            int z = (int) (parseFloat(parts[1], 0f) / verticalDivisor);
            int y = 2 * (int) parseFloat(parts[2], 0f);
            if (x < 0) {
                x += 16384;
            }
            if (y < 0) {
                y += 16384;
            }
            result[0] = x;
            result[1] = y;
            result[2] = z;
        }
        return result;
    }

    private short parseLegacyZFraction(TrackDocument document, String value, int wholeZ) {
        String[] parts = value.split(",", -1);
        if (parts.length < 2) {
            return 0;
        }
        float scaledZ = parseFloat(parts[1], 0f) / legacyVerticalDivisor(document);
        return (short) (256.0f * (scaledZ - wholeZ));
    }

    private float legacyVerticalDivisor(TrackDocument document) {
        // CPR PODs with 16-bit RAW use a taller source height scale in SIT/LVL world triplets.
        return document.getTerrain().getRawBytesPerCell() == 2 ? 4.0f : 2.0f;
    }

    private float[] parseFloatTriplet(String value) {
        String[] parts = value.split(",", -1);
        float[] result = new float[3];
        for (int i = 0; i < Math.min(3, parts.length); i++) {
            result[i] = parseFloat(parts[i], 0f);
        }
        return result;
    }

    private int[] parseIntegerTriplet(String value, int[] fallback) {
        String[] parts = value.split(",", -1);
        if (parts.length < 3) {
            return fallback;
        }
        return new int[] {
            parseInt(parts[0], fallback[0]),
            parseInt(parts[1], fallback[1]),
            parseInt(parts[2], fallback[2])
        };
    }

    private int parseLeadingInt(String value, int fallback) {
        int comma = value.indexOf(',');
        return parseInt(comma >= 0 ? value.substring(0, comma) : value, fallback);
    }

    private int parseInt(String value, int fallback) {
        try {
            return Integer.parseInt(value.trim());
        } catch (NumberFormatException ex) {
            return fallback;
        }
    }

    private float parseFloat(String value, float fallback) {
        try {
            return Float.parseFloat(value.trim());
        } catch (NumberFormatException ex) {
            return fallback;
        }
    }

    private String prefixFromName(String name) {
        String upper = upper(name);
        int dot = upper.indexOf('.');
        String base = dot >= 0 ? upper.substring(0, dot) : upper;
        return base.length() > 8 ? base.substring(0, 8) : base;
    }

    private String upper(String value) {
        return value == null ? "" : value.trim().toUpperCase(Locale.ROOT);
    }

    private void progress(String message, int percent) {
        progressListener.onProgress(message, percent);
    }
}


