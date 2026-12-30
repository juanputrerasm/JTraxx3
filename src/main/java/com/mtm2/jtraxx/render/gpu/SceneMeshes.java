package com.mtm2.jtraxx.render.gpu;

import com.mtm2.jtraxx.domain.track.TrackDocument;
import com.mtm2.jtraxx.domain.track.TrackDocument.TrackOrigin;
import com.mtm2.jtraxx.domain.track.TrackGroundBox;
import com.mtm2.jtraxx.domain.track.TrackModel;
import com.mtm2.jtraxx.domain.track.TrackModelPolygon;
import com.mtm2.jtraxx.domain.track.TrackModelVertex;
import com.mtm2.jtraxx.domain.track.TrackTexture;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Turns the track's shapes into triangles and outlines. No OpenGL here. */
final class SceneMeshes {
    private static final int NO_TEXTURE = 0x444444;
    private static final int GROUND_BOX = 0x54506A;
    private static final int GROUND_BOX_WIRE = 0xB8A2FF;
    private static final int CELL = 64;

    /** Traxx's box: 0 to 3 the bottom, 4 to 7 the top, each south-west, north-west, north-east, south-east. */
    private static final int[][] BOX_CORNERS = {
        {-1, -1, -1}, {-1, 1, -1}, {1, 1, -1}, {1, -1, -1}, {-1, -1, 1}, {-1, 1, 1}, {1, 1, 1}, {1, -1, 1}
    };
    private static final int[][] BOX_FACES = {{0, 1, 2, 3}, {4, 5, 6, 7}, {0, 1, 5, 4}, {1, 2, 6, 5}, {2, 3, 7, 6}, {3, 0, 4, 7}};
    private static final int[][] BOX_EDGES = {{0, 1}, {1, 2}, {2, 3}, {3, 0}, {4, 5}, {5, 6}, {6, 7}, {7, 4}, {0, 4}, {1, 5}, {2, 6}, {3, 7}};
    /** ramppoly in TraxxView.cpp: bottom, slope, then the sides. */
    private static final int[][] RAMP_FACES = {{0, 2, 1}, {2, 0, 3}, {0, 5, 3}, {3, 5, 6}, {2, 3, 6}, {1, 5, 0}, {5, 1, 6}, {6, 1, 2}};
    private static final int[][] RAMP_EDGES = {{0, 1}, {1, 2}, {2, 3}, {3, 0}, {0, 5}, {1, 5}, {2, 6}, {3, 6}, {5, 6}};

    /** sidevertindex in TraxxView.cpp: south, north, east, west; two triangles each. */
    private static final int[][] SIDE_TRIANGLES = {{4, 5, 0}, {6, 7, 2}, {5, 6, 1}, {7, 4, 3}, {5, 1, 0}, {7, 3, 2}, {6, 2, 1}, {4, 0, 3}};
    private static final int[] SIDE_UPPER = {3, 2, 0};
    private static final int[] SIDE_LOWER = {2, 1, 0};

    private SceneMeshes() {
    }

    static String nameKey(String name) {
        String upper = name == null ? "" : name.trim().toUpperCase(Locale.ROOT);
        return upper.substring(Math.max(upper.lastIndexOf('/'), upper.lastIndexOf('\\')) + 1);
    }

    /** Model units to world units. */
    static float modelDivisor(TrackOrigin origin) {
        return origin == TrackOrigin.TERMINAL_VELOCITY ? 8192f : origin == TrackOrigin.HELLBENDER ? 4096f : 64f;
    }

