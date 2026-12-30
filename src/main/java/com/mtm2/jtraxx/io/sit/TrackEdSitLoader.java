package com.mtm2.jtraxx.io.sit;

import com.mtm2.jtraxx.app.LoadProgressListener;
import com.mtm2.jtraxx.app.TrackLoadPolicy;
import com.mtm2.jtraxx.app.TrackLoadResult;
import com.mtm2.jtraxx.domain.track.TrackBox;
import com.mtm2.jtraxx.domain.track.TrackDocument;
import com.mtm2.jtraxx.domain.track.TrackModel;
import com.mtm2.jtraxx.domain.track.TrackTerrain;
import com.mtm2.jtraxx.domain.track.TrackTexture;
import com.mtm2.jtraxx.io.raw.GroundBoxLayerLoader;
import com.mtm2.jtraxx.io.stock.StockAssets;
import com.mtm2.jtraxx.io.tex.FolderAssets;
import com.mtm2.jtraxx.io.tex.TexTextureListLoader;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;
import openphotex.mtm.SitFile;

/**
 * Traxx's Clone SIT: makes a new editable track from a track's loose files. The copy gets a "2" after its name and file
 * names, the game's default palette, and no arena, backdrop or music.
 */
public final class TrackEdSitLoader {
    private static final int NAME_LENGTH = 31;
    /** The height Traxx gives a cloned object with a model. */
    private static final int MODEL_HEIGHT = 64;

    private final LoadProgressListener progressListener;
    private final Path artFolder;
    private final Path modelsFolder;

    /** @param artFolder where the textures are, or null for the one beside the track; {@code modelsFolder} likewise */
    public TrackEdSitLoader(LoadProgressListener progressListener, Path artFolder, Path modelsFolder) {
        this.progressListener = progressListener != null ? progressListener : LoadProgressListener.NONE;
        this.artFolder = artFolder;
        this.modelsFolder = modelsFolder;
    }

    public TrackLoadResult loadWithReport(Path sitPath) throws IOException {
        progress("Reading SIT file", 5);
        SitFile.MtmSit sit = SitFile.parseMtmSit(Files.readAllBytes(sitPath), sitPath.getFileName().toString());
        if (sit.trackName() == null) {
            throw new IOException("Error in SIT file: it has no track name.");
        }
        Path root = root(sitPath);
        TrackDocument document = new TrackDocument();
        document.setSourceName(sitPath.getFileName().toString());
        document.setMtm2(true);
        document.setTrackOrigin(TrackDocument.TrackOrigin.MTM2);
        document.setPrefix(SitDocumentMapper.prefix(sit.lvlName(), 7) + "2");
        document.getPalette().setActData(StockAssets.palette(0));
        document.setFogMap(StockAssets.farmRoadFogMap());
        document.setSmallBitmap(StockAssets.browsePicture());
        document.setLargeBitmap(StockAssets.icon());

        progress("Reading level files", 15);
        level(document, root, sit.lvlName());

        progress("Reading trucks, objects and courses", 60);
        SitDocumentMapper.header(document, sit);
        String name = document.getTrackName();
        document.setTrackName(name.substring(0, Math.min(NAME_LENGTH - 1, name.length())) + "2");
        SitDocumentMapper.trucks(document, sit.trucks());
        SitDocumentMapper.boxes(document, sit, MODEL_HEIGHT);
        SitDocumentMapper.groundHeights(document);
        SitDocumentMapper.courses(document, sit);
        for (TrackBox box : document.getBoxes()) {
            addModel(document, box.getModelName());
            addModel(document, box.getCrushName());
        }
        List<String> missing = FolderAssets.load(
                document,
                artFolder != null ? artFolder : resolve(root, "ART"),
                modelsFolder != null ? modelsFolder : resolve(root, "MODELS"),
                progressListener);
        progress("SIT track loaded", 95);
        return new TrackLoadResult(document, missing, TrackLoadPolicy.editable(TrackLoadPolicy.SourceKind.SIT));
    }

    private static void addModel(TrackDocument document, String name) {
        if (name != null && !name.isBlank()) {
            TrackModel model = document.getOrCreateModel(name);
            model.setName("MODELS\\" + TrackDocument.modelBasenameKey(name));
        }
    }

    private static Path root(Path sitPath) throws IOException {
        for (Path folder = sitPath.toAbsolutePath().normalize().getParent(); folder != null; folder = folder.getParent()) {
            if (Files.isDirectory(resolve(folder, "LEVELS")) && Files.isDirectory(resolve(folder, "DATA"))) {
                return folder;
            }
        }
        throw new IOException("SIT not in its proper location: there are no LEVELS and DATA folders above " + sitPath);
    }

    private static void level(TrackDocument document, Path root, String lvlName) throws IOException {
        SitFile.MtmLvl lvl = SitFile.parseMtmLvl(read(root, "LEVELS", lvlName));
        if (lvl == null) {
            throw new IOException("Error in LVL file " + lvlName);
        }
        TrackTerrain terrain = document.getTerrain();
        terrain.setRawName(lvl.rawName());
        terrain.setRawData(read(root, "DATA", lvl.rawName()));
        terrain.setClrName(lvl.clrName());
        terrain.setClrData(read(root, "DATA", lvl.clrName()));
        terrain.setLteName(lvl.lteName());
        terrain.setLteData(read(root, "DATA", lvl.lteName()));
        TrackTerrain.applyBlobInference(terrain, terrain.getClrData(), terrain.getLteData());
        if (terrain.getGridSize() != 256 || terrain.getRawBytesPerCell() != 1) {
            throw new IOException(lvl.rawName() + " is not a terrain of 256 by 256 cells");
        }
        String stem = lvl.rawName().substring(0, Math.max(0, lvl.rawName().lastIndexOf('.')));
        GroundBoxLayerLoader.apply(document,
                read(root, "DATA", stem + ".RA0"), read(root, "DATA", stem + ".RA1"), read(root, "DATA", stem + ".CL0"));

        for (String name : SitFile.parseTexList(read(root, "DATA", lvl.texName()))) {
            TrackTexture texture = new TrackTexture();
            texture.setName("ART\\" + TrackDocument.modelBasenameKey(name));
            texture.setWidth(64);
            texture.setHeight(64);
            document.getTextures().add(texture);
        }
        String texStem = lvl.texName().substring(0, Math.max(0, lvl.texName().lastIndexOf('.')));
        TexTextureListLoader.applyTypes(document, read(root, "DATA", texStem + ".TTY"));
        // Traxx reads the level's light and leaves it out; only the water comes along.
        if (lvl.waterHeight() != null) {
            document.setWaterLevel(lvl.waterHeight().intValue() / 4);
        }
    }

    private static byte[] read(Path root, String folder, String name) throws IOException {
        Path path = name == null ? null : resolve(resolve(root, folder), TrackDocument.modelBasenameKey(name));
        if (path == null || !Files.isRegularFile(path)) {
            throw new IOException("Can't open " + folder + "\\" + name);
        }
        return Files.readAllBytes(path);
    }

    /** {@code name} in {@code folder} in any letter case. */
    private static Path resolve(Path folder, String name) {
        Path direct = folder.resolve(name);
        if (Files.exists(direct) || !Files.isDirectory(folder)) {
            return direct;
        }
        try (Stream<Path> list = Files.list(folder)) {
            return list.filter(path -> path.getFileName().toString().equalsIgnoreCase(name)).findFirst().orElse(direct);
        } catch (IOException ex) {
            return direct;
        }
    }

    private void progress(String message, int percent) {
        progressListener.onProgress(message, percent);
    }
}
