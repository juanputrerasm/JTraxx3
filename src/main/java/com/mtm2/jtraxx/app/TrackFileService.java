package com.mtm2.jtraxx.app;

import com.mtm2.jtraxx.domain.track.TrackDocument;
import com.mtm2.jtraxx.domain.track.TrackTerrain;
import com.mtm2.jtraxx.domain.track.TrackTruck;
import com.mtm2.jtraxx.io.pod.PodAssetExtractor;
import com.mtm2.jtraxx.io.podtrack.PodTrackExporter;
import com.mtm2.jtraxx.io.podtrack.PodTrackLoader;
import com.mtm2.jtraxx.io.stock.StockAssets;
import com.mtm2.jtraxx.io.txx.TxxTrackWriter;
import java.io.IOException;
import java.nio.file.Path;
import java.util.Arrays;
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
    /** A blank track as Traxx's New makes it: flat, evenly lit, with the default palette, fog and pictures. */
    public TrackDocument createNewTrack(boolean mtm2) {
        TrackDocument doc = new TrackDocument();
        doc.setMtm2(mtm2);
        doc.setSourceName("New Track");
        int cells = 256 * 256;
        byte[] raw = new byte[cells];
        Arrays.fill(raw, (byte) 100);
        byte[] lte = new byte[cells * 7];
        for (int i = 0; i < cells; i++) {
            lte[i * 7] = (byte) 0xED;
        }
        doc.getTerrain().setRawData(raw);
        doc.getTerrain().setClrData(new byte[cells * 2]);
        doc.getTerrain().setLteData(lte);
        TrackTerrain.applyBlobInference(doc.getTerrain(), doc.getTerrain().getClrData(), lte);
        for (int i = 0; i < 9; i++) {
            TrackTruck truck = new TrackTruck();
            truck.setName("");
            truck.setPosition(new int[] {8192, 8192, 100});
            doc.getTrucks().add(truck);
        }
        if (mtm2) {
            doc.getPalette().setName("");
            doc.getPalette().setActData(StockAssets.palette(0));
            doc.setFogMap(StockAssets.farmRoadFogMap());
            doc.setSmallBitmap(StockAssets.browsePicture());
            doc.setLargeBitmap(StockAssets.icon());
        } else {
            doc.getPalette().setName("ART\\METALCR2.ACT");
            doc.getPalette().setActData(StockAssets.metalcr2Palette());
        }
        return doc;
    }

    public void saveTxx(TrackDocument document, Path path) throws IOException {
        txxTrackWriter.write(document, path);
    }

    /** Writes a POD for the game; {@code artFolder} may be null. Returns what is wrong with it, if anything. */
    public List<String> writePod(TrackDocument document, Path path, Path artFolder) throws IOException {
        return podTrackExporter.write(document, path, artFolder);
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
