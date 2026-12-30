package com.mtm2.jtraxx.render.gpu;

import static org.lwjgl.opengl.GL33C.*;

import com.mtm2.jtraxx.domain.track.TrackBox;
import com.mtm2.jtraxx.domain.track.TrackBoxObjectType;
import com.mtm2.jtraxx.domain.track.TrackCourse;
import com.mtm2.jtraxx.domain.track.TrackCourseSegment;
import com.mtm2.jtraxx.domain.track.TrackDocument;
import com.mtm2.jtraxx.domain.track.TrackDocument.TrackOrigin;
import com.mtm2.jtraxx.domain.track.TrackGroundBox;
import com.mtm2.jtraxx.domain.track.TrackModel;
import com.mtm2.jtraxx.domain.track.TrackModelVertex;
import com.mtm2.jtraxx.domain.track.TrackTexture;
import com.mtm2.jtraxx.domain.track.TrackTruck;
import com.mtm2.jtraxx.render.api.ViewportColors;
import com.mtm2.jtraxx.render.api.ViewportDefinition;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/** Everything that stands on the ground: backdrop, arena, objects, ground boxes, road, courses and trucks. */
final class ScenePass {
    private static final int WIRE = 0xF5E287;
    private static final int WIRE_SELECTED = 0xFFFF5A;
    private static final int EXTENDED_COURSE = 0xFF66CC;

    /** One mesh drawn at some places: a run of instances. */
    private record Batch(GpuMesh mesh, int first, int count, boolean oneSided) {
    }

    private final ShaderProgram meshShader = ShaderProgram.create(Shaders.MESH_VERTEX, Shaders.MESH_FRAGMENT);
    private final ShaderProgram lineShader = ShaderProgram.create(Shaders.LINE_VERTEX, Shaders.LINE_FRAGMENT);
    private final TextureStore textures;
    private final int instanceBuffer = glGenBuffers();
    private final FloatList instances = new FloatList();

    private final GpuMesh plainBox = new GpuMesh();
    private final GpuMesh ramp = new GpuMesh();
    private final GpuMesh missingModel = new GpuMesh();
    private final GpuMesh groundBoxes = new GpuMesh();
    private final GpuMesh road = new GpuMesh();
    private final GpuMesh cavern = new GpuMesh();
    private final GpuMesh tunnel = new GpuMesh();
    private final GpuMesh courses = new GpuMesh();
    private final GpuMesh trucks = new GpuMesh();

    private final Map<TrackModel, GpuMesh> models = new IdentityHashMap<>();
    private List<TrackTexture> modelTextures = List.of();
    private TrackOrigin modelOrigin;
    private int modelGeneration = -1;
    private long groundBoxStamp = -1;
    private Object roadSource;

    private final List<Batch> fills = new ArrayList<>();
    private final List<Batch> wires = new ArrayList<>();
    private Batch backdrop;
    private boolean drawGroundBoxes;
    private boolean drawCavern;
    private boolean drawGroundBoxWires;

    ScenePass(TextureStore textures) {
        this.textures = textures;
        plainBox.upload(SceneMeshes.box(0x3C0064, 0x8C00C8, 0x640096));
        ramp.upload(SceneMeshes.ramp(0x646400, 0xC8C800, 0x969600));
        missingModel.upload(SceneMeshes.box(0xAA00CC, 0xAA00CC, 0xAA00CC));
    }

    void forgetModels() {
        models.values().forEach(GpuMesh::close);
        models.clear();
        groundBoxStamp = -1;
        roadSource = null;
    }

