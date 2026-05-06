package com.mtm2.jtraxx.io.def;

import com.mtm2.jtraxx.domain.track.TrackBox;
import com.mtm2.jtraxx.domain.track.TrackGroundBox;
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
import java.util.List;
import java.util.Locale;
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
 * {@code y} is height ({@code 2^15} units per terrain height step). Hellbender horizontal coords use
 * {@link HellbenderFlightTerrainDefMapper} (RAW-sized terrain flip, 64-wide cell ring flip, 16.16 world, scale 8,
 * {@code worldMin}, yaw +180°). DEF {@code Y} is not used for horizontal projection (height only:
 * {@code >> 15}).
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
        if (document.getTrackOrigin() == TrackOrigin.HELLBENDER) {
            prepareHellbenderWorldOrigin(document, parsed.definitions(), placements);
            if (DEBUG_DEF_PLACEMENT) {
                logGroundBoxSamples(document);
            }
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
                            ? new int[] {
                                HellbenderFlightTerrainDefMapper.mapEditorX(document, wx),
                                HellbenderFlightTerrainDefMapper.mapEditorY(document, wz),
                                wy >> 15
                            }
                            : tvFamilyDefWorldToLegacyTriplet(document, wx, wy, wz);
            if (DEBUG_DEF_PLACEMENT) {
                logDefPlacementDebug(document, plIndex, pl.defIndex(), binName, wx, wy, wz, triplet);
            }
            if (DEBUG_DEF_OBJECT_CELLS && document.getTrackOrigin() == TrackOrigin.HELLBENDER) {
                logHellbenderDefObjectCells(document, plIndex, pl.defIndex(), binName, wx, wz, triplet);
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
            int yawRaw = pl.yaw();
            if (document.getTrackOrigin() == TrackOrigin.HELLBENDER) {
                yawRaw = (yawRaw + 32768) & 0xFFFF;
            }
            box.setPsi((float) (yawRaw * TR_ANGLE_TO_RADIANS));
            document.getBoxes().add(box);
            hydrateModelLenient(document, group, modelDecoder, binName, progress);
        }
    }

    private record EnemyDefinition(String complexAsset, String simpleAsset) {
        /** BIN path used for TRI geometry when the complex asset is not a mesh ({@code .txt} billboards). */
        String binForHydration() {
            String c = complexAsset.toUpperCase(Locale.ROOT);
            if (c.endsWith(".BIN")) {
                return c;
            }
            String s = simpleAsset.toUpperCase(Locale.ROOT);
            return s.endsWith(".BIN") ? s : c;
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
            return new EnemyDefinition("", "");
        }
        return new EnemyDefinition(p[p.length - 2].trim(), p[p.length - 1].trim());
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
     * Hellbender uses {@link HellbenderFlightTerrainDefMapper} with world bounds (min/max) set by {@link #loadObjects}
     * from terrain and placements.
     */
    static int[] tvFamilyDefWorldToLegacyTriplet(TrackDocument document, int wx, int wy, int wz) {
        if (document.getTrackOrigin() == TrackOrigin.HELLBENDER) {
            return new int[] {
                HellbenderFlightTerrainDefMapper.mapEditorX(document, wx),
                HellbenderFlightTerrainDefMapper.mapEditorY(document, wz),
                wy >> 15
            };
        }
        return tvFamilyStandardWorldToLegacyTriplet(document, wx, wy, wz);
    }

    /**
     * Hellbender: world axis-aligned bounds from ground-box corners ({@code grid × groundXZScale}), placements that
     * will spawn boxes, and world {@code (0,0)} so the heightfield origin matches editor {@code (0,0)} (first occupied
     * ground column may be &gt; 0 without shifting DEF space).
     */
    private static void prepareHellbenderWorldOrigin(
            TrackDocument document, List<EnemyDefinition> definitions, List<Placement> placements) {
        double minWx = Double.POSITIVE_INFINITY;
        double minWz = Double.POSITIVE_INFINITY;
        double maxWx = Double.NEGATIVE_INFINITY;
        double maxWz = Double.NEGATIVE_INFINITY;
        for (TrackGroundBox gb : document.getGroundBoxes()) {
            double wx = gb.getX() * HellbenderFlightTerrainDefMapper.GROUND_XZ_SCALE;
            double wz = gb.getY() * HellbenderFlightTerrainDefMapper.GROUND_XZ_SCALE;
            minWx = Math.min(minWx, wx);
            minWz = Math.min(minWz, wz);
            maxWx = Math.max(maxWx, wx);
            maxWz = Math.max(maxWz, wz);
        }
        for (Placement pl : placements) {
            if (!hellbenderPlacementSpawnsTrackBox(definitions, pl)) {
                continue;
            }
            double px = pl.x() / HellbenderFlightTerrainDefMapper.DEF_FIXED_DIVISOR;
            double pz = pl.z() / HellbenderFlightTerrainDefMapper.DEF_FIXED_DIVISOR;
            minWx = Math.min(minWx, px);
            minWz = Math.min(minWz, pz);
            maxWx = Math.max(maxWx, px);
            maxWz = Math.max(maxWz, pz);
        }
        if (!Double.isFinite(minWx)) {
            document.clearHellbenderWorldBounds();
            if (DEBUG_DEF_PLACEMENT) {
                logHellbenderWorldOrigin(document, 0, 0, 0, 0, false);
            }
            return;
        }
        minWx = Math.min(minWx, 0.0);
        minWz = Math.min(minWz, 0.0);
        if (maxWx < minWx + 1e-9) {
            maxWx = minWx + HellbenderFlightTerrainDefMapper.GROUND_XZ_SCALE;
        }
        if (maxWz < minWz + 1e-9) {
            maxWz = minWz + HellbenderFlightTerrainDefMapper.GROUND_XZ_SCALE;
        }
        document.setHellbenderWorldBounds(minWx, minWz, maxWx, maxWz);
        if (DEBUG_DEF_PLACEMENT) {
            logHellbenderWorldOrigin(document, minWx, minWz, maxWx, maxWz, true);
        }
    }

    private static boolean hellbenderPlacementSpawnsTrackBox(List<EnemyDefinition> definitions, Placement pl) {
        if (pl.strength() == 0) {
            return false;
        }
        if (pl.defIndex() < 0 || pl.defIndex() >= definitions.size()) {
            return false;
        }
        String binName = definitions.get(pl.defIndex()).binForHydration();
        return !binName.isBlank() && binName.endsWith(".BIN");
    }

    private static void logHellbenderWorldOrigin(
            TrackDocument document,
            double minWx,
            double minWz,
            double maxWx,
            double maxWz,
            boolean hadSamples) {
        double spanX = maxWx - minWx;
        double spanZ = maxWz - minWz;
        double nominal =
                HellbenderFlightTerrainDefMapper.nominalWorldSpanTerrainCells(document.terrainGridCells());
        boolean warnX = hadSamples && spanX > nominal + 1.0;
        boolean warnZ = hadSamples && spanZ > nominal + 1.0;
        System.out.printf(
                Locale.ROOT,
                "[hellbender-def-world] worldMin=(%.4f,%.4f) extent=(%.4f,%.4f) nominalSpan=%.0f gridCells=%d groundBoxes=%d"
                        + " warnSpan=%s%n",
                minWx,
                minWz,
                spanX,
                spanZ,
                nominal,
                document.terrainGridCells(),
                document.getGroundBoxes().size(),
                (warnX || warnZ) ? "X/Z" : "no");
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
        double cellIdxX = Double.NaN;
        double cellIdxZ = Double.NaN;
        if (document.isHellbenderWorldBoundsSet()) {
            cellIdxX = (worldX - document.getHellbenderWorldMinX()) / HellbenderFlightTerrainDefMapper.GROUND_XZ_SCALE;
            cellIdxZ = (worldZ - document.getHellbenderWorldMinZ()) / HellbenderFlightTerrainDefMapper.GROUND_XZ_SCALE;
        }
        int cellX = cell > 0 ? Math.floorDiv(editor[0], cell) : 0;
        int cellY = cell > 0 ? Math.floorDiv(editor[1], cell) : 0;
        int terrainSize = document.terrainGridCells();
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
        int gMax = Math.max(0, g - 1);
        int gx = clampInt(wx >> 20, 0, gMax);
        int gz = clampInt(wz >> 20, 0, gMax);
        int extent = document.trackWorldExtent();
        int maxWorld = Math.max(0, extent - 1);
        int cell = ViewportDefinition.GRID_CELL_SIZE;
        int half = cell / 2;
        int px = clampInt(gx * cell + half, 0, maxWorld);
        int py = clampInt(gz * cell + half, 0, maxWorld);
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




