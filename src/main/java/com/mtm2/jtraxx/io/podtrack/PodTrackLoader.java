package com.mtm2.jtraxx.io.podtrack;

import com.mtm2.jtraxx.app.LoadProgressListener;
import com.mtm2.jtraxx.domain.track.TrackDocument;
import com.mtm2.jtraxx.io.sit.SitTrackOriginDetector;
import com.mtm2.jtraxx.io.bin.TrackModelBinDecoder;
import com.mtm2.jtraxx.io.lvl.LvlTrackLoader;
import com.mtm2.jtraxx.io.pod.PodArchive;
import com.mtm2.jtraxx.io.pod.PodArchiveGroup;
import com.mtm2.jtraxx.io.pod.PodArchiveReader;
import com.mtm2.jtraxx.io.raw.GroundBoxLayerLoader;
import com.mtm2.jtraxx.io.sit.PodSitTrackLoader;
import com.mtm2.jtraxx.io.tex.TexTextureListLoader;
import com.mtm2.jtraxx.io.tty.TtyMetadataLoader;
import com.mtm2.jtraxx.io.txx.TxxTrackReader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * First-pass loader for the legacy POD plus SIT/LVL/TEX/TTY metadata flow.
 *
 * <p>This intentionally focuses on portable track semantics before model,
 * texture-remapping, and software rendering parity are implemented.
 */
public final class PodTrackLoader {

    /**
     * One selectable track inside a POD (embedded {@code .SIT} or Terminal-Reality {@code .LVL}).
     *
     * @param trackIndex index passed to {@link #load(Path, int)}
     * @param entryName full POD entry path (e.g. {@code LEVELS\\FOO.SIT} or {@code LEVELS\\FOO.LVL})
     * @param displayName human-facing label (race / level name when present, else derived from entry)
     */
    public record PodTrackChoice(int trackIndex, String entryName, String displayName, boolean tunnelWorld) {
        public PodTrackChoice(int trackIndex, String entryName, String displayName) {
            this(trackIndex, entryName, displayName, false);
        }

        /** Text for multi-track pickers: title, tunnel hint, and full POD entry path. */
        public String listLabel() {
            String tunnelMark = tunnelWorld ? "tunnel · " : "";
            return displayName + " — " + tunnelMark + entryName;
        }
    }

    private final PodArchiveReader archiveReader = new PodArchiveReader();
    private final TrackModelBinDecoder modelDecoder = new TrackModelBinDecoder();
    private final LvlTrackLoader lvlTrackLoader;
    private final PodSitTrackLoader podSitTrackLoader;
    private final LoadProgressListener progressListener;

    public PodTrackLoader() {
        this(LoadProgressListener.NONE);
    }

    public PodTrackLoader(LoadProgressListener progressListener) {
        this.progressListener = progressListener != null ? progressListener : LoadProgressListener.NONE;
        GroundBoxLayerLoader groundBoxLayerLoader = new GroundBoxLayerLoader(this.progressListener);
        PodModelAssetLoader modelAssetLoader = new PodModelAssetLoader(this.progressListener, modelDecoder);
        TexTextureListLoader texTextureListLoader = new TexTextureListLoader(this.progressListener);
        TtyMetadataLoader ttyMetadataLoader = new TtyMetadataLoader();
        this.lvlTrackLoader = new LvlTrackLoader(
                this.progressListener,
                modelDecoder,
                groundBoxLayerLoader,
                modelAssetLoader,
                texTextureListLoader,
                ttyMetadataLoader);
        this.podSitTrackLoader = new PodSitTrackLoader(
                this.progressListener,
                groundBoxLayerLoader,
                modelAssetLoader,
                texTextureListLoader,
                ttyMetadataLoader);
    }

