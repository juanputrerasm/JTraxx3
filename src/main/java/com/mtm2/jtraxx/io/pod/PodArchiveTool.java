package com.mtm2.jtraxx.io.pod;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Read-only embedded POD tooling shared by CLI and future UI commands.
 */
public final class PodArchiveTool {
    private final PodArchiveReader archiveReader = new PodArchiveReader();

    public PodListing list(Path podPath) throws IOException {
        PodArchive archive = archiveReader.read(podPath);
        List<ListingEntry> entries = new ArrayList<>();
        long totalBytes = 0;
        for (PodArchive.Entry entry : archive.getEntries()) {
            entries.add(new ListingEntry(entry.name(), entry.length(), entry.offset()));
            totalBytes += entry.length();
        }
        entries.sort(Comparator.comparing(ListingEntry::name, String.CASE_INSENSITIVE_ORDER));
        return new PodListing(archive.getComment(), entries, totalBytes);
    }

    public record PodListing(String comment, List<ListingEntry> entries, long totalBytes) {
    }

    public record ListingEntry(String name, long length, long offset) {
    }
}
