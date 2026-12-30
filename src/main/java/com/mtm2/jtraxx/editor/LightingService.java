package com.mtm2.jtraxx.editor;

import com.mtm2.jtraxx.domain.track.TrackBox;
import com.mtm2.jtraxx.domain.track.TrackBoxObjectType;
import com.mtm2.jtraxx.domain.track.TrackDocument;
import com.mtm2.jtraxx.domain.track.TrackGroundBox;
import com.mtm2.jtraxx.domain.track.TrackModel;
import com.mtm2.jtraxx.domain.track.TrackTerrain;
import java.util.Arrays;

/** Works out the light of the ground: CTrackPOD::BuildLighting and CTrackPODTerrain::BuildLte. */
public final class LightingService {
    /** Bytes of light a cell; only the first is used. */
    private static final int STRIDE = 7;
    private static final int SIDE = 256;
    private static final int LEAST = 8;
    /** How many cells away something may cast a shadow, and how far the sun's ray climbs in each. */
    private static final int SHADOW_CELLS = 16;
    private static final int SHADOW_CLIMB = 12;
    private static final int TYPE_COLLIDE_FACING = 9;
    private static final int TYPE_MOVING = 10;

    /** Where the sun is; the vector goes into the level file as x, height, y. */
    public enum Sun {
        NOON(0, 0, new int[] {0, -64000, 0}),
        NORTH(0, 1, new int[] {0, -46333, -46333}),
        EAST(1, 0, new int[] {-46333, -46333, 0}),
        SOUTH(0, -1, new int[] {0, -46333, 46333}),
        WEST(-1, 0, new int[] {46333, -46333, 0});

        private final int x;
        private final int y;
        private final int[] vector;

        Sun(int x, int y, int[] vector) {
            this.x = x;
            this.y = y;
            this.vector = vector;
        }

        /** The place nearest to a level's sun, as Traxx's window shows it. */
        public static Sun of(int[] vector) {
            if (Math.abs(vector[0]) < 1000 && Math.abs(vector[2]) < 1000) {
                return NOON;
            }
            return vector[2] < 0 ? NORTH : vector[0] < 0 ? EAST : vector[2] > 0 ? SOUTH : WEST;
        }
    }

    /**
     * @param dark light of ground turned away from the sun, 0 to 255
     * @param bright light of ground facing it, 0 to 255
     * @param altitudeBias percent by which low ground gets darker
     * @param shadow percent of light a shadow takes
     */
    public record Settings(int dark, int bright, int altitudeBias, int shadow) {
        public static final Settings DEFAULT = new Settings(153, 237, 0, 0);
    }

    public void bake(TrackDocument document, Settings settings, Sun sun) {
        document.setSunVector(sun.vector.clone());
        document.setShadowIntensity(2 * settings.bright() * (100 - settings.shadow()));
        TrackTerrain terrain = document.getTerrain();
        int[] height = new int[SIDE * SIDE];
        for (int i = 0; i < height.length; i++) {
            height[i] = terrain.sampleHeightByte(i);
        }
        int[] light = ground(height, settings, sun);
        if (settings.altitudeBias() > 0) {
            biasByAltitude(light, height, settings.altitudeBias());
        }
        if (settings.shadow() > 0) {
            shadowsOfGround(light, height, boxBottoms(document), settings.shadow(), sun);
            for (TrackBox box : document.getBoxes()) {
                shadowOfObject(light, document, box, settings.shadow(), sun);
            }
        }
        byte[] lte = new byte[light.length * STRIDE];
        for (int i = 0; i < light.length; i++) {
            lte[i * STRIDE] = (byte) light[i];
        }
        terrain.setLteData(lte);
    }

    /** Light by the mean slope of the four triangles around each point. The map wraps at its edges. */
    private static int[] ground(int[] height, Settings settings, Sun sun) {
        int[] light = new int[height.length];
        if (settings.dark() == settings.bright()) {
            Arrays.fill(light, settings.dark());
            return light;
        }
        for (int y = 0; y < SIDE; y++) {
            for (int x = 0; x < SIDE; x++) {
                int west = height[at(x - 1, y)];
                int east = height[at(x + 1, y)];
                int south = height[at(x, y - 1)];
                int north = height[at(x, y + 1)];
                // Traxx's four cross products, added up.
                int nx = 128 * (east - west);
                int ny = 128 * (south - north);
                int nz = -4 * 64 * 64;
                float length = (float) Math.sqrt((double) nx * nx + (double) ny * ny + (double) nz * nz);
                float facing = Math.abs(nz) / length + sun.y * ny / length - sun.x * nx / length;
                light[x + y * SIDE] = limited(
                        settings.dark() + (int) ((float) (settings.bright() - settings.dark()) * facing));
            }
        }
        return light;
    }

    private static void biasByAltitude(int[] light, int[] height, int bias) {
        int top = Arrays.stream(height).max().orElse(0);
        for (int i = 0; i < light.length; i++) {
            int below = top - height[i];
            light[i] = limited((65536 - bias * below * below / 100) * light[i] >> 16);
        }
    }