    /**
     * Lists {@code .SIT} tracks when present; otherwise {@code .LVL} entries (Terminal Velocity family PODs).
     */
    public static List<PodTrackChoice> listPodTrackChoices(Path podPath) throws IOException {
        PodArchive archive = new PodArchiveReader().read(podPath);
        List<PodArchive.Entry> sitEntries = archive.getEntriesByExtension(".SIT");
        if (!sitEntries.isEmpty()) {
            List<PodTrackChoice> out = new ArrayList<>(sitEntries.size());
            for (int i = 0; i < sitEntries.size(); i++) {
                PodArchive.Entry entry = sitEntries.get(i);
                byte[] sitBytes = archive.getEntryBytes(entry);
                String label = displayNameForSitEntry(sitBytes, entry);
                out.add(new PodTrackChoice(i, entry.name(), label, false));
            }
            return List.copyOf(out);
        }
        List<PodArchive.Entry> lvlEntries = flightSurfaceLvlEntries(archive);
        if (lvlEntries.isEmpty()) {
            if (!archive.getEntriesByExtension(".LVL").isEmpty()) {
                throw new IOException(
                        "No surface LVL tracks in POD (only tunnel/interior levels). Tunnel levels are not supported.");
            }
            throw new IOException("No SIT or LVL tracks found in POD archive: " + podPath);
        }
        List<PodTrackChoice> out = new ArrayList<>(lvlEntries.size());
        for (int i = 0; i < lvlEntries.size(); i++) {
            PodArchive.Entry entry = lvlEntries.get(i);
            byte[] lvlBytes = archive.getEntryBytes(entry);
            String label = displayNameForLvlEntry(lvlBytes, entry);
            out.add(new PodTrackChoice(i, entry.name(), label, false));
        }
        return List.copyOf(out);
    }

    public TrackDocument load(Path podPath, int trackIndex) throws IOException {
        progress("Opening POD archive", 5);
        PodArchive archive = archiveReader.read(podPath);
        List<PodArchive.Entry> sitEntries = archive.getEntriesByExtension(".SIT");
        if (!sitEntries.isEmpty()) {
            if (trackIndex < 0 || trackIndex >= sitEntries.size()) {
                throw new IOException("Track index out of range: " + trackIndex);
            }

            TrackDocument document = new TrackDocument();
            document.setSourceName(podPath.getFileName().toString());
            document.setComment(archive.getComment());
            progress("Reading SIT metadata", 12);
            PodArchive.Entry sitEntry = sitEntries.get(trackIndex);
            byte[] sitBytes = archive.getEntryBytes(sitEntry);
            int embeddedTxxOffset = indexOfTraxxBinary(sitBytes);
            if (embeddedTxxOffset >= 0) {
                List<String> preambleLines = linesFromSitBytes(Arrays.copyOfRange(sitBytes, 0, embeddedTxxOffset));
                TrackDocument.TrackOrigin preambleOrigin = SitTrackOriginDetector.fromSitLines(preambleLines);
                TrackDocument.TrackOrigin magicOrigin =
                        SitTrackOriginDetector.fromEmbeddedTraxxMagic(sitBytes, embeddedTxxOffset);
                TrackDocument.TrackOrigin resolvedOrigin = resolveEmbeddedTrackOrigin(preambleOrigin, magicOrigin);
                TrackDocument embedded = new TxxTrackReader(progressListener)
                        .readWithReport(
                                Arrays.copyOfRange(sitBytes, embeddedTxxOffset, sitBytes.length),
                                sitEntry.name(),
                                podPath.getParent())
                        .document();
                embedded.setTrackOrigin(resolvedOrigin);
                embedded.setComment(archive.getComment());
                progress("POD track loaded", 95);
                return embedded;
            }
            podSitTrackLoader.load(document, archive, sitEntry);
            progress("POD track loaded", 95);
            return document;
        }

        List<PodArchive.Entry> lvlEntries = flightSurfaceLvlEntries(archive);
        if (!lvlEntries.isEmpty()) {
            // Single POD only (multi-POD sibling chain disabled).
            PodArchiveGroup group = PodArchiveGroup.single(archive);
            return loadTerminalRealityPod(podPath, group, lvlEntries, trackIndex);
        }
        if (!archive.getEntriesByExtension(".LVL").isEmpty()) {
            throw new IOException(
                    "This POD only contains tunnel/interior .LVL files (terrain slot uses .TNL). "
                            + "Tunnel levels are not supported in JTraxx.");
        }

        throw new IOException("No SIT or LVL tracks found in POD archive: " + podPath);
    }

