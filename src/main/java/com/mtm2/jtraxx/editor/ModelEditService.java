package com.mtm2.jtraxx.editor;

import com.mtm2.jtraxx.domain.track.TrackBox;
import com.mtm2.jtraxx.domain.track.TrackDocument;
import com.mtm2.jtraxx.domain.track.TrackModel;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** The list of models a track carries: DeleteModel of TraxxViewEdit.cpp. */
public final class ModelEditService {
    public static final int MAX_MODELS = 256;

    public TrackModel find(TrackDocument document, String name) {
        String key = TrackDocument.modelBasenameKey(name);
        return document.getModels().stream()
                .filter(model -> TrackDocument.modelBasenameKey(model.getName()).equals(key)).findFirst().orElse(null);
    }

    /**
     * The models that no object shows, neither as itself, nor crushed, nor as a picture of an animated model. Traxx
     * forgets the crushed ones.
     */
    public List<TrackModel> unused(TrackDocument document) {
        Map<String, TrackModel> byName = new HashMap<>();
        for (TrackModel model : document.getModels()) {
            byName.putIfAbsent(TrackDocument.modelBasenameKey(model.getName()), model);
        }
        Set<String> used = new HashSet<>();
        for (TrackBox box : document.getBoxes()) {
            for (String name : new String[] {box.getModelName(), box.getCrushName()}) {
                String key = TrackDocument.modelBasenameKey(name);
                used.add(key);
                TrackModel model = byName.get(key);
                if (model != null) {
                    model.getFrameModelNames().forEach(frame -> used.add(TrackDocument.modelBasenameKey(frame)));
                }
            }
        }
        return document.getModels().stream()
                .filter(model -> !used.contains(TrackDocument.modelBasenameKey(model.getName()))).toList();
    }

    /** How many objects show a model. */
    public int uses(TrackDocument document, TrackModel model) {
        String key = TrackDocument.modelBasenameKey(model.getName());
        return (int) document.getBoxes().stream()
                .filter(box -> TrackDocument.modelBasenameKey(box.getModelName()).equals(key)
                        || TrackDocument.modelBasenameKey(box.getCrushName()).equals(key)).count();
    }

    /**
     * Removes models. The objects that showed them stay as boxes without a model.
     *
     * @param withObjects removes those objects too
     */
    public void delete(TrackDocument document, Collection<TrackModel> models, boolean withObjects) {
        Set<String> names = new HashSet<>();
        models.forEach(model -> names.add(TrackDocument.modelBasenameKey(model.getName())));
        document.getModels().removeIf(model -> names.contains(TrackDocument.modelBasenameKey(model.getName())));
        if (withObjects) {
            document.getBoxes().removeIf(box -> names.contains(TrackDocument.modelBasenameKey(box.getModelName())));
        }
        for (TrackBox box : document.getBoxes()) {
            if (names.contains(TrackDocument.modelBasenameKey(box.getModelName()))) {
                box.setModelName(null);
            }
            if (names.contains(TrackDocument.modelBasenameKey(box.getCrushName()))) {
                box.setCrushName(null);
            }
        }
    }
}
