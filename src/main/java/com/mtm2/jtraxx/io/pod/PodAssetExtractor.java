package com.mtm2.jtraxx.io.pod;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;

/**
 * Extracts reusable art and model assets from a POD archive.
 */
public final class PodAssetExtractor {
    private final PodArchiveReader archiveReader = new PodArchiveReader();

    public ExtractionResult extractModelsAndArt(Path podPath, Path outputFolder) throws IOException {
        PodArchive archive = archiveReader.read(podPath);
        int extracted = 0;
        int skipped = 0;
        long bytesWritten = 0;

        Files.createDirectories(outputFolder);
        for (PodArchive.Entry entry : archive.getEntries()) {
            if (!isModelOrArt(entry.name())) {
                skipped++;
                continue;
            }
            Path relative = safeRelativePath(entry.name());
            if (relative == null) {
                skipped++;
                continue;
            }
            Path target = outputFolder.resolve(relative).normalize();
            if (!target.startsWith(outputFolder.normalize())) {
                skipped++;
                continue;
            }
            Path parent = target.getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }
            byte[] data = archive.getEntryBytes(entry);
            Files.write(target, data);
            extracted++;
            bytesWritten += data.length;
        }

        return new ExtractionResult(extracted, skipped, bytesWritten, outputFolder);
    }

    private static boolean isModelOrArt(String entryName) {
        String normalized = entryName.replace('/', '\\').toUpperCase(Locale.ROOT);
        return normalized.startsWith("ART\\") || normalized.startsWith("MODELS\\");
    }

    private static Path safeRelativePath(String entryName) {
        String normalized = entryName.replace('\\', '/');
        Path relative = Path.of(normalized).normalize();
        if (relative.isAbsolute()) {
            return null;
        }
        for (Path part : relative) {
            if ("..".equals(part.toString())) {
                return null;
            }
        }
        return relative;
    }

    public record ExtractionResult(int extractedEntries, int skippedEntries, long bytesWritten, Path outputFolder) {
    }
}
