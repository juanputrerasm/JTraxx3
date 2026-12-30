package com.mtm2.jtraxx.io.pod;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import openphotex.OpenPhotexException;
import openphotex.pod.PodParser;

/** Reads a POD archive's directory with OpenPhotex. */
public final class PodArchiveReader {
    public PodArchive read(Path path) throws IOException {
        byte[] bytes = Files.readAllBytes(path);
        try {
            openphotex.pod.PodArchive pod = PodParser.parsePod(bytes);
            List<PodArchive.Entry> entries = pod.entries().stream()
                    .map(entry -> new PodArchive.Entry(entry.name(), entry.length(), entry.offset()))
                    .toList();
            for (PodArchive.Entry entry : entries) {
                if (entry.offset() + entry.length() > bytes.length) {
                    throw new IOException("POD entry exceeds file size: " + entry.name());
                }
            }
            return new PodArchive(pod.comment(), bytes, entries);
        } catch (OpenPhotexException ex) {
            throw new IOException(path.getFileName() + " is not a readable POD archive: " + ex.getMessage(), ex);
        }
    }
}
