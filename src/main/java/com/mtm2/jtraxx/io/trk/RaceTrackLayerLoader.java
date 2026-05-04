package com.mtm2.jtraxx.io.trk;

import com.mtm2.jtraxx.domain.track.TrackDocument;
import com.mtm2.jtraxx.domain.track.RaceTrackSurface;
import com.mtm2.jtraxx.domain.track.RaceTrackTexture;
import com.mtm2.jtraxx.domain.track.TrackTexture;
import com.mtm2.jtraxx.domain.track.TexturePaletteRemapper;
import com.mtm2.jtraxx.io.pod.PodArchive;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * Loads MTM race-track layer geometry and texture tables.
 */
public final class RaceTrackLayerLoader {

    public void load(TrackDocument document, PodArchive archive, String rawName) {
        String trkName = replaceExtension(rawName, ".TRK");
        resolveDataEntry(archive, trkName).ifPresent(entry -> parseRaceTrackLayer(document, archive, entry));
    }

    private void parseRaceTrackLayer(TrackDocument document, PodArchive archive, PodArchive.Entry trkEntry) {
        List<String> lines = toLines(archive.getEntryBytes(trkEntry));
        int countLabel = indexOfLine(lines, "CRaceTrack.trackCount");
        if (countLabel < 0 || countLabel + 1 >= lines.size()) {
            return;
        }

        String textureTableName = replaceExtension(trkEntry.title(), ".TTX");
        resolveDataEntry(archive, textureTableName).ifPresent(entry -> parseRaceTrackTextures(document, archive, entry));

        int surfaceCount = parseInt(lines.get(countLabel + 1), 0);
        int cursor = indexOfLine(lines, "pointCount", countLabel + 2);
        for (int i = 0; i < surfaceCount && cursor >= 0 && cursor < lines.size(); i++) {
            ParseSurfaceResult parsed = parseRaceTrackSurface(lines, cursor);
            if (parsed == null) {
                return;
            }
            document.getRaceTrackSurfaces().add(parsed.surface());
            cursor = parsed.nextIndex();
        }
    }

    private void parseRaceTrackTextures(TrackDocument document, PodArchive archive, PodArchive.Entry ttxEntry) {
        List<String> lines = toLines(archive.getEntryBytes(ttxEntry));
        int textureCount = parseInt(lines.isEmpty() ? "0" : lines.get(0), 0);
        for (int i = 0; i < textureCount && i + 1 < lines.size(); i++) {
            String[] parts = lines.get(i + 1).split(",", -1);
            if (parts.length < 1 || parts[0].isBlank()) {
                continue;
            }
            RaceTrackTexture texture = new RaceTrackTexture();
            texture.setName(upper(parts[0]));
            texture.setFlags(parts.length > 1 ? parseInt(parts[1], 0) : 0);
            document.getRaceTrackTextures().add(texture);

            TrackTexture trackTexture = findOrCreateTexture(document.getTextures(), texture.getName());
            resolveByTitle(archive, texture.getName()).ifPresent(entry -> {
                trackTexture.setName(entry.name());
                trackTexture.setData(archive.getEntryBytes(entry));
                if (entry.length() == 4096) {
                    trackTexture.setWidth(64);
                    trackTexture.setHeight(64);
                } else if (entry.length() == 65536) {
                    trackTexture.setWidth(256);
                    trackTexture.setHeight(256);
                }
                TexturePaletteRemapper.remapTexturePixelsToTrackPalette(
                        document,
                        trackTexture,
                        resolveTexturePalette(archive, trackTexture.getName()));
            });
        }
    }

