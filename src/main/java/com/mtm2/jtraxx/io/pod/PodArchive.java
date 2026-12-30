package com.mtm2.jtraxx.io.pod;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * In-memory representation of a legacy POD archive.
 */
public final class PodArchive {

    private final String comment;
    private final byte[] bytes;
    private final List<Entry> entries;
    /** The first entry of each path and of each title, as the games look them up. */
    private final Map<String, Entry> byPath = new HashMap<>();
    private final Map<String, Entry> byTitle = new HashMap<>();

    PodArchive(String comment, byte[] bytes, List<Entry> entries) {
        this.comment = Objects.requireNonNull(comment);
        this.bytes = Objects.requireNonNull(bytes);
        this.entries = List.copyOf(entries);
        for (Entry entry : this.entries) {
            byPath.putIfAbsent(key(entry.name()), entry);
            byTitle.putIfAbsent(entry.title(), entry);
        }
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
        return Optional.ofNullable(byPath.get(key(name)));
    }

    public Optional<Entry> findEntryByTitle(String name) {
        return Optional.ofNullable(byTitle.get(key(name)));
    }

    private static String key(String name) {
        return name.replace('/', '\\').toUpperCase(Locale.ROOT);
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
