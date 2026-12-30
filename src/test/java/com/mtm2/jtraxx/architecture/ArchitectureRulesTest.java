package com.mtm2.jtraxx.architecture;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

class ArchitectureRulesTest {
    private static final Path SOURCE_ROOT = Path.of("src/main/java");
    private static final Pattern IMPORT_PATTERN = Pattern.compile("^import\\s+([^;]+);", Pattern.MULTILINE);

    @Test
    void domainTrackDoesNotImportOuterLayers() throws IOException {
        assertNoImports(
                "com/mtm2/jtraxx/domain/track",
                List.of(
                        "com.mtm2.jtraxx.app.",
                        "com.mtm2.jtraxx.editor.",
                        "com.mtm2.jtraxx.io.",
                        "com.mtm2.jtraxx.render.",
                        "com.mtm2.jtraxx.ui."));
    }

    @Test
    void softwareRendererDoesNotImportIoUiAppOrEditor() throws IOException {
        assertNoImports(
                "com/mtm2/jtraxx/render/software",
                List.of(
                        "com.mtm2.jtraxx.app.",
                        "com.mtm2.jtraxx.editor.",
                        "com.mtm2.jtraxx.io.",
                        "com.mtm2.jtraxx.ui."));
    }

    @Test
    void gpuRendererDoesNotImportIoUiAppOrEditor() throws IOException {
        assertNoImports(
                "com/mtm2/jtraxx/render/gpu",
                List.of(
                        "com.mtm2.jtraxx.app.",
                        "com.mtm2.jtraxx.editor.",
                        "com.mtm2.jtraxx.io.",
                        "com.mtm2.jtraxx.ui."));
    }

    @Test
    void podPackageStaysArchiveFocused() throws IOException {
        assertNoImports(
                "com/mtm2/jtraxx/io/pod",
                List.of(
                        "com.mtm2.jtraxx.domain.track.",
                        "com.mtm2.jtraxx.editor.",
                        "com.mtm2.jtraxx.render.",
                        "com.mtm2.jtraxx.ui."));
    }

    @Test
    void mainWindowUsesAppAndEditorForFileAndEditServices() throws IOException {
        Path window = SOURCE_ROOT.resolve("com/mtm2/jtraxx/ui/window/JTraxxMainWindow.java");
        List<String> blocked = importsOf(window).stream()
                .filter(name -> name.startsWith("com.mtm2.jtraxx.io.pod.")
                        || name.startsWith("com.mtm2.jtraxx.io.podtrack.")
                        || name.startsWith("com.mtm2.jtraxx.io.txx."))
                .toList();

        assertTrue(blocked.isEmpty(), () -> "JTraxxMainWindow imports file-family services directly: " + blocked);
    }

    private static void assertNoImports(String relativePackagePath, List<String> blockedPrefixes) throws IOException {
        Path root = SOURCE_ROOT.resolve(relativePackagePath);
        List<String> violations = new ArrayList<>();
        if (!Files.isDirectory(root)) {
            return;
        }
        try (var paths = Files.walk(root)) {
            for (Path path : paths.filter(path -> path.toString().endsWith(".java")).toList()) {
                for (String importName : importsOf(path)) {
                    for (String blocked : blockedPrefixes) {
                        if (importName.startsWith(blocked)) {
                            violations.add(SOURCE_ROOT.relativize(path) + " imports " + importName);
                        }
                    }
                }
            }
        }
        assertTrue(violations.isEmpty(), () -> String.join(System.lineSeparator(), violations));
    }

    private static List<String> importsOf(Path path) throws IOException {
        String source = Files.readString(path);
        Matcher matcher = IMPORT_PATTERN.matcher(source);
        List<String> imports = new ArrayList<>();
        while (matcher.find()) {
            imports.add(matcher.group(1));
        }
        return imports;
    }
}
