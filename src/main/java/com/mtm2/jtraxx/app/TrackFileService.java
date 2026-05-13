package com.mtm2.jtraxx.app;

import com.mtm2.jtraxx.domain.track.TrackDocument;
import com.mtm2.jtraxx.io.pod.PodAssetExtractor;
import com.mtm2.jtraxx.io.podtrack.PodTrackExporter;
import com.mtm2.jtraxx.io.podtrack.PodTrackLoader;
import com.mtm2.jtraxx.io.txx.TxxTrackWriter;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;

/**
 * Application-facing track file operations used by the desktop shell.
 */
public final class TrackFileService {
    private final PodAssetExtractor assetExtractor = new PodAssetExtractor();
    private final PodTrackExporter podTrackExporter = new PodTrackExporter();
    private final TxxTrackWriter txxTrackWriter = new TxxTrackWriter();

    /**
     * Opens a POD once; use {@link #listPodTrackChoices(OpenedTrackPod)} then pass the same instance to
     * {@link TrackDocumentLoader#loadWithReport(Path, int, LoadProgressListener, OpenedTrackPod)}.
     */
    public OpenedTrackPod openPod(Path podPath) throws IOException {
        return OpenedTrackPod.read(podPath);
    }

    /** Lists tracks using an archive already read via {@link #openPod(Path)}. */
    public List<PodTrackChoice> listPodTrackChoices(OpenedTrackPod opened) throws IOException {
        return mapChoices(PodTrackLoader.listPodTrackChoices(opened.archive(), opened.path()));
    }

    /** Lists tracks by reading the POD from disk (convenience when a second read on load is acceptable). */
    public List<PodTrackChoice> listPodTrackChoices(Path podPath) throws IOException {
        return mapChoices(PodTrackLoader.listPodTrackChoices(podPath));
    }

    private static List<PodTrackChoice> mapChoices(java.util.List<PodTrackLoader.PodTrackChoice> raw) {
        return raw.stream()
                .map(choice -> new PodTrackChoice(
                        choice.trackIndex(), choice.entryName(), choice.displayName(), choice.tunnelWorld()))
                .toList();
    }

    public ExtractionResult extractModelsAndArt(Path podPath, Path outputFolder) throws IOException {
        PodAssetExtractor.ExtractionResult result = assetExtractor.extractModelsAndArt(podPath, outputFolder);
        return new ExtractionResult(
                result.extractedEntries(), result.skippedEntries(), result.bytesWritten(), result.outputFolder());
    }

    /** Creates a blank 256×256 flat track with a default name and no objects. */
    public TrackDocument createNewTrack() {
        TrackDocument doc = new TrackDocument();
        doc.setTrackName("New Track");
        doc.setSourceName("New Track");
        doc.setPrefix("NEWTRK");
        doc.getTerrain().setGridSize(256);
        byte[] raw = new byte[256 * 256];
        java.util.Arrays.fill(raw, (byte) 10);
        doc.getTerrain().setRawData(raw);
        doc.getTerrain().setClrData(new byte[256 * 256 * 2]);
        return doc;
    }

    public void saveTxx(TrackDocument document, Path path) throws IOException {
        txxTrackWriter.write(document, path);
    }

    public void writePod(TrackDocument document, Path path) throws IOException {
        podTrackExporter.write(document, path);
    }

    public record PodTrackChoice(int trackIndex, String entryName, String displayName, boolean tunnelWorld) {
        public String listLabel() {
            String tunnelMark = tunnelWorld ? "tunnel - " : "";
            return displayName + " - " + tunnelMark + entryName;
        }
    }

    public record ExtractionResult(int extractedEntries, int skippedEntries, long bytesWritten, Path outputFolder) {
    }
}
