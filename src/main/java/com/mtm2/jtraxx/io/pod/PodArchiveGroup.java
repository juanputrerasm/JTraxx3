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

    /**
     * Locates an entry the same way {@link PodTrackLoader} resolves level resources: full path, title, then
     * {@code DATA\} + title when the name has no directory prefix.
     */
    public Optional<Resolved> locateAsset(String title) {
        String u = upper(title);
        if (u.isBlank()) {
            return Optional.empty();
        }
        for (PodArchive archive : archives) {
            Optional<PodArchive.Entry> hit =
                    archive.findEntry(u).or(() -> archive.findEntryByTitle(u));
            if (hit.isEmpty() && !u.startsWith("DATA\\")) {
                hit = archive.findEntry("DATA\\" + u).or(() -> archive.findEntryByTitle(u));
            }
            if (hit.isPresent()) {
                return Optional.of(new Resolved(archive, hit.get()));
            }
        }
        return Optional.empty();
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
        return value == null ? "" : value.trim().toUpperCase(Locale.ROOT);
    }
}