    /** Levels whose terrain slot references {@code .TNL} instead of {@code .RAW} (interior tunnel runs). */
    private static List<PodArchive.Entry> flightSurfaceLvlEntries(PodArchive archive) {
        List<PodArchive.Entry> all = archive.getEntriesByExtension(".LVL");
        List<PodArchive.Entry> out = new ArrayList<>();
        for (PodArchive.Entry e : all) {
            if (!isTunnelFlightLvl(archive.getEntryBytes(e))) {
                out.add(e);
            }
        }
        return out;
    }

    private TrackDocument loadTerminalRealityPod(
            Path podPath, PodArchiveGroup group, List<PodArchive.Entry> lvlEntries, int trackIndex) throws IOException {
        if (trackIndex < 0 || trackIndex >= lvlEntries.size()) {
            throw new IOException("Track index out of range: " + trackIndex);
        }
        PodArchive primary = group.primary();
        TrackDocument document = new TrackDocument();
        document.setSourceName(podPath.getFileName().toString());
        document.setComment(primary.getComment());
        document.setTrackOrigin(FlightPodOriginDetector.fromPodCommentAndPath(primary.getComment(), podPath));
        PodArchive.Entry lvlEntry = lvlEntries.get(trackIndex);
        if (isTunnelFlightLvl(primary.getEntryBytes(lvlEntry))) {
            throw new IOException(
                    "Tunnel/interior level is not supported (terrain references .TNL). Open a surface level instead.");
        }
        progress("Reading flight level " + lvlEntry.name(), 12);
        lvlTrackLoader.loadTerminalRealityLvl(document, group, lvlEntry);
        progress("POD track loaded", 95);
        return document;
    }

    private static String displayNameForLvlEntry(byte[] lvlBytes, PodArchive.Entry entry) {
        return displayNameForLvlLines(linesFromSitBytes(lvlBytes), entry);
    }

    /** Tunnel interior levels reference a {@code .TNL} in the slot that normally holds terrain {@code .RAW}. */
    private static boolean isTunnelFlightLvl(byte[] lvlBytes) {
        List<String> lines = linesFromSitBytes(lvlBytes);
        if (lines.size() < 3) {
            return false;
        }
        String slot2 = lines.get(2).trim().toUpperCase(Locale.ROOT);
        return slot2.endsWith(".TNL");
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

    private static TrackDocument.TrackOrigin resolveEmbeddedTrackOrigin(
            TrackDocument.TrackOrigin preambleOrigin, TrackDocument.TrackOrigin magicOrigin) {
        if (preambleOrigin == TrackDocument.TrackOrigin.CPR) {
            return TrackDocument.TrackOrigin.CPR;
        }
        if (preambleOrigin == TrackDocument.TrackOrigin.MTM2) {
            return TrackDocument.TrackOrigin.MTM2;
        }
        if (preambleOrigin == TrackDocument.TrackOrigin.MTM1) {
            return magicOrigin == TrackDocument.TrackOrigin.MTM2
                    ? TrackDocument.TrackOrigin.MTM2
                    : TrackDocument.TrackOrigin.MTM1;
        }
        if (magicOrigin != TrackDocument.TrackOrigin.UNKNOWN) {
            return magicOrigin;
        }
        return TrackDocument.TrackOrigin.MTM2;
    }

    private void progress(String message, int percent) {
        progressListener.onProgress(message, percent);
    }

    private static int indexOfTraxxBinary(byte[] bytes) {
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

    private static String displayNameForSitEntry(byte[] sitBytes, PodArchive.Entry entry) {
        int txxStart = indexOfTraxxBinary(sitBytes);
        byte[] textPart = txxStart >= 0 ? Arrays.copyOfRange(sitBytes, 0, txxStart) : sitBytes;
        List<String> lines = linesFromSitBytes(textPart);
        Optional<String> raceName = readLineAfterLabel(lines, "!Race Track Name");
        if (raceName.isPresent()) {
            String trimmed = raceName.get().trim();
            if (!trimmed.isEmpty()) {
                return trimmed;
            }
        }
        return prettySitEntryTitle(entry);
    }

    private static List<String> linesFromSitBytes(byte[] data) {
        String text = new String(data, StandardCharsets.ISO_8859_1);
        return Arrays.stream(text.split("\n", -1))
                .map(line -> line.endsWith("\r") ? line.substring(0, line.length() - 1) : line)
                .toList();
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



