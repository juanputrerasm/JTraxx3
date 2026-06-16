package com.mtm2.jtraxx.prefs;

import com.mtm2.jtraxx.render.api.ViewportDefinition;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Portable replacement for registry-backed legacy preferences.
 */
public record ApplicationPreferences(
        boolean showHellbenderUndergroundDefObjects,
        Path artFolder,
        Path modelsFolder,
        Path podFolder,
        Path sitFolder,
        Path soundFolder,
        int zoomPercent,
        boolean showCourses,
        boolean showObjects,
        boolean showGroundBoxes,
        boolean showModelGrid,
        boolean showGroundBoxGrid,
        boolean terrainOccludesObjectAndGroundBoxGrids,
        boolean showSelectionText,
        boolean showViewportCoordinateLabel,
        boolean showWater,
        boolean showBackdrop,
        boolean showColliderBoxes,
        ViewportDefinition.WaterRenderStyle waterRenderStyle,
        float displayGamma,
        ViewportDefinition.TerrainGridExtentMode terrainGridExtentMode,
        int cameraX,
        int cameraY,
        int cameraZ,
        double yawDegrees,
        double pitchDegrees,
        boolean lockViewAltitude,
        boolean sidebarViewExpanded,
        boolean sidebarCameraExpanded,
        int cameraMoveStep,
        double cameraTurnStep,
        double cameraAcceleration,
        List<Path> recentTrackPaths,
        boolean autosaveEnabled,
        int autosaveIntervalMinutes,
        boolean autosaveKeepOriginal,
        int colorSkyTop,
        int colorSkyBottom,
        int colorTopDownGrid,
        int colorTerrainWire,
        int colorObjOutline,
        int colorCourse,
        int terrainBrushWidth,
        int terrainBrushHeight) {
    private static final String SHOW_HB_UNDERGROUND_PROPERTY = "jtraxx.showHellbenderUndergroundDefObjects";

    private static final Pattern STRING_FIELD = Pattern.compile("\"([^\"]+)\"\\s*:\\s*(null|\"((?:\\\\.|[^\"])*)\")");
    private static final Pattern NUMBER_FIELD = Pattern.compile("\"([^\"]+)\"\\s*:\\s*(-?\\d+(?:\\.\\d+)?)");
    private static final Pattern BOOLEAN_FIELD = Pattern.compile("\"([^\"]+)\"\\s*:\\s*(true|false)");

    public static ApplicationPreferences defaults() {
        return new ApplicationPreferences(
                Boolean.getBoolean(SHOW_HB_UNDERGROUND_PROPERTY),
                null,
                null,
                null,
                null,
                null,
                60,
                true,
                true,
                true,
                true,
                true,
                true,
                true,
                true,
                true,
                true,
                true,
                ViewportDefinition.WaterRenderStyle.TEXTURED_TINT,
                1.0f,
                ViewportDefinition.TerrainGridExtentMode.SQUARE_WORLD_AABB,
                8192,
                8192,
                1800,
                35.0,
                -24.0,
                false,
                true,
                false,
                48,
                2.0,
                1.8,
                List.of(),
                false,
                5,
                false,
                0xFFBCD6E7,
                0xFFBCD6E7,
                0xA0FFFFFF,
                0xFF00CC44,
                0xFFFFFFFF,
                0xFFFF4040,
                5,
                5);
    }

    public static Path preferencesPath() {
        String appData = System.getenv("APPDATA");
        if (appData != null && !appData.isBlank()) {
            return Path.of(appData, "JTraxx", "preferences.json");
        }
        return Path.of(System.getProperty("user.home", "."), ".jtraxx", "preferences.json");
    }

    public static ApplicationPreferences load() {
        Path path = preferencesPath();
        if (!Files.isRegularFile(path)) {
            return defaults();
        }
        try {
            return parse(Files.readString(path, StandardCharsets.UTF_8));
        } catch (IOException | IllegalArgumentException ex) {
            return defaults();
        }
    }

    public void save() throws IOException {
        Path path = preferencesPath();
        Path parent = path.getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }
        Files.writeString(path, toJson(), StandardCharsets.UTF_8);
    }

    private static ApplicationPreferences parse(String json) {
        ApplicationPreferences d = defaults();
        return new ApplicationPreferences(
                booleanValue(json, "showHellbenderUndergroundDefObjects", d.showHellbenderUndergroundDefObjects()),
                pathValue(json, "artFolder", d.artFolder()),
                pathValue(json, "modelsFolder", d.modelsFolder()),
                pathValue(json, "podFolder", d.podFolder()),
                pathValue(json, "sitFolder", d.sitFolder()),
                pathValue(json, "soundFolder", d.soundFolder()),
                intValue(json, "zoomPercent", d.zoomPercent()),
                booleanValue(json, "showCourses", d.showCourses()),
                booleanValue(json, "showObjects", d.showObjects()),
                booleanValue(json, "showGroundBoxes", d.showGroundBoxes()),
                booleanValue(json, "showModelGrid", d.showModelGrid()),
                booleanValue(json, "showGroundBoxGrid", d.showGroundBoxGrid()),
                booleanValue(
                        json,
                        "terrainOccludesObjectAndGroundBoxGrids",
                        d.terrainOccludesObjectAndGroundBoxGrids()),
                booleanValue(json, "showSelectionText", d.showSelectionText()),
                booleanValue(
                        json,
                        "showViewportCoordinateLabel",
                        booleanValue(json, "showCrosshair", d.showViewportCoordinateLabel())),
                booleanValue(json, "showWater", d.showWater()),
                booleanValue(json, "showBackdrop", d.showBackdrop()),
                booleanValue(json, "showColliderBoxes", d.showColliderBoxes()),
                enumValue(
                        json,
                        "waterRenderStyle",
                        ViewportDefinition.WaterRenderStyle.class,
                        d.waterRenderStyle()),
                floatValue(json, "displayGamma", d.displayGamma()),
                enumValue(
                        json,
                        "terrainGridExtentMode",
                        ViewportDefinition.TerrainGridExtentMode.class,
                        d.terrainGridExtentMode()),
                intValue(json, "cameraX", d.cameraX()),
                intValue(json, "cameraY", d.cameraY()),
                intValue(json, "cameraZ", d.cameraZ()),
                doubleValue(json, "yawDegrees", d.yawDegrees()),
                doubleValue(json, "pitchDegrees", d.pitchDegrees()),
                booleanValue(json, "lockViewAltitude", d.lockViewAltitude()),
                booleanValue(json, "sidebarViewExpanded", d.sidebarViewExpanded()),
                booleanValue(json, "sidebarCameraExpanded", d.sidebarCameraExpanded()),
                intValue(json, "cameraMoveStep", d.cameraMoveStep()),
                doubleValue(json, "cameraTurnStep", d.cameraTurnStep()),
                doubleValue(json, "cameraAcceleration", d.cameraAcceleration()),
                parseRecentTrackPaths(json),
                booleanValue(json, "autosaveEnabled", d.autosaveEnabled()),
                intValue(json, "autosaveIntervalMinutes", d.autosaveIntervalMinutes()),
                booleanValue(json, "autosaveKeepOriginal", d.autosaveKeepOriginal()),
                colorValue(json, "colorSkyTop", d.colorSkyTop()),
                colorValue(json, "colorSkyBottom", d.colorSkyBottom()),
                colorValue(json, "colorTopDownGrid", d.colorTopDownGrid()),
                colorValue(json, "colorTerrainWire", d.colorTerrainWire()),
                colorValue(json, "colorObjOutline", d.colorObjOutline()),
                colorValue(json, "colorCourse", d.colorCourse()),
                intValue(json, "terrainBrushWidth", d.terrainBrushWidth()),
                intValue(json, "terrainBrushHeight", d.terrainBrushHeight()));
    }

    private String toJson() {
        return "{\n"
                + "  \"showHellbenderUndergroundDefObjects\": " + showHellbenderUndergroundDefObjects + ",\n"
                + "  \"artFolder\": " + jsonPath(artFolder) + ",\n"
                + "  \"modelsFolder\": " + jsonPath(modelsFolder) + ",\n"
                + "  \"podFolder\": " + jsonPath(podFolder) + ",\n"
                + "  \"sitFolder\": " + jsonPath(sitFolder) + ",\n"
                + "  \"soundFolder\": " + jsonPath(soundFolder) + ",\n"
                + "  \"zoomPercent\": " + zoomPercent + ",\n"
                + "  \"showCourses\": " + showCourses + ",\n"
                + "  \"showObjects\": " + showObjects + ",\n"
                + "  \"showGroundBoxes\": " + showGroundBoxes + ",\n"
                + "  \"showModelGrid\": " + showModelGrid + ",\n"
                + "  \"showGroundBoxGrid\": " + showGroundBoxGrid + ",\n"
                + "  \"terrainOccludesObjectAndGroundBoxGrids\": " + terrainOccludesObjectAndGroundBoxGrids + ",\n"
                + "  \"showSelectionText\": " + showSelectionText + ",\n"
                + "  \"showViewportCoordinateLabel\": " + showViewportCoordinateLabel + ",\n"
                + "  \"showWater\": " + showWater + ",\n"
                + "  \"showBackdrop\": " + showBackdrop + ",\n"
                + "  \"showColliderBoxes\": " + showColliderBoxes + ",\n"
                + "  \"waterRenderStyle\": \"" + waterRenderStyle.name() + "\",\n"
                + "  \"displayGamma\": " + String.format(Locale.US, "%.2f", displayGamma) + ",\n"
                + "  \"terrainGridExtentMode\": \"" + terrainGridExtentMode.name() + "\",\n"
                + "  \"cameraX\": " + cameraX + ",\n"
                + "  \"cameraY\": " + cameraY + ",\n"
                + "  \"cameraZ\": " + cameraZ + ",\n"
                + "  \"yawDegrees\": " + String.format(Locale.US, "%.2f", yawDegrees) + ",\n"
                + "  \"pitchDegrees\": " + String.format(Locale.US, "%.2f", pitchDegrees) + ",\n"
                + "  \"lockViewAltitude\": " + lockViewAltitude + ",\n"
                + "  \"sidebarViewExpanded\": " + sidebarViewExpanded + ",\n"
                + "  \"sidebarCameraExpanded\": " + sidebarCameraExpanded + ",\n"
                + "  \"cameraMoveStep\": " + cameraMoveStep + ",\n"
                + "  \"cameraTurnStep\": " + String.format(Locale.US, "%.2f", cameraTurnStep) + ",\n"
                + "  \"cameraAcceleration\": " + String.format(Locale.US, "%.2f", cameraAcceleration) + ",\n"
                + "  \"recentTrackPaths\": " + jsonPathArray(recentTrackPaths) + ",\n"
                + "  \"autosaveEnabled\": " + autosaveEnabled + ",\n"
                + "  \"autosaveIntervalMinutes\": " + autosaveIntervalMinutes + ",\n"
                + "  \"autosaveKeepOriginal\": " + autosaveKeepOriginal + ",\n"
                + "  \"colorSkyTop\": \"" + colorHex(colorSkyTop) + "\",\n"
                + "  \"colorSkyBottom\": \"" + colorHex(colorSkyBottom) + "\",\n"
                + "  \"colorTopDownGrid\": \"" + colorHex(colorTopDownGrid) + "\",\n"
                + "  \"colorTerrainWire\": \"" + colorHex(colorTerrainWire) + "\",\n"
                + "  \"colorObjOutline\": \"" + colorHex(colorObjOutline) + "\",\n"
                + "  \"colorCourse\": \"" + colorHex(colorCourse) + "\",\n"
                + "  \"terrainBrushWidth\": " + terrainBrushWidth + ",\n"
                + "  \"terrainBrushHeight\": " + terrainBrushHeight + "\n"
                + "}\n";
    }

    /** Most-recent-first; keeps at most ten distinct paths. */
    public ApplicationPreferences withRecentTrackLoaded(Path path) {
        if (path == null) {
            return this;
        }
        Path normalized;
        try {
            normalized = path.toAbsolutePath().normalize();
        } catch (Exception ex) {
            return this;
        }
        List<Path> merged = new ArrayList<>(10);
        merged.add(normalized);
        for (Path p : recentTrackPaths) {
            if (merged.size() >= 10) {
                break;
            }
            if (p == null) {
                continue;
            }
            Path n;
            try {
                n = p.toAbsolutePath().normalize();
            } catch (Exception ex) {
                n = p;
            }
            if (!n.equals(normalized)) {
                merged.add(n);
            }
        }
        return new ApplicationPreferences(
                showHellbenderUndergroundDefObjects,
                artFolder,
                modelsFolder,
                podFolder,
                sitFolder,
                soundFolder,
                zoomPercent,
                showCourses,
                showObjects,
                showGroundBoxes,
                showModelGrid,
                showGroundBoxGrid,
                terrainOccludesObjectAndGroundBoxGrids,
                showSelectionText,
                showViewportCoordinateLabel,
                showWater,
                showBackdrop,
                showColliderBoxes,
                waterRenderStyle,
                displayGamma,
                terrainGridExtentMode,
                cameraX,
                cameraY,
                cameraZ,
                yawDegrees,
                pitchDegrees,
                lockViewAltitude,
                sidebarViewExpanded,
                sidebarCameraExpanded,
                cameraMoveStep,
                cameraTurnStep,
                cameraAcceleration,
                List.copyOf(merged),
                autosaveEnabled,
                autosaveIntervalMinutes,
                autosaveKeepOriginal,
                colorSkyTop,
                colorSkyBottom,
                colorTopDownGrid,
                colorTerrainWire,
                colorObjOutline,
                colorCourse,
                terrainBrushWidth,
                terrainBrushHeight);
    }

    public ApplicationPreferences withoutRecentTrack(Path path) {
        if (path == null || recentTrackPaths.isEmpty()) {
            return this;
        }
        Path target;
        try {
            target = path.toAbsolutePath().normalize();
        } catch (Exception ex) {
            target = path;
        }
        List<Path> kept = new ArrayList<>();
        for (Path p : recentTrackPaths) {
            if (p == null) {
                continue;
            }
            Path n;
            try {
                n = p.toAbsolutePath().normalize();
            } catch (Exception ex) {
                n = p;
            }
            if (!n.equals(target)) {
                kept.add(p);
            }
        }
        return new ApplicationPreferences(
                showHellbenderUndergroundDefObjects,
                artFolder,
                modelsFolder,
                podFolder,
                sitFolder,
                soundFolder,
                zoomPercent,
                showCourses,
                showObjects,
                showGroundBoxes,
                showModelGrid,
                showGroundBoxGrid,
                terrainOccludesObjectAndGroundBoxGrids,
                showSelectionText,
                showViewportCoordinateLabel,
                showWater,
                showBackdrop,
                showColliderBoxes,
                waterRenderStyle,
                displayGamma,
                terrainGridExtentMode,
                cameraX,
                cameraY,
                cameraZ,
                yawDegrees,
                pitchDegrees,
                lockViewAltitude,
                sidebarViewExpanded,
                sidebarCameraExpanded,
                cameraMoveStep,
                cameraTurnStep,
                cameraAcceleration,
                List.copyOf(kept),
                autosaveEnabled,
                autosaveIntervalMinutes,
                autosaveKeepOriginal,
                colorSkyTop,
                colorSkyBottom,
                colorTopDownGrid,
                colorTerrainWire,
                colorObjOutline,
                colorCourse,
                terrainBrushWidth,
                terrainBrushHeight);
    }

    private static String jsonPathArray(List<Path> paths) {
        if (paths == null || paths.isEmpty()) {
            return "[]";
        }
        StringBuilder sb = new StringBuilder("[ ");
        int n = Math.min(10, paths.size());
        for (int i = 0; i < n; i++) {
            if (i > 0) {
                sb.append(", ");
            }
            sb.append(jsonPath(paths.get(i)));
        }
        sb.append(" ]");
        return sb.toString();
    }

    private static List<Path> parseRecentTrackPaths(String json) {
        int keyPos = json.indexOf("\"recentTrackPaths\"");
        if (keyPos < 0) {
            return List.of();
        }
        int lb = json.indexOf('[', keyPos);
        if (lb < 0) {
            return List.of();
        }
        int rb = json.indexOf(']', lb);
        if (rb < 0 || rb <= lb) {
            return List.of();
        }
        String inner = json.substring(lb + 1, rb);
        List<Path> out = new ArrayList<>();
        Matcher m = Pattern.compile("\"((?:\\\\.|[^\"])*)\"|null").matcher(inner);
        while (m.find() && out.size() < 10) {
            String token = m.group(0);
            if (token.equals("null")) {
                continue;
            }
            String escaped = m.group(1);
            if (escaped == null) {
                continue;
            }
            String s = unescape(escaped);
            if (s.isBlank()) {
                continue;
            }
            try {
                out.add(Path.of(s));
            } catch (Exception ignored) {
            }
        }
        return List.copyOf(out);
    }

    private static String jsonPath(Path path) {
        return path == null ? "null" : "\"" + escape(path.toString()) + "\"";
    }

    private static String escape(String value) {
        return value.replace("\\", "\\\\").replace("\"", "\\\"");
    }

    private static String unescape(String value) {
        StringBuilder result = new StringBuilder(value.length());
        boolean escaping = false;
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (escaping) {
                result.append(c);
                escaping = false;
            } else if (c == '\\') {
                escaping = true;
            } else {
                result.append(c);
            }
        }
        return result.toString();
    }

    private static Path pathValue(String json, String name, Path fallback) {
        String value = stringValue(json, name, null);
        return value == null || value.isBlank() ? fallback : Path.of(value);
    }

    private static String stringValue(String json, String name, String fallback) {
        Matcher matcher = STRING_FIELD.matcher(json);
        while (matcher.find()) {
            if (name.equals(matcher.group(1))) {
                return "null".equals(matcher.group(2)) ? null : unescape(matcher.group(3));
            }
        }
        return fallback;
    }

    private static int intValue(String json, String name, int fallback) {
        return (int) Math.round(doubleValue(json, name, fallback));
    }

    private static float floatValue(String json, String name, float fallback) {
        return (float) doubleValue(json, name, fallback);
    }

    private static double doubleValue(String json, String name, double fallback) {
        Matcher matcher = NUMBER_FIELD.matcher(json);
        while (matcher.find()) {
            if (name.equals(matcher.group(1))) {
                return Double.parseDouble(matcher.group(2));
            }
        }
        return fallback;
    }

    private static String colorHex(int argb) {
        return String.format("%08X", argb & 0xFFFFFFFFL);
    }

    private static int colorValue(String json, String name, int fallback) {
        String value = stringValue(json, name, null);
        if (value == null || value.isBlank()) {
            return fallback;
        }
        try {
            String hex = value.startsWith("#") ? value.substring(1) : value;
            return (int) Long.parseLong(hex, 16);
        } catch (NumberFormatException ex) {
            return fallback;
        }
    }

    private static boolean booleanValue(String json, String name, boolean fallback) {
        Matcher matcher = BOOLEAN_FIELD.matcher(json);
        while (matcher.find()) {
            if (name.equals(matcher.group(1))) {
                return Boolean.parseBoolean(matcher.group(2));
            }
        }
        return fallback;
    }

    private static <E extends Enum<E>> E enumValue(String json, String name, Class<E> type, E fallback) {
        String value = stringValue(json, name, null);
        if (value == null || value.isBlank()) {
            return fallback;
        }
        try {
            return Enum.valueOf(type, value);
        } catch (IllegalArgumentException ex) {
            return fallback;
        }
    }

    public boolean effectiveShowHellbenderUndergroundDefObjects() {
        return showHellbenderUndergroundDefObjects || Boolean.getBoolean(SHOW_HB_UNDERGROUND_PROPERTY);
    }
}