    private ParseSurfaceResult parseRaceTrackSurface(List<String> lines, int cursor) {
        if (cursor + 8 >= lines.size() || !"pointCount".equals(lines.get(cursor))) {
            return null;
        }
        int pointCount = parseInt(lines.get(cursor + 1), -1);
        int segmentCount = readIntAfterLabel(lines, cursor + 2, "segmentCount", -1);
        int curveFlag = readIntAfterLabel(lines, cursor + 4, "curveFlag", 0);
        if (pointCount <= 0 || segmentCount <= 0 || cursor + 8 >= lines.size()) {
            return null;
        }

        RaceTrackSurface surface = new RaceTrackSurface();
        surface.setCurveFlag(curveFlag);
        surface.setAnchor(parseFloatTriplet(lines.get(cursor + 7)));

        int index = cursor + 8;
        if (index >= lines.size() || !"type".equals(lines.get(index))) {
            return null;
        }
        index++;
        surface.setSegmentTypes(readIntList(lines, index, segmentCount));
        index += segmentCount;

        if (index >= lines.size() || !"plist".equals(lines.get(index))) {
            return null;
        }
        index++;
        surface.setPoints(readFloatTriplets(lines, index, pointCount));
        index += pointCount;

        if (index >= lines.size() || !"!texture".equals(lines.get(index))) {
            return null;
        }
        index++;
        int[] textureIndexes = new int[segmentCount];
        int[][] textureCoordinates = new int[segmentCount][];
        for (int i = 0; i < segmentCount && index + i < lines.size(); i++) {
            int[] values = parseIntegerList(lines.get(index + i));
            textureIndexes[i] = values.length > 0 ? values[0] : 0;
            textureCoordinates[i] = values;
        }
        surface.setTextureIndexes(textureIndexes);
        surface.setTextureCoordinates(textureCoordinates);
        index += segmentCount;

        if (index >= lines.size() || !"wallType".equals(lines.get(index))) {
            return null;
        }
        index++;
        surface.setWallTypes(readIntList(lines, index, pointCount));
        index += pointCount;

        if (index >= lines.size() || !"wallTexture".equals(lines.get(index))) {
            return null;
        }
        index++;
        int[][] wallTextures = new int[pointCount][];
        for (int i = 0; i < pointCount && index + i < lines.size(); i++) {
            wallTextures[i] = parseIntegerList(lines.get(index + i));
        }
        surface.setWallTextures(wallTextures);
        index += pointCount;

        if (index + 1 >= lines.size() || !"h".equals(lines.get(index))) {
            return null;
        }
        surface.setNormal(parseFloatTriplet(lines.get(index + 1)));
        index += 2;

        if (index >= lines.size() || !"pointOffset".equals(lines.get(index))) {
            return null;
        }
        index++;
        surface.setPointOffsets(readFloatList(lines, index, pointCount));
        index += pointCount;

        if (index + 9 >= lines.size() || !lines.get(index).equals("!altitude")) {
            return null;
        }
        surface.setAltitude(parseFloat(lines.get(index + 1), 0f));
        surface.setGrade(readFloatAfterLabel(lines, index + 2, "grade", 0f));
        surface.setInterpolatedGrade(readFloatAfterLabel(lines, index + 4, "%interpGrade", 0f));
        float[] widths = parseFloatList(lines.get(index + 7), 2);
        surface.setWidth(widths.length > 0 ? widths[0] : 0f);
        surface.setInterpolatedWidth(widths.length > 1 ? widths[1] : surface.getWidth());
        index += 8;

        if (index >= lines.size() || !"^heightOffset".equals(lines.get(index))) {
            return null;
        }
        index++;
        surface.setHeightOffsets(readFloatList(lines, index, pointCount));
        return new ParseSurfaceResult(surface, index + pointCount);
    }

    private byte[] resolveTexturePalette(PodArchive archive, String textureName) {
        String actName = replaceExtension(textureName, ".ACT");
        return resolveByTitle(archive, actName)
                .map(archive::getEntryBytes)
                .orElseGet(TexturePaletteRemapper::defaultTexturePalette);
    }

    private Optional<PodArchive.Entry> resolveDataEntry(PodArchive archive, String title) {
        String upper = upper(title);
        return archive.findEntry("DATA\\" + upper).or(() -> archive.findEntryByTitle(upper));
    }

    private Optional<PodArchive.Entry> resolveByTitle(PodArchive archive, String title) {
        String upper = upper(title);
        return archive.findEntry(upper).or(() -> archive.findEntryByTitle(upper));
    }

