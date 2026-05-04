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

    public List<PodTrackChoice> listPodTrackChoices(Path podPath) throws IOException {
        return PodTrackLoader.listPodTrackChoices(podPath).stream()
                .map(choice -> new PodTrackChoice(
                        choice.trackIndex(), choice.entryName(), choice.displayName(), choice.tunnelWorld()))
                .toList();
    }

    public ExtractionResult extractModelsAndArt(Path podPath, Path outputFolder) throws IOException {
        PodAssetExtractor.ExtractionResult result = assetExtractor.extractModelsAndArt(podPath, outputFolder);
        return new ExtractionResult(
                result.extractedEntries(), result.skippedEntries(), result.bytesWritten(), result.outputFolder());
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