    static MeshBuilder model(TrackModel model, float divisor, Map<String, TrackTexture> textures, TextureStore store) {
        MeshBuilder mesh = new MeshBuilder();
        List<TrackModelVertex> vertices = model.getVertices();
        Vec3f[] points = new Vec3f[vertices.size()];
        for (int i = 0; i < points.length; i++) {
            TrackModelVertex v = vertices.get(i);
            points[i] = new Vec3f(v.x() / divisor, v.y() / divisor, v.z() / divisor);
        }
        for (TrackModelPolygon face : model.getPolygons()) {
            int[] corners = face.vertexIndices();
            if (corners.length < 3 || outside(corners, points.length)) {
                continue;
            }
            int layer = TextureStore.NONE;
            int color = NO_TEXTURE;
            if (face.isSolidColorFace()) {
                color = face.solidColorRgb();
            } else if (face.textureU() != null && face.textureU().length == corners.length) {
                layer = faceLayer(face, textures, store);
                color = layer == TextureStore.NONE ? NO_TEXTURE : 0xFFFFFF;
            }
            for (int t = 1; t < corners.length - 1; t++) {
                // From behind, a two-sided face is a second triangle wound the other way.
                int[] turns = face.twoSided() ? new int[] {0, t, t + 1, 0, t + 1, t} : new int[] {0, t, t + 1};
                for (int k : turns) {
                    float u = layer == TextureStore.NONE ? 0 : face.textureU()[k] / TrackModelPolygon.BIN_TEXTURE_UV_SCALE;
                    float v = layer == TextureStore.NONE ? 0 : face.textureV()[k] / TrackModelPolygon.BIN_TEXTURE_UV_SCALE;
                    mesh.vertex(points[corners[k]], u, v, layer, color, 1);
                }
            }
            for (int k = 0; k < corners.length; k++) {
                mesh.line(points[corners[k]], points[corners[(k + 1) % corners.length]], 0xFFFFFF);
            }
        }
        return mesh;
    }

    private static int faceLayer(TrackModelPolygon face, Map<String, TrackTexture> textures, TextureStore store) {
        boolean cutout = face.usesTextureTransparency();
        if (face.textureFrames().size() < 2) {
            return store.layer(textures.get(nameKey(face.textureName())), cutout);
        }
        List<TrackTexture> frames = face.textureFrames().stream().map(name -> textures.get(nameKey(name))).toList();
        return store.animated(frames, cutout, face.frameSeconds());
    }

    private static boolean outside(int[] corners, int count) {
        for (int corner : corners) {
            if (corner < 0 || corner >= count) {
                return true;
            }
        }
        return false;
    }

    /** A box of half size 1 about its position, for objects without a model. */
    static MeshBuilder box(int bottom, int top, int side) {
        MeshBuilder mesh = new MeshBuilder();
        for (int f = 0; f < 6; f++) {
            int[] face = BOX_FACES[f];
            int color = f == 0 ? bottom : f == 1 ? top : side;
            mesh.triangle(corner(face[0]), corner(face[1]), corner(face[2]), color);
            mesh.triangle(corner(face[0]), corner(face[2]), corner(face[3]), color);
        }
        for (int[] edge : BOX_EDGES) {
            mesh.line(corner(edge[0]), corner(edge[1]), 0xFFFFFF);
        }
        return mesh;
    }

    static MeshBuilder ramp(int bottom, int top, int side) {
        MeshBuilder mesh = new MeshBuilder();
        for (int f = 0; f < RAMP_FACES.length; f++) {
            int[] face = RAMP_FACES[f];
            mesh.triangle(corner(face[0]), corner(face[1]), corner(face[2]), f < 2 ? bottom : f < 4 ? top : side);
        }
        for (int[] edge : RAMP_EDGES) {
            mesh.line(corner(edge[0]), corner(edge[1]), 0xFFFFFF);
        }
        return mesh;
    }

    private static Vec3f corner(int i) {
        return new Vec3f(BOX_CORNERS[i][0], BOX_CORNERS[i][1], BOX_CORNERS[i][2]);
    }