    private static int[] boxBottoms(TrackDocument document) {
        int[] bottoms = new int[SIDE * SIDE];
        for (TrackGroundBox box : document.getGroundBoxes()) {
            bottoms[at(box.getX(), box.getY())] = box.getLower();
        }
        return bottoms;
    }

    /** Points under a raised ground box, or behind higher ground or boxes towards the sun, get darker. */
    private static void shadowsOfGround(int[] light, int[] height, int[] bottoms, int shadow, Sun sun) {
        for (int y = 0; y < SIDE; y++) {
            for (int x = 0; x < SIDE; x++) {
                int cell = x + y * SIDE;
                boolean dark = sun == Sun.NOON
                        ? boxBetween(bottoms, x, y, height[cell], 255)
                        : isBehind(height, bottoms, x, y, sun);
                if (dark) {
                    darken(light, cell, shadow);
                }
            }
        }
    }

    private static boolean isBehind(int[] height, int[] bottoms, int x, int y, Sun sun) {
        int ray = height[x + y * SIDE];
        for (int step = 0; step < SHADOW_CELLS; step++) {
            // A byte in Traxx: just below 250 it wraps to nearly 0, and boxes there cast no shadow.
            int top = ray >= 250 ? 255 : ray + SHADOW_CLIMB & 255;
            boolean box = boxBetween(bottoms, x, y, ray, top);
            ray += SHADOW_CLIMB;
            x += sun.x;
            y += sun.y;
            if (ray >= 255 || x < 0 || y < 0 || x >= SIDE || y >= SIDE) {
                return false;
            }
            if (box || height[x + y * SIDE] > ray) {
                return true;
            }
        }
        return false;
    }

    /** Whether one of the four cells around a point has a ground box that starts in a range of heights. */
    private static boolean boxBetween(int[] bottoms, int x, int y, int above, int most) {
        for (int cell : new int[] {at(x, y), at(x, y - 1), at(x - 1, y), at(x - 1, y - 1)}) {
            if (bottoms[cell] > above && bottoms[cell] <= most) {
                return true;
            }
        }
        return false;
    }

    /** Fixed objects darken a rectangle as wide as they are, and as long as they are high. */
    private static void shadowOfObject(int[] light, TrackDocument document, TrackBox box, int shadow, Sun sun) {
        int type = box.getType();
        if (box.getMass() >= 1 || type == TrackBoxObjectType.TYPE_CHECKPOINT || type == TYPE_MOVING
                || type == TrackBoxObjectType.TYPE_RAMP) {
            return;
        }
        TrackModel.VertexBounds size = bounds(document, box);
        if (size == null) {
            return;
        }
        int across = size.maxX() - size.minX();
        int along = size.maxY() - size.minY();
        int wide;
        if (type == TrackBoxObjectType.TYPE_NO_COLLIDE_FACING || type == TYPE_COLLIDE_FACING) {
            wide = Math.max(across, along);
        } else if (sun == Sun.NOON) {
            wide = (across + along) / 2;
        } else {
            wide = sun.y != 0 ? across : along;
        }
        wide >>= 6;
        if (wide < 32) {
            return;
        }
        int cells = (wide + 15) / 64;
        int high = (size.maxZ() - size.minZ() >> 6) / 64;
        int x = (box.getPosition()[0] + 31) / 64 & 255;
        int y = (box.getPosition()[1] + 31) / 64 & 255;
        int left = x - cells / 2;
        int right = x + cells / 2;
        int bottom = y - cells / 2;
        // At noon Traxx reaches twice as far north as south.
        int top = y + cells;
        switch (sun) {
            case NORTH -> {
                bottom = y - high;
                top = y;
            }
            case EAST -> {
                left = x - high;
                right = x;
            }
            case SOUTH -> {
                bottom = y;
                top = y + high;
            }
            case WEST -> {
                left = x;
                right = x + high;
            }
            default -> {
            }
        }
        for (int j = bottom; j <= top; j++) {
            for (int i = left; i <= right; i++) {
                darken(light, at(i, j), 2 * shadow / 3);
            }
        }
    }

    private static TrackModel.VertexBounds bounds(TrackDocument document, TrackBox box) {
        String name = TrackDocument.modelBasenameKey(box.getModelName());
        if (name.isEmpty()) {
            return null;
        }
        return document.getModels().stream()
                .filter(model -> TrackDocument.modelBasenameKey(model.getName()).equals(name))
                .findFirst().map(TrackModel::getRawVertexBounds).orElse(null);
    }

    private static void darken(int[] light, int cell, int percent) {
        light[cell] = limited((100 - percent) * light[cell] / 100);
    }

    private static int limited(int light) {
        return Math.max(LEAST, Math.min(255, light));
    }

    private static int at(int x, int y) {
        return (x & 255) + (y & 255) * SIDE;
    }
}
