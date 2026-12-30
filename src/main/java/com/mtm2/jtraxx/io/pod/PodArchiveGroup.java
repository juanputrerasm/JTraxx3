package com.mtm2.jtraxx.io.pod;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * Searches multiple {@link PodArchive} instances in order (e.g. CDROM.POD then STARTUP.POD) so TV-family install
 * assets referenced from a level can be resolved from the usual sidecar containers.
 */
public final class PodArchiveGroup {

    public record Resolved(PodArchive archive, PodArchive.Entry entry) {}

    private final List<PodArchive> archives;

    public PodArchiveGroup(List<PodArchive> archives) {
        if (archives == null || archives.isEmpty()) {
            throw new IllegalArgumentException("archives");
        }
        this.archives = List.copyOf(archives);
    }

    /** Single-archive group (MTM embedded LVL / SIT sidecar path). */
    public static PodArchiveGroup single(PodArchive archive) {
        return new PodArchiveGroup(List.of(archive));
    }

    public PodArchive primary() {
        return archives.get(0);
    }

    public List<PodArchive> archives() {
        return archives;
    }

    public byte[] readBytes(Resolved resolved) {
        return resolved.archive().getEntryBytes(resolved.entry());
    }

    /** The entry with this path, or the first with this file name. */
    public Optional<Resolved> locateAsset(String title) {
        String u = upper(title);
        if (u.isBlank()) {
            return Optional.empty();
        }
        String bare = u.substring(u.lastIndexOf('\\') + 1);
        for (PodArchive archive : archives) {
            Optional<PodArchive.Entry> hit = archive.findEntry(u).or(() -> archive.findEntryByTitle(bare));
            if (hit.isPresent()) {
                return Optional.of(new Resolved(archive, hit.get()));
            }
        }
        return Optional.empty();
    }

    /**
     * {@code title} in {@code folder} when it is there, else anywhere. A track may have a texture with the name of its
     * terrain.
     */
    public Optional<Resolved> locateIn(String folder, String title) {
        String path = folder + "\\" + upper(title);
        for (PodArchive archive : archives) {
            Optional<PodArchive.Entry> hit = archive.findEntry(path);
            if (hit.isPresent()) {
                return Optional.of(new Resolved(archive, hit.get()));
            }
        }
        return locateAsset(title);
    }

    public Optional<byte[]> find(String title) {
        return locateAsset(title).map(this::readBytes);
    }

    public Optional<byte[]> findIn(String folder, String title) {
        return locateIn(folder, title).map(this::readBytes);
    }

    /**
     * Reads {@code primaryPath} then attaches common sibling archives (STARTUP / DISK / GAME) from the same
     * directory.
     */
    public static PodArchiveGroup open(Path primaryPath, PodArchiveReader reader) throws IOException {
        return withFallbacks(reader.read(primaryPath), primaryPath, reader);
    }

    /** Same as {@link #open(Path, PodArchiveReader)} but reuses an already-read primary archive. */
    public static PodArchiveGroup withFallbacks(PodArchive primary, Path primaryPath, PodArchiveReader reader) {
        List<PodArchive> list = new ArrayList<>();
        list.add(primary);
        Path parent = primaryPath.getParent();
        if (parent != null) {
            Path normPrimary = primaryPath.toAbsolutePath().normalize();
            for (String extra : new String[] {"STARTUP.POD", "DISK.POD", "GAME.POD"}) {
                Path candidate = parent.resolve(extra).normalize();
                if (!Files.isRegularFile(candidate)) {
                    continue;
                }
                if (candidate.toAbsolutePath().normalize().equals(normPrimary)) {
                    continue;
                }
                try {
                    list.add(reader.read(candidate));
                } catch (IOException ignored) {
                    // Skip unreadable optional archives
                }
            }
        }
        return new PodArchiveGroup(list);
    }

    private static String upper(String value) {
        return value == null ? "" : value.trim().replace('/', '\\').toUpperCase(Locale.ROOT);
    }
}

