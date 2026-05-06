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
 * Loads a track from a TRI {@code .POD} container: MTM-family racing PODs expose TrackEd {@code .SIT} entries;
 * TV-family flight PODs use {@code .LVL} as the principal orchestration file. Routing matches {@link PodTrackChoiceCatalog}:
 * when any {@code .SIT} exists, only the MTM branch runs (LVL entries are not considered for loading or listing).
 */
public final class PodTrackLoader {

    /**
     * One selectable track inside a POD (MTM-family {@code .SIT} or TV-family surface {@code .LVL}).
     *
     * @param trackIndex index passed to {@link #load(Path, int)} or {@link #load(PodArchive, Path, int)}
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
    private final TvFamilyPodTrackLoader tvFamilyPodTrackLoader;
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
        this.tvFamilyPodTrackLoader = new TvFamilyPodTrackLoader(this.progressListener, lvlTrackLoader);
    }

    /**
     * Lists {@code .SIT} tracks when present (MTM family); otherwise surface {@code .LVL} entries (TV-family PODs).
     * Reads the POD from disk once.
     */
    public static List<PodTrackChoice> listPodTrackChoices(Path podPath) throws IOException {
        return PodTrackChoiceCatalog.listPodTrackChoices(podPath);
    }

    /**
     * Same as {@link #listPodTrackChoices(Path)} but uses an archive already read (e.g. paired with
     * {@link #load(PodArchive, Path, int)} to avoid a second disk parse).
     */
    public static List<PodTrackChoice> listPodTrackChoices(PodArchive archive, Path podPath) throws IOException {
        return PodTrackChoiceCatalog.listPodTrackChoices(archive, podPath);
    }

    /**
     * Opens the POD from disk then {@link #load(PodArchive, Path, int)}.
     */
    public TrackDocument load(Path podPath, int trackIndex) throws IOException {
        progress("Opening POD archive", 5);
        return load(archiveReader.read(podPath), podPath, trackIndex);
    }

    /**
     * Loads the selected track from an in-memory archive. When {@code .SIT} entries exist, only the SIT branch runs
     * (embedded TXX fast path or {@link PodSitTrackLoader}); otherwise loads a TV-family surface {@code .LVL} from
     * filtered entries.
     *
     * @param archive full POD bytes already parsed
     * @param podPath path used for {@link TrackDocument#setSourceName} and sibling resolution (parent folder)
     */
    public TrackDocument load(PodArchive archive, Path podPath, int trackIndex) throws IOException {
        progress("Loading POD track", 6);
        List<PodArchive.Entry> sitEntries = archive.getEntriesByExtension(".SIT");
        if (!sitEntries.isEmpty()) {
            return loadSitBranch(archive, podPath, sitEntries, trackIndex);
        }

        List<PodArchive.Entry> lvlEntries = PodTrackChoiceCatalog.tvFamilySurfaceLvlEntries(archive);
        if (!lvlEntries.isEmpty()) {
            PodArchiveGroup group = PodArchiveGroup.single(archive);
            return tvFamilyPodTrackLoader.load(podPath, group, lvlEntries, trackIndex);
        }
        if (!archive.getEntriesByExtension(".LVL").isEmpty()) {
            throw new IOException(
                    "This POD only contains tunnel/interior .LVL files (terrain slot uses .TNL). "
                            + "Tunnel levels are not supported in JTraxx.");
        }

        throw new IOException("No SIT or LVL tracks found in POD archive: " + podPath);
    }

    /**
     * MTM / TrackEd branch: resolve {@code sitEntries.get(trackIndex)}, try embedded Traxx binary in the SIT body,
     * otherwise delegate to {@link PodSitTrackLoader}.
     */
    private TrackDocument loadSitBranch(
            PodArchive archive,
            Path podPath,
            List<PodArchive.Entry> sitEntries,
            int trackIndex)
            throws IOException {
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

    private void progress(String message, int percent) {
        progressListener.onProgress(message, percent);
    }
}