    void update(TrackDocument document, ViewportDefinition view, ViewCamera camera, ViewportColors colors) {
        if (modelGeneration != textures.generation() || modelOrigin != document.getTrackOrigin()
                || !modelTextures.equals(document.getModelTextures())) {
            forgetModels();
            modelTextures = List.copyOf(document.getModelTextures());
            modelOrigin = document.getTrackOrigin();
        }
        instances.clear();
        fills.clear();
        wires.clear();
        backdrop = null;
        instance(Affine.IDENTITY, 0, 0);

        if (camera.perspective) {
            backdropAndArena(document, view, camera);
            if (view.showObjects()) {
                objects(document, view, camera);
            }
        }
        drawGroundBoxes = view.showGroundBoxes() && !document.getGroundBoxes().isEmpty();
        drawGroundBoxWires = drawGroundBoxes && view.showGroundBoxGrid();
        if (drawGroundBoxes) {
            long stamp = groundBoxStamp(document.getGroundBoxes());
            if (stamp != groundBoxStamp || modelGeneration != textures.generation()) {
                groundBoxes.upload(SceneMeshes.groundBoxes(document, textures));
                groundBoxStamp = stamp;
            }
        }
        if (roadSource != document) {
            road.upload(LevelMeshes.road(document, textures));
            cavern.upload(LevelMeshes.cavern(document, textures));
            tunnel.upload(LevelMeshes.tunnel(document, textures));
            roadSource = document;
        }
        drawCavern = camera.perspective && view.showHellbenderUndergroundDefObjects();
        courses(document, view, colors);
        trucks(document, view);
        // Meshes made above may have put new textures in the store; their codes are of this generation.
        modelGeneration = textures.generation();

        glBindBuffer(GL_ARRAY_BUFFER, instanceBuffer);
        glBufferData(GL_ARRAY_BUFFER, instances.toArray(), GL_STREAM_DRAW);
    }

    private int instance(float[] matrix, int rgb, float strength) {
        int index = instances.size() / GpuMesh.INSTANCE_FLOATS;
        instances.add(matrix)
                .add(((rgb >> 16) & 255) / 255f).add(((rgb >> 8) & 255) / 255f).add((rgb & 255) / 255f).add(strength);
        return index;
    }

    private GpuMesh modelMesh(TrackDocument document, TrackModel model) {
        return models.computeIfAbsent(model, key -> {
            Map<String, TrackTexture> byName = new HashMap<>();
            for (TrackTexture texture : document.getModelTextures()) {
                byName.put(SceneMeshes.nameKey(texture.getName()), texture);
            }
            GpuMesh mesh = new GpuMesh();
            mesh.upload(SceneMeshes.model(key, SceneMeshes.modelDivisor(document.getTrackOrigin()), byName, textures));
            return mesh;
        });
    }

    private static boolean hasShape(TrackModel model) {
        return model != null && model.isGeometryDecoded() && !model.getPolygons().isEmpty();
    }

    private void backdropAndArena(TrackDocument document, ViewportDefinition view, ViewCamera camera) {
        TrackModel model = document.getBackdrop();
        if (!view.showBackdrop() || !hasShape(model)) {
            return;
        }
        GpuMesh mesh = modelMesh(document, model);
        if (!document.getArena().isArena()) {
            backdrop = new Batch(mesh, instance(Affine.move(camera.eye.x(), camera.eye.y(), camera.eye.z(), 1), 0, 0), 1, false);
            return;
        }
        // FindArenaAnchor and ArenaZPos: it stands on the ground under its lowest vertex.
        TrackModelVertex lowest = model.getVertices().get(0);
        for (TrackModelVertex vertex : model.getVertices()) {
            if (vertex.z() < lowest.z()) {
                lowest = vertex;
            }
        }
        int x = document.getArena().getX();
        int y = document.getArena().getY();
        float z = TerrainPass.ALTITUDE_SCALE
                * document.getTerrain().sampleLegacyHeightWholeAt(x + (lowest.x() >> 12), y + (lowest.y() >> 12));
        fills.add(new Batch(mesh, instance(Affine.move(x * 64f, y * 64f, z, Affine.OBJECT_Z_STRETCH), 0, 0), 1, false));
    }

