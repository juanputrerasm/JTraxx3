package com.mtm2.jtraxx.io.podtrack;

import com.mtm2.jtraxx.io.pod.PodArchive;
import com.mtm2.jtraxx.io.pod.PodArchiveReader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * Builds {@linkplain PodTrackLoader.PodTrackChoice track picker rows} from an in-memory {@link PodArchive} without
 * prescribing how the archive was obtained (single read from disk vs. reused handle). MTM-family PODs list
 * {@code .SIT} entries; TV-family PODs list surface {@code .LVL} entries (tunnel terrain slots excluded).
 */
final class PodTrackChoiceCatalog {
    private PodTrackChoiceCatalog() {
    }

    /**
     * Reads {@code podPath} from disk then {@link #listPodTrackChoices(PodArchive, Path)}.
     */
    static List<PodTrackLoader.PodTrackChoice> listPodTrackChoices(Path podPath) throws IOException {
        return listPodTrackChoices(new PodArchiveReader().read(podPath), podPath);
    }

    /**
     * When any {@code .SIT} entries exist, lists only those (MTM-family / TrackEd); otherwise lists TV-family surface
     * {@code .LVL} entries whose terrain slot is not a tunnel world. Never inspects LVL slots when SIT tracks are present.
     */
    static List<PodTrackLoader.PodTrackChoice> listPodTrackChoices(PodArchive archive, Path podPath) throws IOException {
        List<PodArchive.Entry> sitEntries = archive.getEntriesByExtension(".SIT");
        if (!sitEntries.isEmpty()) {
            List<PodTrackLoader.PodTrackChoice> out = new ArrayList<>(sitEntries.size());
            for (int i = 0; i < sitEntries.size(); i++) {
                PodArchive.Entry entry = sitEntries.get(i);
                byte[] sitBytes = archive.getEntryBytes(entry);
                String label = displayNameForSitEntry(sitBytes, entry);
                out.add(new PodTrackLoader.PodTrackChoice(i, entry.name(), label, false));
            }
            return List.copyOf(out);
        }
        List<PodArchive.Entry> lvlEntries = tvFamilySurfaceLvlEntries(archive);
        if (lvlEntries.isEmpty()) {
            if (!archive.getEntriesByExtension(".LVL").isEmpty()) {
                throw new IOException(
                        "No surface LVL tracks in POD (only tunnel/interior levels). Tunnel levels are not supported.");
            }
            throw new IOException("No SIT or LVL tracks found in POD archive: " + podPath);
        }
        List<PodTrackLoader.PodTrackChoice> out = new ArrayList<>(lvlEntries.size());
        for (int i = 0; i < lvlEntries.size(); i++) {
            PodArchive.Entry entry = lvlEntries.get(i);
            byte[] lvlBytes = archive.getEntryBytes(entry);
            String label = displayNameForLvlEntry(lvlBytes, entry);
            out.add(new PodTrackLoader.PodTrackChoice(i, entry.name(), label, false));
        }
        return List.copyOf(out);
    }

    /**
     * Returns {@code .LVL} entries suitable as TV-family primary levels: terrain slot line must not reference a
     * tunnel {@code .TNL} world.
     */
    static List<PodArchive.Entry> tvFamilySurfaceLvlEntries(PodArchive archive) {
        List<PodArchive.Entry> all = archive.getEntriesByExtension(".LVL");
        List<PodArchive.Entry> out = new ArrayList<>();
        for (PodArchive.Entry e : all) {
            if (!tvFamilyLvlTerrainSlotIsTunnel(archive.getEntryBytes(e))) {
                out.add(e);
            }
        }
        return out;
    }

    /**
     * Reads the third line of a TV-family {@code .LVL} text header as the terrain resource; tunnel interiors use a
     * {@code .TNL} slot instead of surface terrain.
     */
    static boolean tvFamilyLvlTerrainSlotIsTunnel(byte[] lvlBytes) {
        List<String> lines = linesFromBytes(lvlBytes);
        if (lines.size() < 3) {
            return false;
        }
        String slot2 = lines.get(2).trim().toUpperCase(Locale.ROOT);
        return slot2.endsWith(".TNL");
    }

    /** Locates an embedded {@code TRAXXV1} / {@code TRAXXV2} magic offset inside a SIT blob. */
    static int indexOfTraxxBinary(byte[] bytes) {
        if (bytes == null || bytes.length < 7) {
            return -1;
        }
        for (int i = 0; i <= bytes.length - 7; i++) {
            if (bytes[i] == 'T'
                    && bytes[i + 1] == 'R'
                    && bytes[i + 2] == 'A'
                    && bytes[i + 3] == 'X'
                    && bytes[i + 4] == 'X'
                    && bytes[i + 5] == 'V'
                    && (bytes[i + 6] == '1' || bytes[i + 6] == '2')) {
                return i;
            }
        }
        return -1;
    }

    static List<String> linesFromBytes(byte[] data) {
        String text = new String(data, StandardCharsets.ISO_8859_1);
        return Arrays.stream(text.split("\n", -1))
                .map(line -> line.endsWith("\r") ? line.substring(0, line.length() - 1) : line)
                .toList();
    }

    private static String displayNameForLvlEntry(byte[] lvlBytes, PodArchive.Entry entry) {
        return displayNameForLvlLines(linesFromBytes(lvlBytes), entry);
    }

    private static String displayNameForLvlLines(List<String> lines, PodArchive.Entry entry) {
        if (lines.size() > 1) {
            String hint = lines.get(1).trim();
            if (!hint.isEmpty() && !hint.equalsIgnoreCase("null")) {
                int dot = hint.lastIndexOf('.');
                String base = dot > 0 ? hint.substring(0, dot) : hint;
                if (!base.isBlank() && !base.equalsIgnoreCase("null")) {
                    return base;
                }
            }
        }
        return prettyLvlEntryTitle(entry);
    }

    private static String prettyLvlEntryTitle(PodArchive.Entry entry) {
        String name = entry.title();
        String upper = name.toUpperCase(Locale.ROOT);
        if (upper.endsWith(".LVL")) {
            name = name.substring(0, name.length() - 4);
        }
        return name;
    }

    private static String displayNameForSitEntry(byte[] sitBytes, PodArchive.Entry entry) {
        int txxStart = indexOfTraxxBinary(sitBytes);
        byte[] textPart = txxStart >= 0 ? Arrays.copyOfRange(sitBytes, 0, txxStart) : sitBytes;
        List<String> lines = linesFromBytes(textPart);
        Optional<String> raceName = readLineAfterLabel(lines, "!Race Track Name");
        if (raceName.isPresent()) {
            String trimmed = raceName.get().trim();
            if (!trimmed.isEmpty()) {
                return trimmed;
            }
        }
        return prettySitEntryTitle(entry);
    }

    private static Optional<String> readLineAfterLabel(List<String> lines, String label) {
        int index = indexOfLabelLine(lines, label);
        if (index >= 0 && index + 1 < lines.size()) {
            return Optional.of(lines.get(index + 1));
        }
        return Optional.empty();
    }

    private static int indexOfLabelLine(List<String> lines, String value) {
        for (int i = 0; i < lines.size(); i++) {
            if (lines.get(i).equals(value)) {
                return i;
            }
        }
        return -1;
    }

    private static String prettySitEntryTitle(PodArchive.Entry entry) {
        String name = entry.title();
        String upper = name.toUpperCase(Locale.ROOT);
        if (upper.endsWith(".SIT")) {
            name = name.substring(0, name.length() - 4);
        }
        return name;
    }
}
