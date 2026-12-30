package com.mtm2.jtraxx.render.gpu;

import com.mtm2.jtraxx.domain.track.TrackDocument;
import com.mtm2.jtraxx.domain.track.TrackTexture;
import java.util.List;
import openphotex.cpr.CprRoads;
import openphotex.terrain.HbCavern;
import openphotex.tv.TvTnl;

/** The shapes only the view-only games have: CART's road, Hellbender's caverns and the tunnels. No OpenGL here. */
final class LevelMeshes {
    /** World units per foot: a cell is 32 feet across. */
    private static final float FOOT = 2f;
    /** World height per foot. */
    private static final float FOOT_UP = TerrainPass.ALTITUDE_SCALE / 2;
    /** The road lies this far over the ground it follows. */
    private static final float ROAD_LIFT = 8;
    private static final int NO_PICTURE = 0x717178;
    private static final int FENCE = 0xA0A8B0;
    /** World units per tunnel file unit: a segment is as long as a cell. */
    private static final float TUNNEL_SCALE = 64f / TvTnl.TUNNEL_SEGMENT_LENGTH;
    /** 128 of them make a height step. */
    private static final float TUNNEL_SCALE_UP = TerrainPass.ALTITUDE_SCALE / 128;

    private LevelMeshes() {
    }

    private static int layer(TextureStore store, List<TrackTexture> textures, double index) {
        return index >= 0 && index < textures.size() ? store.layer(textures.get((int) index), false) : TextureStore.NONE;
    }

    private static void quad(MeshBuilder mesh, Vec3f[] p, float[][] uv, int layer, int plain) {
        for (int k : new int[] {0, 1, 2, 0, 2, 3}) {
            mesh.vertex(p[k], uv[k][0], uv[k][1], layer, layer == TextureStore.NONE ? plain : 0xFFFFFF, 1);
        }
    }

    /** The road, its walls, and the catch fences as lines. */
    static MeshBuilder road(TrackDocument document, TextureStore store) {
        MeshBuilder mesh = new MeshBuilder();
        List<TrackTexture> textures = document.getRaceTrackTextures();
        CprRoads.CprRoad road = CprRoads.buildCprRoad(document.getRaceTrackSurfaces(), Math.max(1, textures.size()));
        for (CprRoads.CprRoadQuad quad : road.quads()) {
            Vec3f[] p = new Vec3f[4];
            float[][] uv = new float[4][];
            for (int k = 0; k < 4; k++) {
                p[k] = roadPoint(quad.corners()[k], 0);
                uv[k] = new float[] {(float) quad.uvs()[k][0], (float) quad.uvs()[k][1]};
            }
            if (!wraps(p)) {
                quad(mesh, p, uv, layer(store, textures, quad.texture()), NO_PICTURE);
            }
        }
        for (CprRoads.CprRoadWall wall : road.walls()) {
            for (CprRoads.CprRoadWallPanel panel : wall.panels()) {
                Vec3f[] p = {
                    roadPoint(wall.from(), panel.baseFt()), roadPoint(wall.from(), panel.topFt()),
                    roadPoint(wall.to(), panel.topFt()), roadPoint(wall.to(), panel.baseFt())
                };
                if (wraps(p)) {
                    continue;
                }
                if (panel.fence()) {
                    mesh.line(p[1], p[2], FENCE);
                    mesh.line(p[0], p[1], FENCE);
                    continue;
                }
                float top = (float) panel.vTop();
                float bottom = (float) panel.vBottom();
                // Lettering reads from the track's side.
                float from = wall.facing() < 0 ? 0 : (float) wall.uRepeat();
                float to = (float) wall.uRepeat() - from;
                quad(mesh, p, new float[][] {{from, bottom}, {from, top}, {to, top}, {to, bottom}},
                        layer(store, textures, panel.texture()), NO_PICTURE);
            }
        }
        return mesh;
    }

    /** Positions left of or below the map's corner come round on its other side. */
    private static Vec3f roadPoint(double[] feet, double up) {
        float x = (float) feet[0] * FOOT;
        float y = (float) feet[2] * FOOT;
        return new Vec3f(x < 0 ? x + 16384 : x, y < 0 ? y + 16384 : y, (float) (feet[1] + up) * FOOT_UP + ROAD_LIFT);
    }

