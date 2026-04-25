package com.mtm2.jtraxx.prefs;

import com.mtm2.jtraxx.render.api.ViewportDefinition;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Portable replacement for registry-backed legacy preferences.
 */
public record ApplicationPreferences(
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
        boolean showSelectionText,
        boolean showCrosshair,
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
        boolean lockViewAltitude) {

    private static final Pattern STRING_FIELD = Pattern.compile("\"([^\"]+)\"\\s*:\\s*(null|\"((?:\\\\.|[^\"])*)\")");
    private static final Pattern NUMBER_FIELD = Pattern.compile("\"([^\"]+)\"\\s*:\\s*(-?\\d+(?:\\.\\d+)?)");
    private static final Pattern BOOLEAN_FIELD = Pattern.compile("\"([^\"]+)\"\\s*:\\s*(true|false)");

    public static ApplicationPreferences defaults() {
        return new ApplicationPreferences(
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
                ViewportDefinition.WaterRenderStyle.TEXTURED_TINT,
                1.0f,
                ViewportDefinition.TerrainGridExtentMode.SQUARE_WORLD_AABB,
                8192,
                8192,
                1800,
                35.0,
                -24.0,
                false);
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
                booleanValue(json, "showSelectionText", d.showSelectionText()),
                booleanValue(json, "showCrosshair", d.showCrosshair()),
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
                booleanValue(json, "lockViewAltitude", d.lockViewAltitude()));
    }

    private String toJson() {
        return "{\n"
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
                + "  \"showSelectionText\": " + showSelectionText + ",\n"
                + "  \"showCrosshair\": " + showCrosshair + ",\n"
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
                + "  \"lockViewAltitude\": " + lockViewAltitude + "\n"
                + "}\n";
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
}