    private void objects(TrackDocument document, ViewportDefinition view, ViewCamera camera) {
        Map<String, TrackModel> byName = new HashMap<>();
        for (TrackModel model : document.getModels()) {
            byName.merge(SceneMeshes.nameKey(model.getName()), model, (a, b) -> hasShape(a) ? a : b);
        }
        // Objects of one model draw together.
        Map<GpuMesh, List<Integer>> groups = new java.util.LinkedHashMap<>();
        Map<GpuMesh, Boolean> plain = new IdentityHashMap<>();
        for (int i = 0; i < document.getBoxes().size(); i++) {
            TrackBox box = document.getBoxes().get(i);
            if (isHidden(document, view, box)) {
                continue;
            }
            String name = SceneMeshes.nameKey(box.getModelName());
            TrackModel model = name.isEmpty() ? null : byName.get(name);
            boolean missing = model != null && model.isMissingPodAsset();
            GpuMesh mesh;
            if (hasShape(model)) {
                mesh = modelMesh(document, model);
            } else {
                boolean selected = i == view.selectedBoxIndex();
                if (!missing && !selected && !(view.showColliderBoxes() && view.showModelGrid())) {
                    continue;
                }
                mesh = missing ? missingModel : box.getType() == TrackBoxObjectType.TYPE_RAMP ? ramp : plainBox;
                plain.put(mesh, true);
            }
            groups.computeIfAbsent(mesh, key -> new ArrayList<>()).add(i);
        }
        // The game culls a model's back faces: a sign's two sides are two faces in one plane.
        boolean oneSided = document.getTrackOrigin() != TrackOrigin.TERMINAL_VELOCITY
                && document.getTrackOrigin() != TrackOrigin.HELLBENDER;
        groups.forEach((mesh, boxes) -> {
            boolean isPlain = plain.containsKey(mesh);
            int first = instances.size() / GpuMesh.INSTANCE_FLOATS;
            for (int i : boxes) {
                instance(matrix(document, document.getBoxes().get(i), camera, isPlain), 0, 0);
            }
            fills.add(new Batch(mesh, first, boxes.size(), oneSided && !isPlain));
            int firstWire = instances.size() / GpuMesh.INSTANCE_FLOATS;
            int wired = 0;
            for (int i : boxes) {
                boolean selected = i == view.selectedBoxIndex();
                if (selected || isPlain || view.showModelGrid()) {
                    int color = selected ? WIRE_SELECTED : mesh == ramp ? 0xF0E040 : mesh == plainBox ? 0x9A4DFF : mesh == missingModel ? 0xFF88FF : WIRE;
                    instance(matrix(document, document.getBoxes().get(i), camera, isPlain), color, 1);
                    wired++;
                }
            }
            wires.add(new Batch(mesh, firstWire, wired, false));
        });
    }

    static boolean isHidden(TrackDocument document, ViewportDefinition view, TrackBox box) {
        return box.getType() == TrackBoxObjectType.TYPE_NO_COLLIDE_FACING && !view.showBillboards()
                || document.getTrackOrigin() == TrackOrigin.HELLBENDER
                        && box.isHellbenderUndergroundHidden() && !view.showHellbenderUndergroundDefObjects();
    }

    private static float[] matrix(TrackDocument document, TrackBox box, ViewCamera camera, boolean plain) {
        float psi = box.getPsi();
        if (box.getType() == TrackBoxObjectType.TYPE_NO_COLLIDE_FACING) {
            psi = (float) Math.atan2(camera.eye.x() - box.getPosition()[0], camera.eye.y() - box.getPosition()[1]);
        }
        float z = TerrainPass.ALTITUDE_SCALE * (box.getPosition()[2] + box.getzFraction() / 256f);
        float stretch = document.getTrackOrigin() == TrackOrigin.TERMINAL_VELOCITY && !plain ? Affine.TV_Z_STRETCH : Affine.OBJECT_Z_STRETCH;
        return plain
                ? Affine.object(box, psi, z, box.getWidth(), box.getLength(), box.getHeight(), stretch)
                : Affine.object(box, psi, z, 1, 1, 1, stretch);
    }

    private static long groundBoxStamp(List<TrackGroundBox> boxes) {
        long stamp = boxes.size();
        for (TrackGroundBox box : boxes) {
            stamp = stamp * 31 + box.getX();
            stamp = stamp * 31 + box.getY();
            stamp = stamp * 31 + box.getWidth();
            stamp = stamp * 31 + box.getHeight();
            stamp = stamp * 31 + box.getLower();
            stamp = stamp * 31 + box.getUpper();
            stamp = stamp * 31 + Arrays.hashCode(box.getFaceTexture());
        }
        return stamp & Long.MAX_VALUE;
    }

    /** The courses the view shows, main course first. */
    static List<TrackCourse> shownCourses(TrackDocument document, ViewportDefinition view) {
        List<TrackCourse> shown = new ArrayList<>();
        if (!view.showCourses()) {
            return shown;
        }
        boolean editing = view.editorMode() == ViewportDefinition.EditorMode.COURSE;
        for (int i = 0; i <= document.getExtendedCourses().size(); i++) {
            if (editing && i == view.selectedCourseIndex() || i == 0 && view.alwaysShowMainCourse()) {
                shown.add(i == 0 ? document.getPrimaryCourse() : document.getExtendedCourses().get(i - 1));
            }
        }
        return shown;
    }