    /** Whether the piece crosses the map's edge, where its corners land on opposite sides. */
    private static boolean wraps(Vec3f[] p) {
        for (Vec3f corner : p) {
            if (Math.abs(corner.x() - p[0].x()) > 8192 || Math.abs(corner.y() - p[0].y()) > 8192) {
                return true;
            }
        }
        return false;
    }

    /** The floor and ceiling of every hollow part. */
    static MeshBuilder cavern(TrackDocument document, TextureStore store) {
        MeshBuilder mesh = new MeshBuilder();
        HbCavern.HbUnderground cavern = document.getCavern();
        if (cavern == null) {
            return mesh;
        }
        int size = cavern.gridSize();
        for (int y = 0; y + 1 < size; y++) {
            for (int x = 0; x + 1 < size; x++) {
                int i = x + y * size;
                if (cavern.mask()[i] != 0 && cavern.mask()[i + 1] != 0 && cavern.mask()[i + size] != 0 && cavern.mask()[i + size + 1] != 0) {
                    cavernCell(mesh, document, store, x, y, size, cavern.floorHeights(), cavern.floorClr());
                    cavernCell(mesh, document, store, x, y, size, cavern.ceilingHeights(), cavern.ceilingClr());
                }
            }
        }
        return mesh;
    }

    private static void cavernCell(
            MeshBuilder mesh, TrackDocument document, TextureStore store, int x, int y, int size, byte[] heights, byte[] clr) {
        int[][] corners = {{x, y}, {x + 1, y}, {x + 1, y + 1}, {x, y + 1}};
        int at = (x + y * size) * 2;
        int word = Byte.toUnsignedInt(clr[at]) | Byte.toUnsignedInt(clr[at + 1]) << 8;
        int index = word & 0x0FFF;
        int layer = layer(store, document.getTextures(), index);
        int side = layer == TextureStore.NONE ? 64 : document.getTextures().get(index).getWidth();
        Vec3f[] p = new Vec3f[4];
        float[][] uv = new float[4][];
        for (int k = 0; k < 4; k++) {
            int height = Byte.toUnsignedInt(heights[corners[k][0] + corners[k][1] * size]) + HbCavern.HB_UNDERGROUND_BIAS;
            p[k] = new Vec3f(corners[k][0] * 64f, corners[k][1] * 64f, height * TerrainPass.ALTITUDE_SCALE);
            uv[k] = TileCorners.uv(k, word, side);
        }
        quad(mesh, p, uv, layer, NO_PICTURE);
    }

    /** The tube of a tunnel level, running north from {@link TrackDocument#TUNNEL_START}. */
    static MeshBuilder tunnel(TrackDocument document, TextureStore store) {
        MeshBuilder mesh = new MeshBuilder();
        if (document.getTunnel() == null) {
            return mesh;
        }
        for (TvTnl.TunnelSegment segment : document.getTunnel().segments()) {
            TvTnl.TunnelSegmentGeometry shape = TvTnl.tunnelSegmentGeometry(segment);
            for (TvTnl.TunnelFace face : shape.faces()) {
                Vec3f[] p = {
                    tunnelPoint(shape.ringA()[face.a()]), tunnelPoint(shape.ringB()[face.a()]),
                    tunnelPoint(shape.ringB()[face.b()]), tunnelPoint(shape.ringA()[face.b()])
                };
                quad(mesh, p, new float[][] {{0, 1}, {0, 0}, {1, 0}, {1, 1}}, layer(store, document.getTextures(), (int) face.texture() & 0x0FFF), NO_PICTURE);
            }
        }
        return mesh;
    }

    private static Vec3f tunnelPoint(double[] p) {
        int[] start = TrackDocument.TUNNEL_START;
        return new Vec3f(
                start[0] + (float) p[0] * TUNNEL_SCALE, start[1] + (float) p[2] * TUNNEL_SCALE, start[2] * TerrainPass.ALTITUDE_SCALE + (float) p[1] * TUNNEL_SCALE_UP);
    }
}
