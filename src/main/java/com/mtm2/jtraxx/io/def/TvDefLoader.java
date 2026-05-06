package com.mtm2.jtraxx.io.def;

import com.mtm2.jtraxx.domain.track.TrackBox;
import com.mtm2.jtraxx.domain.track.TrackModel;
import com.mtm2.jtraxx.app.LoadProgressListener;
import com.mtm2.jtraxx.domain.track.TrackDocument;
import com.mtm2.jtraxx.domain.track.TrackDocument.TrackOrigin;
import com.mtm2.jtraxx.io.bin.TrackModelBinDecoder;
import com.mtm2.jtraxx.io.pod.PodArchiveGroup;
import com.mtm2.jtraxx.render.api.ViewportDefinition;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * Loads object placement from TRI {@code .DEF} files used by the TV-family titles (Terminal Velocity, Fury³,
 * Hellbender).
 *
 * <p>Hellbender extends TV-style enemy headers with sprite proxies: {@code complex.txt,cube.bin} (animated
 * sprite + collision mesh). Pure-TV definitions always use {@code complex.bin,simple.bin}; both shapes end with a
 * {@code .bin} simple model name.
 *
 * <p>A DEF file lists {@code numEnemyDefinitions} multi-line enemy definition blocks (see
 * {@code isEnemyDefinitionHeaderLine}),
 * then {@code numPlacements} and one {@linkplain #isPlacementLine placement} per line:
 * {@code defIndex, strength, x, y, z, pitch, roll, yaw}. Terminal Velocity placement {@code x,z} use
 * {@code 1} terrain cell = {@code 2^20} units; Hellbender {@code x,z} are 16.16 fixed-point world units
 * ({@code world = raw / 65536}, {@code map = world / groundXZScale}) — see {@link HellbenderFlightTerrainDefMapper}.
 * {@code y} is height: TV/Fury³ use {@code 2^15} units per terrain height step ({@code >> 15}). Hellbender placement
 * {@code Y} uses 16.16 like horizontal axes ({@link HellbenderFlightTerrainDefMapper#mapLegacyHeightFromDefY}). Hellbender
 * horizontal coords use {@link HellbenderFlightTerrainDefMapper}: {@code world = raw / 65536}, {@code cell = world / 8},
 * toroidal wrap via {@code floorMod}, editor cell size 64.
 *
 * <p>Earlier loaders mistakenly treated <em>definition</em> lines (pivot / bounding data near small integers) as
 * placements, which clustered models at the map center or along edges.
 */
public final class TvDefLoader {

    /** Game angles: 65536 units = 360°. */
    private static final double TR_ANGLE_TO_RADIANS = Math.PI * 2.0 / 65536.0;

    /** Set {@code -Djtraxx.debugDefPlacement=true} to log DEF placements and sample ground boxes. */
    private static final boolean DEBUG_DEF_PLACEMENT = Boolean.getBoolean("jtraxx.debugDefPlacement");

    /**
     * Set {@code -Djtraxx.debugDefInspection=true} to log DEF 32 placements 179–187 and DEF 21 placements 56–87 (MORBOS
     * validation windows) with placement, BIN, raw X/Z, cell, editor position.
     */
    private static final boolean DEBUG_DEF_INSPECTION = Boolean.getBoolean("jtraxx.debugDefInspection");

    /**
     * Set {@code -Djtraxx.debugDefObjectCells=true} to log each Hellbender DEF placement: raw X/Z, world X/Z, editor cell
     * indices (÷64), terrain grid size (next-step diagnostics).
     */
    private static final boolean DEBUG_DEF_OBJECT_CELLS = Boolean.getBoolean("jtraxx.debugDefObjectCells");

    /**
     * Set {@code -Djtraxx.debugDefPlacementHeight=true} to log each Hellbender DEF placement with raw/world Y,
     * final {@code position[2]}, terrain height at the wrapped object cell, and the resulting height delta.
     */
    private static final boolean DEBUG_DEF_PLACEMENT_HEIGHT = Boolean.getBoolean("jtraxx.debugDefPlacementHeight");

    /**
     * Set {@code -Djtraxx.debugDefUndergroundPlacements=true} to log only Hellbender placements whose final
     * {@code position[2]} is below the sampled terrain height at their wrapped X/Z cell.
     */
    private static final boolean DEBUG_DEF_UNDERGROUND_PLACEMENTS =
            Boolean.getBoolean("jtraxx.debugDefUndergroundPlacements");

    /**
     * Set {@code -Djtraxx.debugDefDefinitions=true} to dump instantiated DEF definitions with their six pre-BIN header
     * integers, selected BIN, instantiated object count, decoded mesh bounds, and renderer scale inputs.
     */
    private static final boolean DEBUG_DEF_DEFINITIONS = Boolean.getBoolean("jtraxx.debugDefDefinitions");

    private TvDefLoader() {}

    /**
     * Resolves {@code defTitle} in {@code group}, parses DEF structure, spawns {@link TrackBox} placements, and
     * hydrates referenced {@code .BIN} models.
     */
    public static void loadObjects(
            TrackDocument document,
            PodArchiveGroup group,
            String defTitle,
            TrackModelBinDecoder modelDecoder,
            LoadProgressListener progress) {
        if (defTitle == null || defTitle.isBlank()) {
            return;
        }
        Optional<PodArchiveGroup.Resolved> resolved = group.locateAsset(defTitle);
        if (resolved.isEmpty()) {
            return;
        }
        byte[] bytes = group.readBytes(resolved.get());
        List<String> lines = toLines(bytes);
        if (lines.isEmpty()) {
            return;
        }
        ParseResult parsed = parseDefStructure(lines);
        if (parsed == null) {
            return;
        }
        List<Placement> placements = parsed.placements();
        Map<Integer, Integer> instantiatedCounts = DEBUG_DEF_DEFINITIONS ? new HashMap<>() : Map.of();
        if (document.getTrackOrigin() == TrackOrigin.HELLBENDER && DEBUG_DEF_PLACEMENT) {
            logGroundBoxSamples(document);
        }
        for (int plIndex = 0; plIndex < placements.size(); plIndex++) {
            Placement pl = placements.get(plIndex);
            if (pl.strength() == 0) {
                continue;
            }
            if (pl.defIndex() < 0 || pl.defIndex() >= parsed.definitions().size()) {
                continue;
            }
            EnemyDefinition def = parsed.definitions().get(pl.defIndex());
            String binName = def.binForHydration();
            if (binName.isBlank() || !binName.endsWith(".BIN")) {
                continue;
            }
            TrackBox box = new TrackBox();
            box.setModelName(binName);
            // Default MTM box prisms use ±length/±width in local space → one terrain cell (64) needs half-extent 32.
            if (document.getTrackOrigin() == TrackOrigin.TERMINAL_VELOCITY
                    || document.getTrackOrigin() == TrackOrigin.HELLBENDER) {
                box.setLength(32);
                box.setWidth(32);
                box.setHeight(24);
            }
            int wx = pl.x();
            int wy = pl.y();
            int wz = pl.z();
            int[] triplet =
                    document.getTrackOrigin() == TrackOrigin.HELLBENDER
                            ? hellbenderDefAnchorTriplet(document, wx, wy, wz)
                            : tvFamilyDefWorldToLegacyTriplet(document, wx, wy, wz);
            if (DEBUG_DEF_PLACEMENT) {
                logDefPlacementDebug(document, plIndex, pl.defIndex(), binName, wx, wy, wz, triplet);
            }
            if (DEBUG_DEF_OBJECT_CELLS && document.getTrackOrigin() == TrackOrigin.HELLBENDER) {
                logHellbenderDefObjectCells(document, plIndex, pl.defIndex(), binName, wx, wz, triplet);
            }
            if (DEBUG_DEF_PLACEMENT_HEIGHT && document.getTrackOrigin() == TrackOrigin.HELLBENDER) {
                logHellbenderDefPlacementHeight(document, plIndex, pl.defIndex(), binName, wx, wy, wz, triplet);
            }
            if (DEBUG_DEF_UNDERGROUND_PLACEMENTS && document.getTrackOrigin() == TrackOrigin.HELLBENDER) {
                logHellbenderUndergroundPlacement(document, plIndex, binName, wx, wy, wz, triplet);
            }
            if (shouldLogDefInspection(pl.defIndex(), plIndex)) {
                logDefInspectionLine(plIndex, pl.defIndex(), binName, wx, wz, triplet);
            }
            if (document.getTrackOrigin() == TrackOrigin.HELLBENDER) {
                box.setFlightDefPlacementIndex(plIndex);
                box.setFlightDefRawX(wx);
                box.setFlightDefRawZ(wz);
            }
            box.setPosition(triplet);
            box.setTheta((float) (pl.pitch() * TR_ANGLE_TO_RADIANS));
            box.setPhi((float) (pl.roll() * TR_ANGLE_TO_RADIANS));
            box.setPsi((float) (pl.yaw() * TR_ANGLE_TO_RADIANS));
            document.getBoxes().add(box);
            hydrateModelLenient(document, group, modelDecoder, binName, progress);
            if (DEBUG_DEF_DEFINITIONS && document.getTrackOrigin() == TrackOrigin.HELLBENDER) {
                instantiatedCounts.merge(pl.defIndex(), 1, Integer::sum);
            }
        }
        if (DEBUG_DEF_DEFINITIONS && document.getTrackOrigin() == TrackOrigin.HELLBENDER) {
            logHellbenderDefDefinitions(document, parsed.definitions(), instantiatedCounts);
        }
    }

    private record EnemyDefinition(int[] preBinFields, String complexAsset, String simpleAsset) {
        /** BIN path used for TRI geometry when the complex asset is not a mesh ({@code .txt} billboards). */
        String binForHydration() {
            String c = complexAsset.toUpperCase(Locale.ROOT);
            if (c.endsWith(".BIN")) {
                return c;
            }
            String s = simpleAsset.toUpperCase(Locale.ROOT);
            return s.endsWith(".BIN") ? s : c;
        }

        String preBinFieldsCsv() {
            return Arrays.stream(preBinFields).mapToObj(String::valueOf).collect(java.util.stream.Collectors.joining(","));
        }
    }

    private record ParseResult(List<EnemyDefinition> definitions, List<Placement> placements) {}

    private record Placement(int defIndex, int strength, int x, int y, int z, int pitch, int roll, int yaw) {}

    /**
     * Parses DEF layout: enemy definition blocks (each starts with a header whose last field is a {@code .bin} mesh and
     * whose penultimate field is either {@code .bin} (TV) or {@code .txt} (Hellbender sprite proxy)), then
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
        List<EnemyDefinition> definitions = new ArrayList<>(Math.max(0, numDef));
        for (int d = 0; d < numDef; d++) {
            idx = findNextEnemyDefinitionHeaderLine(lines, idx);
            if (idx >= lines.size()) {
                return null;
            }
            String header = lines.get(idx).trim();
            definitions.add(parseEnemyDefinition(header));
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
        return new ParseResult(List.copyOf(definitions), List.copyOf(placements));
    }

    private static int skipEmpty(List<String> lines, int idx) {
        while (idx < lines.size() && lines.get(idx).trim().isEmpty()) {
            idx++;
        }
        return idx;
    }

    /**
     * First line of each enemy definition: logic fields, then {@code complex.bin, simple.bin} (Terminal Velocity) or
     * {@code sprite.txt, simple.bin} (Hellbender billboards — same trailing simple mesh).
     */
    private static boolean isEnemyDefinitionHeaderLine(String line) {
        String lower = line.toLowerCase(Locale.ROOT);
        if (!lower.contains(".bin")) {
            return false;
        }
        String[] p = line.split(",", -1);
        if (p.length < 2) {
            return false;
        }
        String complex = p[p.length - 2].trim().toLowerCase(Locale.ROOT);
        String simple = p[p.length - 1].trim().toLowerCase(Locale.ROOT);
        if (!simple.endsWith(".bin")) {
            return false;
        }
        return complex.endsWith(".bin") || complex.endsWith(".txt");
    }

    private static int findNextEnemyDefinitionHeaderLine(List<String> lines, int start) {
        for (int i = start; i < lines.size(); i++) {
            if (isEnemyDefinitionHeaderLine(lines.get(i))) {
                return i;
            }
        }
        return lines.size();
    }

    private static EnemyDefinition parseEnemyDefinition(String line) {
        String[] p = line.split(",", -1);
        if (p.length < 2) {
            return new EnemyDefinition(new int[0], "", "");
        }
        int prefixCount = Math.max(0, p.length - 2);
        int[] preBinFields = new int[prefixCount];
        for (int i = 0; i < prefixCount; i++) {
            preBinFields[i] = parseInt(p[i].trim(), 0);
        }
        return new EnemyDefinition(preBinFields, p[p.length - 2].trim(), p[p.length - 1].trim());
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
            if (!lastDefinition && isEnemyDefinitionHeaderLine(t)) {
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
            PodArchiveGroup group,
            TrackModelBinDecoder modelDecoder,
            String requestedName,
            LoadProgressListener progress) {
        String upper = requestedName.toUpperCase(Locale.ROOT);
        Optional<PodArchiveGroup.Resolved> resolved = group.locateAsset(upper);
        String canonical = resolved.map(r -> TrackDocument.modelBasenameKey(r.entry().name()))
                .filter(k -> !k.isBlank())
                .orElse(upper);
        TrackModel model = document.getOrCreateModel(canonical);
        model.setName(canonical);
        if (resolved.isEmpty()) {
            model.setMissingPodAsset(true);
            model.setData(null);
            model.getVertices().clear();
            model.getPolygons().clear();
            model.setGeometryDecoded(false);
            return;
        }
        model.setMissingPodAsset(false);
        model.setData(group.readBytes(resolved.get()));
        try {
            modelDecoder.decodeInto(model);
            if (model.getVertices().isEmpty()) {
                model.setMissingPodAsset(true);
            }
        } catch (IOException ex) {
            model.setMissingPodAsset(true);
            model.getVertices().clear();
            model.getPolygons().clear();
            progress.onProgress("Skipped model " + upper + ": " + ex.getMessage(), 0);
        }
    }

    /**
     * Maps TV-family DEF world coordinates into JTraxx {@code TrackBox} space: horizontal {@code x,z} (game Y-up) →
     * {@code position[0],position[1]} on the map plane, vertical game {@code y} → {@code position[2]} legacy height.
     *
     * <p>Terminal Velocity uses an origin at a corner: {@code wx,wz} are non-negative in the 256×256 cell space.
     * Hellbender uses {@link HellbenderFlightTerrainDefMapper} for wrapped fixed-point cell placement.
     */
    static int[] tvFamilyDefWorldToLegacyTriplet(TrackDocument document, int wx, int wy, int wz) {
        if (document.getTrackOrigin() == TrackOrigin.HELLBENDER) {
            return hellbenderDefAnchorTriplet(document, wx, wy, wz);
        }
        return tvFamilyStandardWorldToLegacyTriplet(document, wx, wy, wz);
    }

    /** Hellbender-only: map DEF placement directly into wrapped editor cell space with placement Y only. */
    private static int[] hellbenderDefAnchorTriplet(TrackDocument document, int rawX, int rawY, int rawZ) {
        int px = HellbenderFlightTerrainDefMapper.mapEditorX(document, rawX);
        int py = HellbenderFlightTerrainDefMapper.mapEditorY(document, rawZ);
        int pz = HellbenderFlightTerrainDefMapper.mapLegacyHeightFromDefY(rawY);
        return new int[] { px, py, pz };
    }

    private static void logGroundBoxSamples(TrackDocument document) {
        System.out.println(
                "[ground-box] RA layer: raw (x,y) = terrain grid indices 0..255; mapMid (x,y) = cell centre in editor"
                        + " units (grid*64+32), same plane as TrackBox position[0,1]. midZ = vertical sample.");
        int n = Math.min(4, document.getGroundBoxes().size());
        for (int i = 0; i < n; i++) {
            var g = document.getGroundBoxes().get(i);
            System.out.printf(
                    Locale.ROOT,
                    "[ground-box] sample %d rawGrid=(%d,%d) mapMid=(%d,%d) midZ=%d%n",
                    i,
                    g.getX(),
                    g.getY(),
                    g.getMidX(),
                    g.getMidY(),
                    g.getMidZ());
        }
    }

    private static boolean shouldLogDefInspection(int defIndex, int plIndex) {
        return DEBUG_DEF_INSPECTION && isDefInspectionWindow(defIndex, plIndex);
    }

    private static boolean isDefInspectionWindow(int defIndex, int plIndex) {
        if (defIndex == 32 && plIndex >= 179 && plIndex <= 187) {
            return true;
        }
        return defIndex == 21 && plIndex >= 56 && plIndex <= 87;
    }

    private static void logHellbenderDefObjectCells(
            TrackDocument document,
            int plIndex,
            int defIndex,
            String binName,
            int rawX,
            int rawZ,
            int[] editor) {
        int cell = ViewportDefinition.GRID_CELL_SIZE;
        double worldX = HellbenderFlightTerrainDefMapper.defXToWorldX(rawX);
        double worldZ = HellbenderFlightTerrainDefMapper.defZToWorldZ(rawZ);
        int terrainSize = document.terrainGridCells();
        double cellIdxX = wrappedHellbenderCellIndex(worldX, terrainSize);
        double cellIdxZ = wrappedHellbenderCellIndex(worldZ, terrainSize);
        int cellX = cell > 0 ? Math.floorDiv(editor[0], cell) : 0;
        int cellY = cell > 0 ? Math.floorDiv(editor[1], cell) : 0;
        System.out.printf(
                Locale.ROOT,
                "[def-object-cells] pl=%d defIdx=%d bin=%s rawXZ=(%d,%d) worldXZ=(%.6f,%.6f) terrainCellIdxXZ=(%.6f,%.6f)"
                        + " editorCellXY=(%d,%d) terrainSize=%d%n",
                plIndex,
                defIndex,
                binName,
                rawX,
                rawZ,
                worldX,
                worldZ,
                cellIdxX,
                cellIdxZ,
                cellX,
                cellY,
                terrainSize);
    }

    private static void logHellbenderDefPlacementHeight(
            TrackDocument document,
            int plIndex,
            int defIndex,
            String binName,
            int rawX,
            int rawY,
            int rawZ,
            int[] editor) {
        int cell = ViewportDefinition.GRID_CELL_SIZE;
        int cellX = cell > 0 ? Math.floorDiv(editor[0], cell) : 0;
        int cellY = cell > 0 ? Math.floorDiv(editor[1], cell) : 0;
        int terrainHeight = document.getTerrain().sampleLegacyHeightWholeAt(cellX, cellY);
        double worldY = rawY / HellbenderFlightTerrainDefMapper.DEF_FIXED_DIVISOR;
        int finalHeight = editor[2];
        int deltaFromTerrain = finalHeight - terrainHeight;
        String relation = deltaFromTerrain < 0 ? "underground" : (deltaFromTerrain == 0 ? "level" : "above");
        System.out.printf(
                Locale.ROOT,
                "[def-placement-height] pl=%d defIdx=%d bin=%s rawXYZ=(%d,%d,%d) worldY=%.6f finalPosZ=%d"
                        + " terrainHeight=%d delta=%d relation=%s%n",
                plIndex,
                defIndex,
                binName,
                rawX,
                rawY,
                rawZ,
                worldY,
                finalHeight,
                terrainHeight,
                deltaFromTerrain,
                relation);
    }

    private static void logHellbenderUndergroundPlacement(
            TrackDocument document, int plIndex, String binName, int rawX, int rawY, int rawZ, int[] editor) {
        int cell = ViewportDefinition.GRID_CELL_SIZE;
        int cellX = cell > 0 ? Math.floorDiv(editor[0], cell) : 0;
        int cellY = cell > 0 ? Math.floorDiv(editor[1], cell) : 0;
        int terrainHeight = document.getTerrain().sampleLegacyHeightWholeAt(cellX, cellY);
        int finalPosZ = editor[2];
        int delta = finalPosZ - terrainHeight;
        if (delta >= 0) {
            return;
        }
        System.out.printf(
                Locale.ROOT,
                "[def-underground] pl=%d bin=%s cellXY=(%d,%d) finalPosZ=%d terrainHeight=%d delta=%d rawXYZ=(%d,%d,%d)%n",
                plIndex,
                binName,
                cellX,
                cellY,
                finalPosZ,
                terrainHeight,
                delta,
                rawX,
                rawY,
                rawZ);
    }

    private static void logHellbenderDefDefinitions(
            TrackDocument document, List<EnemyDefinition> definitions, Map<Integer, Integer> instantiatedCounts) {
        float geometryDivisor = debugModelGeometryDivisor(document.getTrackOrigin());
        float altitudeScale = debugAltitudeScale();
        boolean baseZCorrectionApplied = debugBaseZCorrectionApplied(document.getTrackOrigin());
        for (int defIndex = 0; defIndex < definitions.size(); defIndex++) {
            int instantiated = instantiatedCounts.getOrDefault(defIndex, 0);
            if (instantiated <= 0) {
                continue;
            }
            EnemyDefinition def = definitions.get(defIndex);
            String selectedBin = def.binForHydration();
            TrackModel model = findModelByBasename(document, selectedBin);
            ModelBounds bounds = model != null ? ModelBounds.from(model) : null;
            String renderSummary;
            if (bounds == null) {
                renderSummary = String.format(
                        Locale.ROOT,
                        "geometryDivisor=%.1f altitudeScale=%.1f baseZCorrectionApplied=%s localZScale=0.75 noDecodedMesh",
                        geometryDivisor,
                        altitudeScale,
                        baseZCorrectionApplied ? "yes" : "no");
            } else {
                float renderedSpanX = (bounds.maxX() - bounds.minX()) / geometryDivisor;
                float renderedSpanY = (bounds.maxY() - bounds.minY()) / geometryDivisor;
                float renderedSpanZ = ((bounds.maxZ() - bounds.minZ()) / geometryDivisor) * 0.75f;
                float baseZCorrection = baseZCorrectionApplied ? (bounds.baseZ() / geometryDivisor) * 0.75f : 0.0f;
                renderSummary = String.format(
                        Locale.ROOT,
                        "geometryDivisor=%.1f altitudeScale=%.1f baseZCorrectionApplied=%s baseZCorrection=%.6f"
                                + " localZScale=0.75 renderedSpanXYZ=(%.6f,%.6f,%.6f)",
                        geometryDivisor,
                        altitudeScale,
                        baseZCorrectionApplied ? "yes" : "no",
                        baseZCorrection,
                        renderedSpanX,
                        renderedSpanY,
                        renderedSpanZ);
            }
            System.out.printf(
                    Locale.ROOT,
                    "[def-definition] defIdx=%d complex=%s simple=%s selected=%s preBinFields=[%s] instantiated=%d mesh=%s render=%s%n",
                    defIndex,
                    def.complexAsset(),
                    def.simpleAsset(),
                    selectedBin,
                    def.preBinFieldsCsv(),
                    instantiated,
                    bounds != null ? bounds.describe() : "missing",
                    renderSummary);
        }
    }

    private static TrackModel findModelByBasename(TrackDocument document, String requestedName) {
        String key = TrackDocument.modelBasenameKey(requestedName);
        for (TrackModel model : document.getModels()) {
            if (TrackDocument.modelBasenameKey(model.getName()).equals(key)) {
                return model;
            }
        }
        return null;
    }

    /**
     * Mirrors the current renderer-only geometry divisor choice for debug output without affecting runtime behavior.
     */
    private static float debugModelGeometryDivisor(TrackOrigin trackOrigin) {
        if (trackOrigin == TrackOrigin.TERMINAL_VELOCITY || trackOrigin == TrackOrigin.HELLBENDER) {
            return 256.0f;
        }
        return 64.0f;
    }

    /** Mirrors {@code SoftwareModelRenderer.ALTITUDE_SCALE} for debug correlation. */
    private static float debugAltitudeScale() {
        return 3.0f;
    }

    /** Mirrors the current renderer behavior for whether {@code baseZ} contributes to world Z. */
    private static boolean debugBaseZCorrectionApplied(TrackOrigin trackOrigin) {
        return true;
    }

    private record ModelBounds(int vertexCount, int baseZ, int minX, int maxX, int minY, int maxY, int minZ, int maxZ) {
        static ModelBounds from(TrackModel model) {
            if (model == null || model.getVertices().isEmpty()) {
                return null;
            }
            int minX = Integer.MAX_VALUE;
            int maxX = Integer.MIN_VALUE;
            int minY = Integer.MAX_VALUE;
            int maxY = Integer.MIN_VALUE;
            int minZ = Integer.MAX_VALUE;
            int maxZ = Integer.MIN_VALUE;
            for (var vertex : model.getVertices()) {
                minX = Math.min(minX, vertex.x());
                maxX = Math.max(maxX, vertex.x());
                minY = Math.min(minY, vertex.y());
                maxY = Math.max(maxY, vertex.y());
                minZ = Math.min(minZ, vertex.z());
                maxZ = Math.max(maxZ, vertex.z());
            }
            return new ModelBounds(model.getVertices().size(), model.getBaseZ(), minX, maxX, minY, maxY, minZ, maxZ);
        }

        String describe() {
            return String.format(
                    Locale.ROOT,
                    "vertexCount=%d baseZ=%d boundsX=%d..%d boundsY=%d..%d boundsZ=%d..%d",
                    vertexCount,
                    baseZ,
                    minX,
                    maxX,
                    minY,
                    maxY,
                    minZ,
                    maxZ);
        }
    }

    private static double wrappedHellbenderCellIndex(double world, int terrainCells) {
        if (terrainCells <= 0) {
            return 0;
        }
        double cellIdx = world / HellbenderFlightTerrainDefMapper.GROUND_XZ_SCALE;
        return cellIdx - Math.floor(cellIdx / terrainCells) * terrainCells;
    }

    private static void logDefInspectionLine(
            int plIndex, int defIndex, String binName, int rawX, int rawZ, int[] editor) {
        int cell = ViewportDefinition.GRID_CELL_SIZE;
        int cellX = cell > 0 ? Math.floorDiv(editor[0], cell) : 0;
        int cellY = cell > 0 ? Math.floorDiv(editor[1], cell) : 0;
        System.out.printf(
                Locale.ROOT,
                "[def-inspect] pl=%d defIdx=%d bin=%s rawXZ=(%d,%d) cell=(%d,%d) editorXY=(%d,%d)%n",
                plIndex,
                defIndex,
                binName,
                rawX,
                rawZ,
                cellX,
                cellY,
                editor[0],
                editor[1]);
    }

    private static void logDefPlacementDebug(
            TrackDocument document,
            int plIndex,
            int defIndex,
            String binName,
            int rawX,
            int rawY,
            int rawZ,
            int[] editor) {
        int cell = ViewportDefinition.GRID_CELL_SIZE;
        boolean hb = document.getTrackOrigin() == TrackOrigin.HELLBENDER;
        int half = cell / 2;
        int cellX =
                cell > 0
                        ? Math.floorDiv(editor[0] - (hb ? 0 : half), cell)
                        : 0;
        int cellY =
                cell > 0
                        ? Math.floorDiv(editor[1] - (hb ? 0 : half), cell)
                        : 0;
        String mode = hb ? "hellbender-terrain" : "tv";
        System.out.printf(
                Locale.ROOT,
                "[def-place] pl=%d defIdx=%d bin=%s raw=(%d,%d,%d) mapXY=(%d,%d) height=%d cell=(%d,%d) %s%n",
                plIndex,
                defIndex,
                binName,
                rawX,
                rawY,
                rawZ,
                editor[0],
                editor[1],
                editor[2],
                cellX,
                cellY,
                mode);
    }

    private static int[] tvFamilyStandardWorldToLegacyTriplet(TrackDocument document, int wx, int wy, int wz) {
        int g = document.terrainGridCells();
        int gx = Math.floorMod(wx >> 20, g);
        int gz = Math.floorMod(wz >> 20, g);
        int extent = document.trackWorldExtent();
        int cell = ViewportDefinition.GRID_CELL_SIZE;
        int half = cell / 2;
        int px = Math.floorMod(gx * cell + half, extent);
        int py = Math.floorMod(gz * cell + half, extent);
        int pz = clampInt(wy >> 15, 0, 255);
        return new int[] { px, py, pz };
    }

    private static int clampInt(int value, int min, int max) {
        if (value < min) {
            return min;
        }
        if (value > max) {
            return max;
        }
        return value;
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
