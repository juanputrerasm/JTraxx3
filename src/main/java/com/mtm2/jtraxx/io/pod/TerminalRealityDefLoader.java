package com.mtm2.jtraxx.io.pod;

import com.mtm2.jtraxx.app.LoadProgressListener;
import com.mtm2.jtraxx.domain.track.TrackDocument;
import com.mtm2.jtraxx.domain.track.TrackDocument.TrackOrigin;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * Loads object placement from Terminal-Reality {@code .DEF} files (Terminal Velocity, Fury³, Hellbender).
 *
 * <p>A DEF file lists {@code numEnemyDefinitions} multi-line {@linkplain #isTwoBinModelLine enemy definitions},
 * then {@code numPlacements} and one {@linkplain #isPlacementLine placement} per line:
 * {@code defIndex, strength, x, y, z, pitch, roll, yaw}. World {@code x,y,z} use the game's signed 32-bit space
 * (~±134M; one cell = 2²⁰ units); {@link #flightWorldToLegacyTriplet} maps them into JTraxx's 0–16384 plane.
 *
 * <p>Earlier loaders mistakenly treated <em>definition</em> lines (pivot / bounding data near small integers) as
 * placements, which clustered models at the map center or along edges.
 */
public final class TerminalRealityDefLoader {

    private static final long WORLD_HALF = 134_217_728L;
    private static final long WORLD_SPAN = 268_435_456L;
    /** Game angles: 65536 units = 360°. */
    private static final double TR_ANGLE_TO_RADIANS = Math.PI * 2.0 / 65536.0;

    private TerminalRealityDefLoader() {}

    public static void loadObjects(
            TrackDocument document,
            PodArchive archive,
            String defTitle,
            TrackModelBinDecoder modelDecoder,
            LoadProgressListener progress) {
        if (defTitle == null || defTitle.isBlank()) {
            return;
        }
        Optional<PodArchive.Entry> entry =
                resolveEntry(archive, defTitle).or(() -> resolveDataEntry(archive, defTitle));
        if (entry.isEmpty()) {
            return;
        }
        byte[] bytes = archive.getEntryBytes(entry.get());
        List<String> lines = toLines(bytes);
        if (lines.isEmpty()) {
            return;
        }
        ParseResult parsed = parseDefStructure(lines);
        if (parsed == null) {
            return;
        }
        for (Placement pl : parsed.placements()) {
            if (pl.strength() == 0) {
                continue;
            }
            if (pl.defIndex() < 0 || pl.defIndex() >= parsed.complexModelNames().size()) {
                continue;
            }
            String modelName = parsed.complexModelNames().get(pl.defIndex());
            if (modelName == null || modelName.isBlank() || !modelName.toUpperCase(Locale.ROOT).endsWith(".BIN")) {
                continue;
            }
            String upper = modelName.toUpperCase(Locale.ROOT);
            TrackDocument.TrackBox box = new TrackDocument.TrackBox();
            box.setModelName(upper);
            box.setPosition(flightWorldToLegacyTriplet(document, pl.x(), pl.y(), pl.z()));
            box.setTheta((float) (pl.pitch() * TR_ANGLE_TO_RADIANS));
            box.setPhi((float) (pl.roll() * TR_ANGLE_TO_RADIANS));
            box.setPsi((float) (pl.yaw() * TR_ANGLE_TO_RADIANS));
            document.getBoxes().add(box);
            hydrateModelLenient(document, archive, modelDecoder, upper, progress);
        }
    }

    private record ParseResult(List<String> complexModelNames, List<Placement> placements) {}

    private record Placement(int defIndex, int strength, int x, int y, int z, int pitch, int roll, int yaw) {}

    /**
     * Parses DEF layout: enemy definition blocks (each starts with a line ending in two {@code .bin} paths), then
     * {@code numPlacements} and placement rows — matching {@code org.jtrfp.jtrfp.def.jfdt.DEFFile}.
     */
    private static ParseResult parseDefStructure(List<String> lines) {
        int idx = 0;
        idx = skipEmpty(lines, idx);
        if (idx >= lines.size()) {
            return null;
        }
        int numDef = parseInt(lines.get(idx).trim(), -1);
        if (numDef < 0) {
            return null;
        }
        idx++;
        List<String> complexModels = new ArrayList<>(Math.max(0, numDef));
        for (int d = 0; d < numDef; d++) {
            idx = findNextTwoBinLine(lines, idx);
            if (idx >= lines.size()) {
                return null;
            }
            String header = lines.get(idx).trim();
            complexModels.add(parseComplexModelName(header));
            idx++;
            idx = skipDefinitionBody(lines, idx, d == numDef - 1);
        }
        idx = skipEmpty(lines, idx);
        if (idx >= lines.size()) {
            return null;
        }
        int numPl = parseInt(lines.get(idx).trim(), -1);
        if (numPl < 0) {
            return null;
        }
        idx++;
        List<Placement> placements = new ArrayList<>(Math.max(0, numPl));
        for (int p = 0; p < numPl; p++) {
            idx = skipEmpty(lines, idx);
            if (idx >= lines.size()) {
                break;
            }
            Placement pl = parsePlacementLine(lines.get(idx).trim());
            idx++;
            if (pl != null) {
                placements.add(pl);
            }
        }
        return new ParseResult(List.copyOf(complexModels), List.copyOf(placements));
    }

    private static int skipEmpty(List<String> lines, int idx) {
        while (idx < lines.size() && lines.get(idx).trim().isEmpty()) {
            idx++;
        }
        return idx;
    }

    /** First line of each enemy definition: logic fields, then {@code complex.bin, simple.bin}. */
    private static boolean isTwoBinModelLine(String line) {
        String lower = line.toLowerCase(Locale.ROOT);
        if (!lower.contains(".bin")) {
            return false;
        }
        String[] p = line.split(",", -1);
        if (p.length < 2) {
            return false;
        }
        String a = p[p.length - 2].trim().toLowerCase(Locale.ROOT);
        String b = p[p.length - 1].trim().toLowerCase(Locale.ROOT);
        return a.endsWith(".bin") && b.endsWith(".bin");
    }

    private static int findNextTwoBinLine(List<String> lines, int start) {
        for (int i = start; i < lines.size(); i++) {
            if (isTwoBinModelLine(lines.get(i))) {
                return i;
            }
        }
        return lines.size();
    }

    private static String parseComplexModelName(String line) {
        String[] p = line.split(",", -1);
        if (p.length < 2) {
            return "";
        }
        return p[p.length - 2].trim();
    }

    /**
     * Skips lines until the next enemy definition header or (for the last definition) the {@code numPlacements}
     * line, detected as a solitary integer whose following line is a valid placement row.
     */
    private static int skipDefinitionBody(List<String> lines, int idx, boolean lastDefinition) {
        while (idx < lines.size()) {
            String t = lines.get(idx).trim();
            if (t.isEmpty()) {
                idx++;
                continue;
            }
            if (!lastDefinition && isTwoBinModelLine(t)) {
                return idx;
            }
            if (lastDefinition && isProbableNumPlacementsLine(lines, idx)) {
                return idx;
            }
            idx++;
        }
        return idx;
    }

    private static boolean isSolitaryIntegerLine(String trimmed) {
        return !trimmed.isEmpty() && trimmed.matches("-?\\d+");
    }

    private static boolean isProbableNumPlacementsLine(List<String> lines, int idx) {
        String t0 = lines.get(idx).trim();
        if (!isSolitaryIntegerLine(t0)) {
            return false;
        }
        final int n;
        try {
            n = Integer.parseInt(t0);
            if (n < 0 || n > 500_000) {
                return false;
            }
        } catch (NumberFormatException ex) {
            return false;
        }
        if (idx + 1 >= lines.size()) {
            return n == 0;
        }
        if (isPlacementLine(lines.get(idx + 1))) {
            return true;
        }
        // numPlacements == 0 with nothing but blank lines after is valid; avoid matching in-def solitary "0" before "{" etc.
        return n == 0 && lines.get(idx + 1).trim().isEmpty();
    }

    /** {@code defIndex, strength, x, y, z, pitch, roll, yaw} — eight integers, no model paths. */
    private static boolean isPlacementLine(String raw) {
        if (raw.contains(".") && raw.toLowerCase(Locale.ROOT).contains(".bin")) {
            return false;
        }
        String[] p = raw.split(",", -1);
        if (p.length < 8) {
            return false;
        }
        for (int i = 0; i < 8; i++) {
            try {
                Integer.parseInt(p[i].trim());
            } catch (NumberFormatException ex) {
                return false;
            }
        }
        return true;
    }

    private static Placement parsePlacementLine(String line) {
        if (!isPlacementLine(line)) {
            return null;
        }
        String[] p = line.split(",", -1);
        return new Placement(
                parseInt(p[0].trim(), 0),
                parseInt(p[1].trim(), 0),
                parseInt(p[2].trim(), 0),
                parseInt(p[3].trim(), 0),
                parseInt(p[4].trim(), 0),
                parseInt(p[5].trim(), 0),
                parseInt(p[6].trim(), 0),
                parseInt(p[7].trim(), 0));
    }

    private static void hydrateModelLenient(
            TrackDocument document,
            PodArchive archive,
            TrackModelBinDecoder modelDecoder,
            String requestedName,
            LoadProgressListener progress) {
        String upper = requestedName.toUpperCase(Locale.ROOT);
        Optional<PodArchive.Entry> resolved = resolveEntry(archive, upper);
        if (resolved.isEmpty()) {
            return;
        }
        String canonical = TrackDocument.modelBasenameKey(resolved.get().name());
        if (canonical.isBlank()) {
            canonical = upper;
        }
        TrackDocument.TrackModel model = document.getOrCreateModel(canonical);
        model.setName(canonical);
        model.setData(archive.getEntryBytes(resolved.get()));
        try {
            modelDecoder.decodeInto(model);
        } catch (IOException ex) {
            progress.onProgress("Skipped model " + upper + ": " + ex.getMessage(), 0);
        }
    }

    /**
     * Maps DEF world (X, Y-up, Z) into JTraxx legacy coordinates. TV/Fury³ use the same linear 0…extent plane as
     * RAW/CLR (no extra XY mirror) with height snapped from the local RAW sample; Hellbender keeps its own linear
     * map and {@code wy >> 12} height.
     */
    static int[] flightWorldToLegacyTriplet(TrackDocument document, int wx, int wy, int wz) {
        if (document.getTrackOrigin() == TrackOrigin.HELLBENDER) {
            return hellbenderWorldToLegacyTriplet(wx, wy, wz);
        }
        return terminalVelocityFamilyWorldToLegacyTriplet(document, wx, wy, wz);
    }

    private static int[] hellbenderWorldToLegacyTriplet(int wx, int wy, int wz) {
        int px = (int) ((wx + WORLD_HALF) * 16_384L / WORLD_SPAN);
        int py = (int) ((wz + WORLD_HALF) * 16_384L / WORLD_SPAN);
        int pz = wy >> 12;
        return new int[] { px, py, pz };
    }

    private static int[] terminalVelocityFamilyWorldToLegacyTriplet(TrackDocument document, int wx, int wy, int wz) {
        int px = (int) ((wx + WORLD_HALF) * 16_384L / WORLD_SPAN);
        int py = (int) ((wz + WORLD_HALF) * 16_384L / WORLD_SPAN);
        int extent = document.trackWorldExtent();
        int maxC = Math.max(0, extent - 1);
        px = Math.min(maxC, Math.max(0, px));
        py = Math.min(maxC, Math.max(0, py));
        int g = document.terrainGridCells();
        int gMax = Math.max(0, g - 1);
        int gx = Math.min(gMax, Math.max(0, px / 64));
        int gy = Math.min(gMax, Math.max(0, py / 64));
        int groundLegacy = document.getTerrain().sampleLegacyHeightWholeAt(gx, gy);
        int air = wy >> 18;
        air = Math.min(96, Math.max(-96, air));
        int pz = Math.min(255, Math.max(0, groundLegacy + air));
        return new int[] { px, py, pz };
    }

    private static Optional<PodArchive.Entry> resolveEntry(PodArchive archive, String title) {
        String u = title.toUpperCase(Locale.ROOT);
        return archive.findEntry(u).or(() -> archive.findEntryByTitle(u));
    }

    private static Optional<PodArchive.Entry> resolveDataEntry(PodArchive archive, String title) {
        String u = title.toUpperCase(Locale.ROOT);
        return archive.findEntry("DATA\\" + u).or(() -> archive.findEntryByTitle(u));
    }

    private static List<String> toLines(byte[] data) {
        String text = new String(data, StandardCharsets.ISO_8859_1);
        return Arrays.stream(text.split("\n", -1))
                .map(line -> line.endsWith("\r") ? line.substring(0, line.length() - 1) : line)
                .toList();
    }

    private static int parseInt(String value, int fallback) {
        try {
            return Integer.parseInt(value.trim());
        } catch (NumberFormatException ex) {
            return fallback;
        }
    }
}