    private TrackTexture findOrCreateTexture(List<TrackTexture> textures, String textureName) {
        String normalizedName = normalizeResourceKey(textureName);
        for (TrackTexture texture : textures) {
            if (normalizeResourceKey(texture.getName()).equals(normalizedName)) {
                return texture;
            }
        }
        TrackTexture texture = new TrackTexture();
        texture.setName(textureName);
        textures.add(texture);
        return texture;
    }

    private float[][] readFloatTriplets(List<String> lines, int start, int count) {
        float[][] result = new float[count][3];
        for (int i = 0; i < count; i++) {
            result[i] = start + i < lines.size() ? parseFloatTriplet(lines.get(start + i)) : new float[3];
        }
        return result;
    }

    private int[] readIntList(List<String> lines, int start, int count) {
        int[] result = new int[count];
        for (int i = 0; i < count; i++) {
            result[i] = start + i < lines.size() ? parseInt(lines.get(start + i), 0) : 0;
        }
        return result;
    }

    private float[] readFloatList(List<String> lines, int start, int count) {
        float[] result = new float[count];
        for (int i = 0; i < count; i++) {
            result[i] = start + i < lines.size() ? parseFloat(lines.get(start + i), 0f) : 0f;
        }
        return result;
    }

    private int readIntAfterLabel(List<String> lines, int labelIndex, String label, int fallback) {
        if (labelIndex >= 0 && labelIndex + 1 < lines.size() && label.equals(lines.get(labelIndex))) {
            return parseInt(lines.get(labelIndex + 1), fallback);
        }
        return fallback;
    }

    private float readFloatAfterLabel(List<String> lines, int labelIndex, String label, float fallback) {
        if (labelIndex >= 0 && labelIndex + 1 < lines.size() && label.equals(lines.get(labelIndex))) {
            return parseFloat(lines.get(labelIndex + 1), fallback);
        }
        return fallback;
    }

    private int[] parseIntegerList(String value) {
        String[] parts = value.split(",", -1);
        int[] result = new int[parts.length];
        for (int i = 0; i < parts.length; i++) {
            result[i] = parseInt(parts[i], 0);
        }
        return result;
    }

    private float[] parseFloatTriplet(String value) {
        return parseFloatList(value, 3);
    }

    private float[] parseFloatList(String value, int maxCount) {
        String[] parts = value.split(",", -1);
        int count = Math.min(maxCount, parts.length);
        float[] result = new float[count];
        for (int i = 0; i < count; i++) {
            result[i] = parseFloat(parts[i], 0f);
        }
        return result;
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

    private List<String> toLines(byte[] data) {
        String text = new String(data, StandardCharsets.ISO_8859_1);
        String[] rawLines = text.replace("\r\n", "\n").replace('\r', '\n').split("\n");
        List<String> lines = new ArrayList<>(rawLines.length);
        for (String line : rawLines) {
            String trimmed = line.trim();
            if (!trimmed.isEmpty()) {
                lines.add(trimmed);
            }
        }
        return lines;
    }

    private int indexOfLine(List<String> lines, String value) {
        return indexOfLine(lines, value, 0);
    }

    private int indexOfLine(List<String> lines, String value, int startIndex) {
        for (int i = Math.max(0, startIndex); i < lines.size(); i++) {
            if (value.equals(lines.get(i))) {
                return i;
            }
        }
        return -1;
    }

    private String replaceExtension(String value, String newExtension) {
        String upper = upper(value);
        int dot = upper.lastIndexOf('.');
        return dot >= 0 ? upper.substring(0, dot) + newExtension : upper + newExtension;
    }

    private String normalizeResourceKey(String value) {
        String upper = upper(value);
        int slash = Math.max(upper.lastIndexOf('/'), upper.lastIndexOf('\\'));
        return slash >= 0 ? upper.substring(slash + 1) : upper;
    }

    private String upper(String value) {
        return value == null ? "" : value.trim().toUpperCase(Locale.ROOT);
    }

    private record ParseSurfaceResult(RaceTrackSurface surface, int nextIndex) {
    }
}

