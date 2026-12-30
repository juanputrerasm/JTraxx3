package com.mtm2.jtraxx.editor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import com.mtm2.jtraxx.domain.track.TrackBox;
import com.mtm2.jtraxx.domain.track.TrackDocument;
import com.mtm2.jtraxx.domain.track.TrackModel;
import java.util.List;
import org.junit.jupiter.api.Test;

class ModelEditServiceTest {
    private final ModelEditService service = new ModelEditService();
    private final TrackDocument document = new TrackDocument();

    private TrackModel model(String name, String... frames) {
        TrackModel model = new TrackModel();
        model.setName(name);
        model.getFrameModelNames().addAll(List.of(frames));
        document.getModels().add(model);
        return model;
    }

    private TrackBox box(String model, String crushed) {
        TrackBox box = new TrackBox();
        box.setModelName(model);
        box.setCrushName(crushed);
        document.getBoxes().add(box);
        return box;
    }

    @Test
    void aModelIsUsedByItselfCrushedOrAsAFrame() {
        model("MODELS\\TREE.BIN");
        model("FLAG.BIN", "FLAG1.BIN", "FLAG2.BIN");
        model("FLAG1.BIN");
        model("FLAG2.BIN");
        model("CAR.BIN");
        model("CARFLAT.BIN");
        TrackModel spare = model("SPARE.BIN");
        box("tree.bin", null);
        box("FLAG.BIN", null);
        box("CAR.BIN", "CARFLAT.BIN");
        assertEquals(List.of(spare), service.unused(document));
    }

    @Test
    void deletingAModelLeavesItsObjectsOrTakesThemAlong() {
        TrackModel tree = model("TREE.BIN");
        TrackModel car = model("CAR.BIN");
        TrackBox first = box("TREE.BIN", null);
        box("CAR.BIN", null);
        TrackBox crushed = box("ROCK.BIN", "CAR.BIN");
        assertEquals(2, service.uses(document, car));

        service.delete(document, List.of(tree), false);
        assertEquals(3, document.getBoxes().size());
        assertNull(first.getModelName());

        service.delete(document, List.of(car), true);
        assertEquals(List.of(first, crushed), document.getBoxes());
        assertNull(crushed.getCrushName());
        assertEquals(List.of(), document.getModels());
    }
}
