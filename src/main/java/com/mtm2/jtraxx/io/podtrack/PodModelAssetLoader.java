package com.mtm2.jtraxx.io.podtrack;

import com.mtm2.jtraxx.domain.track.TrackDocument;
import com.mtm2.jtraxx.domain.track.TrackModel;
import com.mtm2.jtraxx.domain.track.TrackModelPolygon;
import com.mtm2.jtraxx.io.bin.TrackModelBinDecoder;
import com.mtm2.jtraxx.io.pod.PodArchiveGroup;
import com.mtm2.jtraxx.io.tex.ArchiveTextures;
import java.io.IOException;

/** Loads {@code .BIN} models and the textures they use from the archives of a track. */
public final class PodModelAssetLoader {
    private final TrackModelBinDecoder decoder = new TrackModelBinDecoder();

    /** Adds the model {@code name} to the track, and the frames of an animated one, unless they are there. */
    public TrackModel addModel(TrackDocument document, PodArchiveGroup group, String name) {
        String key = TrackDocument.modelBasenameKey(name);
        for (TrackModel model : document.getModels()) {
            if (TrackDocument.modelBasenameKey(model.getName()).equals(key)) {
                return model;
            }
        }
        TrackModel model = load(document, group, name);
        document.getModels().add(model);
        for (String frame : model.getFrameModelNames()) {
            if (group.locateIn("MODELS", frame).isPresent()) {
                addModel(document, group, frame);
            }
        }
        return model;
    }

    /** The model {@code name} with its shape, not added to the track. Its textures are. */
    public TrackModel load(TrackDocument document, PodArchiveGroup group, String name) {
        TrackModel model = new TrackModel();
        model.setName(TrackDocument.modelBasenameKey(name));
        model.setData(group.findIn("MODELS", name).orElse(null));
        try {
            decoder.decodeInto(model, frame -> group.findIn("MODELS", frame).orElse(null));
        } catch (IOException ex) {
            model.setFormat("DAMAGED");
        }
        model.setMissingPodAsset(!model.isGeometryDecoded());
        for (TrackModelPolygon polygon : model.getPolygons()) {
            ArchiveTextures.addModelTexture(document, group, polygon.textureName());
        }
        for (String frame : model.getAnimatedTextureNames()) {
            ArchiveTextures.addModelTexture(document, group, frame);
        }
        return model;
    }
}
