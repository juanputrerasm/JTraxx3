package com.mtm2.jtraxx.editor;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import com.mtm2.jtraxx.app.TrackFileService;
import com.mtm2.jtraxx.app.TrackLoadPolicy;
import com.mtm2.jtraxx.domain.track.TrackDocument;
import com.mtm2.jtraxx.domain.track.TrackModel;
import com.mtm2.jtraxx.domain.track.TrackTerrain;
import com.mtm2.jtraxx.domain.track.TrackTexture;
import com.mtm2.jtraxx.io.txx.TxxTrackWriter;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** Undo and redo must give back the exact file after every tool. */
class EditUndoTest {
    private final TxxTrackWriter writer = new TxxTrackWriter();
    private final TrackDocument document = new TrackFileService().createNewTrack(true);
    private final EditorSession session = new EditorSession(new EditorSession.Listener() {
        @Override
        public void documentRestored() {
        }

        @Override
        public void stateChanged() {
        }
    });

    @Test
    void everyToolCanBeUndoneAndRedone() {
        for (String name : new String[] {"A.RAW", "B.RAW", "C.RAW"}) {
            TrackTexture texture = new TrackTexture();
            texture.setName(name);
            texture.setWidth(64);
            texture.setHeight(64);
            texture.setData(new byte[64 * 64]);
            document.getTextures().add(texture);
        }
        session.open(document, TrackLoadPolicy.editable(TrackLoadPolicy.SourceKind.TXX), null);
        TerrainEditService ground = new TerrainEditService();
        TextureEditService textures = new TextureEditService();
        ObjectEditService objects = new ObjectEditService();
        CourseEditService courses = new CourseEditService();
        GroundBoxEditService boxes = new GroundBoxEditService();
        TrackTerrain terrain = document.getTerrain();
        CellArea area = new CellArea(10, 10, 12, 13);

        Map<String, Runnable> edits = new LinkedHashMap<>();
        edits.put("stamp", () -> ground.stamp(terrain, TerrainBrushTool.HILL,
                ground.buildBrushGrid(TerrainBrushTool.HILL, 9, 9, 1, 2, 60), 60, 11, 11));
        edits.put("smooth", () -> ground.stamp(terrain, TerrainBrushTool.SMOOTH,
                ground.buildBrushGrid(TerrainBrushTool.SMOOTH, 9, 9, 0, 3, 0), 0, 11, 11));
        edits.put("raise all", () -> ground.raiseAll(terrain, 5, true));
        edits.put("lighting", () -> new LightingService().bake(document,
                new LightingService.Settings(100, 200, 10, 50), LightingService.Sun.NORTH));
        edits.put("paint", () -> textures.paint(terrain, area, 2));
        edits.put("rotate", () -> textures.rotate(terrain, area));
        edits.put("mirror area", () -> textures.mirrorArea(terrain, area));
        edits.put("fill", () -> textures.fill(terrain, 0, 0, 1));
        edits.put("replace", () -> textures.replaceAll(terrain, 0, 0, 0));
        edits.put("start course", () -> courses.start(document, 0, new int[] {1000, 1000, 100}));
        edits.put("insert segment", () -> courses.insert(document.getPrimaryCourse(), 0, true));
        edits.put("speed", () -> courses.setSpeed(document, 0, 1, 40, false));
        edits.put("reverse", () -> courses.reverse(document.getPrimaryCourse().getSegments().get(1)));
        edits.put("generate", () -> courses.generate(document, 2));
        edits.put("insert object", () -> objects.insert(document, 700, 700));
        edits.put("move object", () -> objects.move(terrain, document.getBoxes().get(0), 10, 90));
        edits.put("raise object", () -> objects.raise(terrain, document.getBoxes().get(0), 150));
        edits.put("turn object", () -> objects.rotate(document.getBoxes().get(0), 6));
        edits.put("tilt object", () -> objects.tilt(document.getBoxes().get(0), 500, -500));
        edits.put("resize object", () -> objects.resize(document.getBoxes().get(0), 3, 4, 5));
        edits.put("object type", () -> objects.setType(document, document.getBoxes().get(0), 6));
        edits.put("insert ground box", () -> boxes.insert(document, 3, 3, 64, 128, 1));
        edits.put("ground box heights", () -> boxes.setHeights(document, document.getGroundBoxes().get(0), 1, 9));
        edits.put("rotate face", () -> boxes.rotate(document.getGroundBoxes().get(0), 2));
        edits.put("animate", () -> new TextureAnimationService().addFrame(
                document, document.getTextures().get(0), document.getTextures().get(1)));
        edits.put("animation period", () -> document.getAnimatedTextures().get(0).setPeriod(90));
        edits.put("load model", () -> {
            TrackModel model = new TrackModel();
            model.setName("TREE.BIN");
            model.setData(new byte[] {1, 2, 3, 4});
            document.getModels().add(model);
            document.getBoxes().get(0).setModelName("TREE.BIN");
        });
        edits.put("cut model with objects", () -> new ModelEditService().delete(
                document, List.copyOf(document.getModels()), true));
        edits.put("load texture", () -> {
            TrackTexture spare = new TrackTexture();
            spare.setName("SPARE.RAW");
            spare.setWidth(64);
            spare.setHeight(64);
            spare.setData(new byte[64 * 64]);
            document.getTextures().add(spare);
        });
        edits.put("purge", () -> textures.deleteUnused(document));
        edits.put("delete texture", () -> textures.delete(document, 1));
        edits.put("delete ground box", () -> boxes.delete(document, document.getGroundBoxes().get(0)));

        for (Map.Entry<String, Runnable> edit : edits.entrySet()) {
            byte[] before = writer.writeToBytes(document);
            session.edit(edit.getKey(), edit.getValue());
            byte[] after = writer.writeToBytes(document);
            assertFalse(Arrays.equals(before, after), edit.getKey() + " changed nothing");
            session.undo();
            assertArrayEquals(before, writer.writeToBytes(document), "undo " + edit.getKey());
            session.redo();
            assertArrayEquals(after, writer.writeToBytes(document), "redo " + edit.getKey());
        }
    }
}
