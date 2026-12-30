package com.mtm2.jtraxx.io.tex;

import com.mtm2.jtraxx.app.LoadProgressListener;
import com.mtm2.jtraxx.domain.track.TexturePaletteRemapper;
import com.mtm2.jtraxx.domain.track.TrackDocument;
import com.mtm2.jtraxx.domain.track.TrackModel;
import com.mtm2.jtraxx.domain.track.TrackModelPolygon;
import com.mtm2.jtraxx.domain.track.TrackTexture;
import com.mtm2.jtraxx.io.bin.TrackModelBinDecoder;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

/** Fills a track's textures and models from the ART and MODELS folders, where Traxx keeps them. */
public final class FolderAssets {
    private final TrackDocument document;
    private final Map<String, Path> art;
    private final Map<String, Path> modelFiles;
    private final TrackModelBinDecoder decoder = new TrackModelBinDecoder();
    private final Set<String> missing = new LinkedHashSet<>();

    private FolderAssets(TrackDocument document, Path artFolder, Path modelsFolder) {
        this.document = document;
        this.art = files(artFolder);
        this.modelFiles = files(modelsFolder);
    }

    /** @return the files that are missing or cannot be read */
    public static List<String> load(TrackDocument document, Path artFolder, Path modelsFolder, LoadProgressListener progress) {
        FolderAssets assets = new FolderAssets(document, artFolder, modelsFolder);
        List<TrackTexture> textures = document.getTextures();
        for (int i = 0; i < textures.size(); i++) {
            progress.onProgress("Loading texture " + textures.get(i).getName(), 86 + 4 * i / textures.size());
            assets.texture(textures.get(i));
        }
        List<TrackModel> models = new ArrayList<>(document.getModels());
        if (document.getBackdrop() != null) {
            models.add(document.getBackdrop());
        }
        for (int i = 0; i < models.size(); i++) {
            progress.onProgress("Loading model " + models.get(i).getName(), 90 + 4 * i / models.size());
            assets.model(models.get(i));
        }
        return new ArrayList<>(assets.missing);
    }

    /**
     * Reads a {@code .BIN} with the frames beside it, and adds the textures it needs to the track. The model itself is
     * not added.
     *
     * @param missing gets the files that are missing or cannot be read
     */
    public static TrackModel readModel(TrackDocument document, Path bin, Path artFolder, List<String> missing) {
        FolderAssets assets = new FolderAssets(document, artFolder, bin.toAbsolutePath().getParent());
        TrackModel model = new TrackModel();
        model.setName(TrackDocument.modelBasenameKey(bin.getFileName().toString()));
        assets.model(model);
        missing.addAll(assets.missing);
        return model;
    }

    /** The files of a folder by upper-case name. */
    private static Map<String, Path> files(Path folder) {
        Map<String, Path> files = new HashMap<>();
        if (folder != null && Files.isDirectory(folder)) {
            try (Stream<Path> list = Files.list(folder)) {
                list.sorted().forEach(path -> files.putIfAbsent(TrackDocument.modelBasenameKey(path.getFileName().toString()), path));
            } catch (IOException ex) {
                files.clear();
            }
        }
        return files;
    }

    private byte[] read(Map<String, Path> files, String folder, String name) {
        Path path = files.get(TrackDocument.modelBasenameKey(name));
        String label = folder + "\\" + TrackDocument.modelBasenameKey(name);
        if (path == null) {
            missing.add(label);
            return null;
        }
        try {
            return Files.readAllBytes(path);
        } catch (IOException ex) {
            missing.add(label + " (" + ex.getMessage() + ")");
            return null;
        }
    }

    private void texture(TrackTexture texture) {
        String name = texture.getName();
        if (name == null || name.isBlank() || texture.getData() != null && texture.getData().length > 0) {
            return;
        }
        byte[] pixels = read(art, "ART", name);
        if (pixels == null) {
            return;
        }
        int dot = name.lastIndexOf('.');
        Path act = dot < 0 ? null : art.get(TrackDocument.modelBasenameKey(name.substring(0, dot) + ".ACT"));
        TexturePaletteRemapper.setPicture(document, texture, pixels, act == null ? null : read(art, "ART", act.getFileName().toString()));
        if (texture.isBad()) {
            missing.add("ART\\" + TrackDocument.modelBasenameKey(name) + " (not a texture of 64 or 256 pixels)");
        }
    }

    private void model(TrackModel model) {
        if (model.getName() == null || model.getName().isBlank()) {
            return;
        }
        byte[] data = read(modelFiles, "MODELS", model.getName());
        if (data == null) {
            return;
        }
        model.setData(data);
        try {
            decoder.decodeInto(model, frame -> modelFiles.containsKey(frame) ? read(modelFiles, "MODELS", frame) : null);
        } catch (IOException ex) {
            missing.add("MODELS\\" + TrackDocument.modelBasenameKey(model.getName()) + " (" + ex.getMessage() + ")");
        }
        for (TrackModelPolygon polygon : model.getPolygons()) {
            modelTexture(polygon.textureName());
        }
        model.getAnimatedTextureNames().forEach(this::modelTexture);
    }

    private void modelTexture(String name) {
        if (name == null || name.isBlank() || ArchiveTextures.find(document.getModelTextures(), name) != null) {
            return;
        }
        TrackTexture texture = new TrackTexture();
        texture.setName(name);
        texture.setModelTexture(true);
        document.getModelTextures().add(texture);
        texture(texture);
    }
}