    /**
     * Ground boxes as BuildBuildingPolyobj makes them. A side that the next cell's box covers is left out, and so is
     * the bottom of a box standing on height 0.
     */
    static MeshBuilder groundBoxes(TrackDocument document, TextureStore store) {
        int size = document.getTerrain().getGridSize();
        int[] lower = new int[size * size];
        int[] upper = new int[size * size];
        for (TrackGroundBox box : document.getGroundBoxes()) {
            for (int y = Math.max(0, box.getY()); y < Math.min(size, box.getY() + box.getHeight()); y++) {
                for (int x = Math.max(0, box.getX()); x < Math.min(size, box.getX() + box.getWidth()); x++) {
                    lower[x + y * size] = box.getLower();
                    upper[x + y * size] = box.getUpper();
                }
            }
        }
        MeshBuilder mesh = new MeshBuilder();
        for (TrackGroundBox box : document.getGroundBoxes()) {
            Vec3f[] c = groundBoxCorners(box);
            boolean single = box.getWidth() == 1 && box.getHeight() == 1;
            int[][] neighbours = {{0, -1}, {0, 1}, {1, 0}, {-1, 0}};
            for (int side = 0; side < 4; side++) {
                int nx = box.getX() + neighbours[side][0];
                int ny = box.getY() + neighbours[side][1];
                if (single && nx >= 0 && ny >= 0 && nx < size && ny < size
                        && lower[nx + ny * size] <= box.getLower() && upper[nx + ny * size] >= box.getUpper()) {
                    continue;
                }
                groundBoxFace(mesh, document, store, box, side, c, SIDE_TRIANGLES[side], SIDE_UPPER, 0.78f);
                groundBoxFace(mesh, document, store, box, side, c, SIDE_TRIANGLES[side + 4], SIDE_LOWER, 0.78f);
            }
            groundBoxFace(mesh, document, store, box, 4, c, new int[] {5, 4, 6}, new int[] {1, 0, 2}, 1);
            groundBoxFace(mesh, document, store, box, 4, c, new int[] {4, 7, 6}, new int[] {0, 3, 2}, 1);
            if (box.getLower() > 0) {
                groundBoxFace(mesh, document, store, box, 5, c, new int[] {1, 2, 0}, new int[] {1, 2, 0}, 0.55f);
                groundBoxFace(mesh, document, store, box, 5, c, new int[] {2, 3, 0}, new int[] {2, 3, 0}, 0.55f);
            }
            for (int[] edge : BOX_EDGES) {
                mesh.line(c[edge[0]], c[edge[1]], GROUND_BOX_WIRE);
            }
        }
        return mesh;
    }

    private static Vec3f[] groundBoxCorners(TrackGroundBox box) {
        float x0 = box.getX() * CELL;
        float y0 = box.getY() * CELL;
        float x1 = x0 + box.getWidth() * CELL;
        float y1 = y0 + box.getHeight() * CELL;
        float low = box.getLower() * TerrainPass.ALTITUDE_SCALE;
        float high = box.getUpper() * TerrainPass.ALTITUDE_SCALE;
        return new Vec3f[] {
            new Vec3f(x0, y0, low), new Vec3f(x1, y0, low), new Vec3f(x1, y1, low), new Vec3f(x0, y1, low),
            new Vec3f(x0, y0, high), new Vec3f(x1, y0, high), new Vec3f(x1, y1, high), new Vec3f(x0, y1, high)
        };
    }

    private static void groundBoxFace(
            MeshBuilder mesh, TrackDocument document, TextureStore store, TrackGroundBox box, int face,
            Vec3f[] corners, int[] triangle, int[] tileCorners, float brightness) {
        int[] words = box.getFaceTexture();
        int word = words != null && words.length > face ? words[face] : 0x0FFF;
        int index = word & 0x0FFF;
        TrackTexture texture = index < document.getTextures().size() ? document.getTextures().get(index) : null;
        int layer = store.layer(texture, false);
        int side = layer == TextureStore.NONE ? 64 : Math.max(texture.getWidth(), texture.getHeight());
        for (int k = 0; k < 3; k++) {
            float[] uv = TileCorners.uv(tileCorners[k], word, side);
            mesh.vertex(corners[triangle[k]], uv[0], uv[1], layer, layer == TextureStore.NONE ? GROUND_BOX : 0xFFFFFF, brightness);
        }
    }
}