    private void courses(TrackDocument document, ViewportDefinition view, ViewportColors colors) {
        MeshBuilder mesh = new MeshBuilder();
        for (TrackCourse course : shownCourses(document, view)) {
            int color = course == document.getPrimaryCourse() ? colors.course() : EXTENDED_COURSE;
            for (TrackCourseSegment segment : course.getSegments()) {
                mesh.line(coursePoint(segment.getStart()), coursePoint(segment.getEnd()), color);
            }
        }
        courses.upload(mesh);
    }

    static Vec3f coursePoint(int[] p) {
        return new Vec3f(p[0], p[1], TerrainPass.ALTITUDE_SCALE * p[2]);
    }

    /** Traxx's chevron: the tip at the truck, the tail 40 units behind. */
    static Vec3f[] chevron(TrackTruck truck) {
        int[] p = truck.getPosition();
        double cos = Math.cos(-truck.getPsi());
        double sin = Math.sin(-truck.getPsi());
        Vec3f[] points = new Vec3f[3];
        float[][] local = {{0, 0}, {10, -40}, {-10, -40}};
        for (int i = 0; i < 3; i++) {
            points[i] = new Vec3f(
                    (float) (p[0] + local[i][0] * cos - local[i][1] * sin),
                    (float) (p[1] + local[i][0] * sin + local[i][1] * cos),
                    TerrainPass.ALTITUDE_SCALE * p[2]);
        }
        return points;
    }

    private void trucks(TrackDocument document, ViewportDefinition view) {
        MeshBuilder mesh = new MeshBuilder();
        if (view.showCourses() || view.showObjects()) {
            for (int i = 1; i < Math.min(9, document.getTrucks().size()); i++) {
                Vec3f[] p = chevron(document.getTrucks().get(i));
                mesh.triangle(p[0], p[1], p[2], 0xFFFFFF);
                for (int k = 0; k < 3; k++) {
                    mesh.line(p[k], p[(k + 1) % 3], 0xFF3030);
                }
            }
        }
        trucks.upload(mesh);
    }

    ShaderProgram meshShader() {
        meshShader.use();
        return meshShader;
    }

    ShaderProgram lineShader(ViewCamera camera, ViewportDefinition view, int scale) {
        lineShader.use();
        lineShader.setVec2("viewport", view.width() * scale, view.height() * scale);
        lineShader.setFloat("lineWidth", 1.25f * scale);
        lineShader.setFloat("nearPlane", camera.perspective ? ViewCamera.NEAR : 0);
        lineShader.setVec2("depthTerms", camera.depthA, camera.depthB);
        return lineShader;
    }

    /** The backdrop, drawn before everything: it turns with the view and does not move. */
    void drawBackdrop() {
        if (backdrop != null) {
            glEnable(GL_DEPTH_CLAMP);
            backdrop.mesh.drawTriangles(instanceBuffer, backdrop.first, 1);
            glDisable(GL_DEPTH_CLAMP);
            glClear(GL_DEPTH_BUFFER_BIT);
        }
    }

    /** Shapes whose textures repeat. */
    void drawRoad() {
        road.drawTriangles(instanceBuffer, 0, 1);
    }

    void drawSolids() {
        tunnel.drawTriangles(instanceBuffer, 0, 1);
        if (drawCavern) {
            cavern.drawTriangles(instanceBuffer, 0, 1);
        }
        for (Batch batch : fills) {
            if (batch.oneSided) {
                glEnable(GL_CULL_FACE);
            }
            batch.mesh.drawTriangles(instanceBuffer, batch.first, batch.count);
            glDisable(GL_CULL_FACE);
        }
        if (drawGroundBoxes) {
            groundBoxes.drawTriangles(instanceBuffer, 0, 1);
        }
    }

    void drawWires() {
        road.drawLines(instanceBuffer, 0, 1);
        for (Batch batch : wires) {
            batch.mesh.drawLines(instanceBuffer, batch.first, batch.count);
        }
        if (drawGroundBoxWires) {
            groundBoxes.drawLines(instanceBuffer, 0, 1);
        }
    }

    void drawTruckBodies() {
        trucks.drawTriangles(instanceBuffer, 0, 1);
    }

    void drawMarks() {
        courses.drawLines(instanceBuffer, 0, 1);
        trucks.drawLines(instanceBuffer, 0, 1);
    }
}
