package com.mtm2.jtraxx.io.podtrack;

import com.mtm2.jtraxx.app.LoadProgressListener;
import com.mtm2.jtraxx.domain.track.TrackDocument;
import com.mtm2.jtraxx.io.bin.TrackModelBinDecoder;
import com.mtm2.jtraxx.io.lvl.LvlTrackLoader;
import com.mtm2.jtraxx.io.pod.PodArchive;
import com.mtm2.jtraxx.io.pod.PodArchiveGroup;
import com.mtm2.jtraxx.io.pod.PodArchiveReader;
import com.mtm2.jtraxx.io.raw.GroundBoxLayerLoader;
import com.mtm2.jtraxx.io.sit.PodSitTrackLoader;
import com.mtm2.jtraxx.io.tex.TexTextureListLoader;
import com.mtm2.jtraxx.io.tty.TtyMetadataLoader;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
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
    private final PodSitTrackLoader podSitTrackLoader;
    private final EmbeddedTxxTrackLoader embeddedTxxTrackLoader;
    private final TerminalRealityPodTrackLoader terminalRealityPodTrackLoader;
    private final LoadProgressListener progressListener;

    public PodTrackLoader() {
        this(LoadProgressListener.NONE);
    }

    public PodTrackLoader(LoadProgressListener progressListener) {
        this.progressListener = progressListener != null ? progressListener : LoadProgressListener.NONE;
        this.embeddedTxxTrackLoader = new EmbeddedTxxTrackLoader(this.progressListener);
        GroundBoxLayerLoader groundBoxLayerLoader = new GroundBoxLayerLoader(this.progressListener);
        PodModelAssetLoader modelAssetLoader = new PodModelAssetLoader(this.progressListener, modelDecoder);
        TexTextureListLoader texTextureListLoader = new TexTextureListLoader(this.progressListener);
        TtyMetadataLoader ttyMetadataLoader = new TtyMetadataLoader();
        LvlTrackLoader lvlTrackLoader = new LvlTrackLoader(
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
        this.terminalRealityPodTrackLoader =
                new TerminalRealityPodTrackLoader(this.progressListener, lvlTrackLoader);
    }

    /**
     * Lists {@code .SIT} tracks when present; otherwise {@code .LVL} entries (Terminal Velocity family PODs).
     */
    public static List<PodTrackChoice> listPodTrackChoices(Path podPath) throws IOException {
        return PodTrackChoiceCatalog.listPodTrackChoices(podPath);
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
            Optional<TrackDocument> embedded =
                    embeddedTxxTrackLoader.tryLoad(sitEntry, sitBytes, archive.getComment(), podPath.getParent());
            if (embedded.isPresent()) {
                progress("POD track loaded", 95);
                return embedded.get();
            }
            podSitTrackLoader.load(document, archive, sitEntry);
            progress("POD track loaded", 95);
            return document;
        }

        List<PodArchive.Entry> lvlEntries = PodTrackChoiceCatalog.flightSurfaceLvlEntries(archive);
        if (!lvlEntries.isEmpty()) {
            // Single POD only (multi-POD sibling chain disabled).
            PodArchiveGroup group = PodArchiveGroup.single(archive);
            return terminalRealityPodTrackLoader.load(podPath, group, lvlEntries, trackIndex);
        }
        if (!archive.getEntriesByExtension(".LVL").isEmpty()) {
            throw new IOException(
                    "This POD only contains tunnel/interior .LVL files (terrain slot uses .TNL). "
                            + "Tunnel levels are not supported in JTraxx.");
        }

        throw new IOException("No SIT or LVL tracks found in POD archive: " + podPath);
    }

    private void progress(String message, int percent) {
        progressListener.onProgress(message, percent);
    }

}



