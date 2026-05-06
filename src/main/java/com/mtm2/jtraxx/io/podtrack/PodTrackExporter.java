package com.mtm2.jtraxx.io.podtrack;

import com.mtm2.jtraxx.domain.track.TrackDocument;
import com.mtm2.jtraxx.io.pod.PodArchiveWriter;
import com.mtm2.jtraxx.io.txx.TxxTrackWriter;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;

/**
 * Writes a minimal single-entry POD whose sole {@code .SIT} body concatenates a short TrackEd-style text header
 * (LVL/display lines) with a {@link TxxTrackWriter} binary payload, matching the shape consumed by
 * {@link EmbeddedTxxTrackLoader}.
 */
public final class PodTrackExporter {
    private final PodArchiveWriter archiveWriter = new PodArchiveWriter();
    private final TxxTrackWriter txxWriter = new TxxTrackWriter();

    /**
     * Serializes {@code document} to TXX bytes, wraps them in a generated {@code .SIT} name, and writes one POD blob.
     */
    public void write(TrackDocument document, Path podPath) throws IOException {
        String sitName = defaultSitName(document);
        byte[] sitBody = buildSitBody(document);
        archiveWriter.write(
                podPath,
                document.getComment(),
                List.of(new PodArchiveWriter.Blob(sitName, sitBody)));
    }

    private byte[] buildSitBody(TrackDocument document) {
        ByteArrayOutputStream out = new ByteArrayOutputStream(65536);
        String head = lvlLine(document) + "\n\n" + displayLine(document) + "\n";
        out.writeBytes(head.getBytes(StandardCharsets.ISO_8859_1));
        out.writeBytes(txxWriter.writeToBytes(document));
        return out.toByteArray();
    }

    private static String lvlLine(TrackDocument document) {
        String prefix = document.getPrefix();
        if (prefix == null || prefix.isBlank()) {
            prefix = document.getTrackName();
        }
        if (prefix == null || prefix.isBlank()) {
            prefix = "TRACK";
        }
        prefix = prefix.trim();
        return prefix.toUpperCase(Locale.ROOT).endsWith(".LVL") ? prefix : prefix + ".LVL";
    }

    private static String displayLine(TrackDocument document) {
        if (document.getLocaleName() != null && !document.getLocaleName().isBlank()) {
            return document.getLocaleName().trim();
        }
        if (document.getTrackName() != null && !document.getTrackName().isBlank()) {
            return document.getTrackName().trim();
        }
        return "Untitled";
    }

    private static String defaultSitName(TrackDocument document) {
        String base = document.getTrackName();
        if (base == null || base.isBlank()) {
            base = document.getPrefix();
        }
        if (base == null || base.isBlank()) {
            base = "TRACK";
        }
        base = base.trim().replaceAll("[^A-Za-z0-9_]", "_");
        if (base.length() > 27) {
            base = base.substring(0, 27);
        }
        return (base + ".SIT").toUpperCase(Locale.ROOT);
    }
}
