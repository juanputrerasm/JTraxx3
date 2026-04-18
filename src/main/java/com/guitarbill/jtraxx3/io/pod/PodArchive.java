package com.guitarbill.jtraxx3.io.pod;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;

/**
 * In-memory representation of a legacy POD archive.
 */
public final class PodArchive {

    private final String comment;
    private final byte[] bytes;
    private final List<Entry> entries;

    PodArchive(String comment, byte[] bytes, List<Entry> entries) {
        this.comment = Objects.requireNonNull(comment);
        this.bytes = Objects.requireNonNull(bytes);
        this.entries = List.copyOf(entries);
    }

    public String getComment() {
        return comment;
    }

    public List<Entry> getEntries() {
        return entries;
    }

    public List<Entry> getEntriesByExtension(String extension) {
        String normalized = extension.toUpperCase(Locale.ROOT);
        List<Entry> matches = new ArrayList<>();
        for (Entry entry : entries) {
            if (entry.name().toUpperCase(Locale.ROOT).endsWith(normalized)) {
                matches.add(entry);
            }
        }
        return matches;
    }

    public Optional<Entry> findEntry(String name) {
        String normalized = name.toUpperCase(Locale.ROOT);
        for (Entry entry : entries) {
            if (entry.name().toUpperCase(Locale.ROOT).equals(normalized)) {
                return Optional.of(entry);
            }
        }
        return Optional.empty();
    }

    public Optional<Entry> findEntryByTitle(String name) {
        String normalized = name.toUpperCase(Locale.ROOT);
        for (Entry entry : entries) {
            if (entry.title().equals(normalized)) {
                return Optional.of(entry);
            }
        }
        return Optional.empty();
    }

    public byte[] getEntryBytes(Entry entry) {
        int start = Math.toIntExact(entry.offset());
        int end = Math.toIntExact(entry.offset() + entry.length());
        return java.util.Arrays.copyOfRange(bytes, start, end);
    }

    public record Entry(String name, long length, long offset) {
        public String title() {
            int slash = Math.max(name.lastIndexOf('/'), name.lastIndexOf('\\'));
            return (slash >= 0 ? name.substring(slash + 1) : name).toUpperCase(Locale.ROOT);
        }
    }
}
