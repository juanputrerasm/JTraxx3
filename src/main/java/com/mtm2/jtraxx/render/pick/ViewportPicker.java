package com.mtm2.jtraxx.render.pick;

import com.mtm2.jtraxx.domain.track.TrackBox;
import com.mtm2.jtraxx.domain.track.TrackCourse;
import com.mtm2.jtraxx.domain.track.TrackCourseSegment;
import com.mtm2.jtraxx.domain.track.TrackDocument;
import com.mtm2.jtraxx.domain.track.TrackGroundBox;
import com.mtm2.jtraxx.domain.track.TrackTerrain;
import com.mtm2.jtraxx.render.api.ViewportDefinition;
import java.util.Comparator;
import java.util.List;

/**
 * Finds what is under a pixel of the picture, and the pixel of a point on the track.
 *
 * <p>The ground and the ground boxes are hit exactly, by a ray. Objects, trucks and course points go by their distance
 * on the screen, counted as {@code |dx| + |dy|} with the limits Traxx uses.
 */
public final class ViewportPicker {
    /** World units a height step rises. */
    public static final int ALTITUDE_SCALE = 3;

    private static final int CELL = ViewportDefinition.GRID_CELL_SIZE;
    private static final int OBJECT_REACH = 128;
    private static final int TRUCK_REACH = 64;
    private static final int COURSE_REACH = 20;
    private static final double NEAR = 4;

    private final TrackDocument document;
    private final TrackTerrain terrain;
    private final ViewportDefinition view;
    private final boolean perspective;
    private final double[] ahead;
    private final double[] right;
    private final double[] up;
    private final double focal;

    /** A point on the ground: its cell, the grid point nearest to it, and its place with the height in steps. */
    public record Ground(int cellX, int cellY, int vertexX, int vertexY, int x, int y, int height) {
        public int[] position() {
            return new int[] {x, y, height};
        }
    }

    /** A face as the ground box lists them: low y, high y, high x, low x, top, bottom. */
    public record GroundBoxFace(TrackGroundBox box, int face) {
    }

    public ViewportPicker(TrackDocument document, ViewportDefinition view) {
        this.document = document;
        this.terrain = document.getTerrain();
        this.view = view;
        perspective = view.projectionMode() == ViewportDefinition.ProjectionMode.PERSPECTIVE;
        double yaw = Math.toRadians(view.yawDegrees());
        double pitch = Math.toRadians(view.pitchDegrees());
        ahead = new double[] {Math.sin(yaw) * Math.cos(pitch), Math.cos(yaw) * Math.cos(pitch), Math.sin(pitch)};
        right = new double[] {Math.cos(yaw), -Math.sin(yaw), 0};
        up = new double[] {-Math.sin(yaw) * Math.sin(pitch), -Math.cos(yaw) * Math.sin(pitch), Math.cos(pitch)};
        focal = view.width() / 2.0 / Math.tan(Math.toRadians(view.fovDegrees() / 2));
    }

    /** The pixel of a point whose height is in steps, or null when it is behind the eye. */
    public int[] project(double x, double y, double height) {
        if (!perspective) {
            return new int[] {
                (int) Math.round((x - view.centerWorldX()) * view.width() / view.visibleWorldWidth() + view.width() / 2.0),
                (int) Math.round((view.centerWorldY() - y) * view.height() / view.visibleWorldHeight() + view.height() / 2.0)
            };
        }
        double[] d = {x - view.cameraWorldX(), y - view.cameraWorldY(), height * ALTITUDE_SCALE - view.cameraWorldZ()};
        double depth = dot(d, ahead);
        if (depth < NEAR) {
            return null;
        }
        return new int[] {
            (int) Math.round(view.width() / 2.0 + dot(d, right) * focal / depth),
            (int) Math.round(view.height() / 2.0 - dot(d, up) * focal / depth)
        };
    }

    public int[] project(int[] position) {
        return project(position[0], position[1], position[2]);
    }

    /** The ground under a pixel, or null when there is none. */
    public Ground ground(int pixelX, int pixelY) {
        double[][] ray = ray(pixelX, pixelY);
        double distance = groundDistance(ray[0], ray[1]);
        if (distance == Double.POSITIVE_INFINITY) {
            return null;
        }
        int last = terrain.getGridSize() - 1;
        int x = clamp((int) Math.floor(ray[0][0] + ray[1][0] * distance), 0, (last + 1) * CELL - 1);
        int y = clamp((int) Math.floor(ray[0][1] + ray[1][1] * distance), 0, (last + 1) * CELL - 1);
        return new Ground(
                x / CELL, y / CELL, Math.min(last, (x + CELL / 2) / CELL), Math.min(last, (y + CELL / 2) / CELL),
                x, y, terrain.interpolateHeightAt(x, y));
    }

    /** The ground box face under a pixel, or null; one behind the ground does not count. */
    public GroundBoxFace groundBoxFace(int pixelX, int pixelY) {
        double[][] ray = ray(pixelX, pixelY);
        double nearest = groundDistance(ray[0], ray[1]) + 1;
        GroundBoxFace found = null;
        for (TrackGroundBox box : document.getGroundBoxes()) {
            double[] low = {box.getX() * CELL, box.getY() * CELL, box.getLower() * ALTITUDE_SCALE};
            double[] high = {
                (box.getX() + box.getWidth()) * CELL, (box.getY() + box.getHeight()) * CELL,
                box.getUpper() * ALTITUDE_SCALE
            };
            double enter = Double.NEGATIVE_INFINITY;
            double leave = Double.POSITIVE_INFINITY;
            int face = -1;
            for (int axis = 0; axis < 3; axis++) {
                double from = ray[0][axis];
                double speed = ray[1][axis];
                if (Math.abs(speed) < 1e-12) {
                    if (from < low[axis] || from > high[axis]) {
                        leave = Double.NEGATIVE_INFINITY;
                    }
                    continue;
                }
                double in = ((speed > 0 ? low : high)[axis] - from) / speed;
                double out = ((speed > 0 ? high : low)[axis] - from) / speed;
                if (in > enter) {
                    enter = in;
                    face = switch (axis) {
                        case 0 -> speed > 0 ? 3 : 2;
                        case 1 -> speed > 0 ? 0 : 1;
                        default -> speed > 0 ? 5 : 4;
                    };
                }
                leave = Math.min(leave, out);
            }
            if (enter >= 0 && enter <= leave && enter < nearest) {
                nearest = enter;
                found = new GroundBoxFace(box, face);
            }
        }
        return found;
    }

    /** The object nearest to a pixel, or -1. */
    public int object(int pixelX, int pixelY) {
        Nearest nearest = new Nearest(pixelX, pixelY, OBJECT_REACH);
        List<TrackBox> boxes = document.getBoxes();
        for (int i = 0; i < boxes.size(); i++) {
            nearest.offer(i, boxes.get(i).getPosition());
        }
        return nearest.index;
    }

    /** The objects whose place is in the picture, the nearest to the eye first. */
    public List<TrackBox> visibleObjects() {
        return document.getBoxes().stream()
                .filter(box -> isVisible(box.getPosition()))
                .sorted(Comparator.comparingDouble(box -> distanceFromEye(box.getPosition())))
                .toList();
    }

    private double distanceFromEye(int[] position) {
        double eyeX = perspective ? view.cameraWorldX() : view.centerWorldX();
        double eyeY = perspective ? view.cameraWorldY() : view.centerWorldY();
        return Math.hypot(position[0] - eyeX, position[1] - eyeY);
    }

    private boolean isVisible(int[] position) {
        int[] at = perspective && distanceFromEye(position) > view.farClipWorld() ? null : project(position);
        return at != null && at[0] >= 0 && at[1] >= 0 && at[0] < view.width() && at[1] < view.height();
    }

    /** The truck nearest to a pixel, or -1. Truck 0 is not drawn and cannot be picked. */
    public int truck(int pixelX, int pixelY) {
        Nearest nearest = new Nearest(pixelX, pixelY, TRUCK_REACH);
        for (int i = 1; i < Math.min(9, document.getTrucks().size()); i++) {
            nearest.offer(i, document.getTrucks().get(i).getPosition());
        }
        return nearest.index;
    }

    /** The course point nearest to a pixel: twice the segment's index, plus one for its end; or -1. */
    public int coursePoint(TrackCourse course, int pixelX, int pixelY) {
        Nearest nearest = new Nearest(pixelX, pixelY, COURSE_REACH);
        int index = 0;
        for (TrackCourseSegment segment : course.getSegments()) {
            nearest.offer(index++, segment.getStart());
            nearest.offer(index++, segment.getEnd());
        }
        return nearest.index;
    }

    private final class Nearest {
        private final int pixelX;
        private final int pixelY;
        private int distance;
        private int index = -1;

        Nearest(int pixelX, int pixelY, int reach) {
            this.pixelX = pixelX;
            this.pixelY = pixelY;
            distance = reach;
        }

        void offer(int candidate, int[] position) {
            if (!isVisible(position)) {
                return;
            }
            int[] at = project(position);
            int away = Math.abs(at[0] - pixelX) + Math.abs(at[1] - pixelY);
            if (away < distance) {
                distance = away;
                index = candidate;
            }
        }
    }

    /** Start and direction of the line of sight through a pixel. */
    private double[][] ray(int pixelX, int pixelY) {
        if (!perspective) {
            double x = view.centerWorldX() + (pixelX - view.width() / 2.0) * view.visibleWorldWidth() / view.width();
            double y = view.centerWorldY() - (pixelY - view.height() / 2.0) * view.visibleWorldHeight() / view.height();
            return new double[][] {{x, y, 65536}, {0, 0, -1}};
        }
        double across = (pixelX - view.width() / 2.0) / focal;
        double upwards = (view.height() / 2.0 - pixelY) / focal;
        double[] direction = new double[3];
        for (int i = 0; i < 3; i++) {
            direction[i] = ahead[i] + right[i] * across + up[i] * upwards;
        }
        return new double[][] {{view.cameraWorldX(), view.cameraWorldY(), view.cameraWorldZ()}, direction};
    }

    /** Walks the cells below the ray in order and tests the two triangles of each. */
    private double groundDistance(double[] from, double[] direction) {
        int size = terrain.getGridSize();
        double enter = 0;
        double leave = Double.POSITIVE_INFINITY;
        for (int axis = 0; axis < 2; axis++) {
            if (Math.abs(direction[axis]) < 1e-12) {
                if (from[axis] < 0 || from[axis] >= size * CELL) {
                    return Double.POSITIVE_INFINITY;
                }
                continue;
            }
            double a = -from[axis] / direction[axis];
            double b = (size * CELL - from[axis]) / direction[axis];
            enter = Math.max(enter, Math.min(a, b));
            leave = Math.min(leave, Math.max(a, b));
        }
        if (enter > leave) {
            return Double.POSITIVE_INFINITY;
        }
        int x = clamp((int) Math.floor((from[0] + direction[0] * enter) / CELL), 0, size - 1);
        int y = clamp((int) Math.floor((from[1] + direction[1] * enter) / CELL), 0, size - 1);
        while (x >= 0 && y >= 0 && x < size && y < size) {
            double hit = cellDistance(x, y, from, direction);
            if (hit != Double.POSITIVE_INFINITY) {
                return hit;
            }
            double nextX = boundary(x, from[0], direction[0]);
            double nextY = boundary(y, from[1], direction[1]);
            if (Math.min(nextX, nextY) == Double.POSITIVE_INFINITY) {
                break;
            }
            if (nextX < nextY) {
                x += direction[0] > 0 ? 1 : -1;
            } else {
                y += direction[1] > 0 ? 1 : -1;
            }
        }
        return Double.POSITIVE_INFINITY;
    }

    private static double boundary(int cell, double from, double direction) {
        if (Math.abs(direction) < 1e-12) {
            return Double.POSITIVE_INFINITY;
        }
        return ((direction > 0 ? cell + 1 : cell) * CELL - from) / direction;
    }

    private double cellDistance(int x, int y, double[] from, double[] direction) {
        double[] a = corner(x, y, 0, 0);
        double[] b = corner(x, y, 1, 0);
        double[] c = corner(x, y, 1, 1);
        double[] d = corner(x, y, 0, 1);
        return ((x + y) & 1) == 0
                ? Math.min(triangle(a, b, c, from, direction), triangle(a, c, d, from, direction))
                : Math.min(triangle(a, b, d, from, direction), triangle(b, c, d, from, direction));
    }

    private double[] corner(int x, int y, int dx, int dy) {
        int size = terrain.getGridSize();
        float height = terrain.sampleHeight(Math.min(size - 1, x + dx) + Math.min(size - 1, y + dy) * size);
        return new double[] {(x + dx) * CELL, (y + dy) * CELL, height * ALTITUDE_SCALE};
    }

    /** Distance along the ray to a triangle, from either side (Moeller and Trumbore). */
    private static double triangle(double[] a, double[] b, double[] c, double[] from, double[] direction) {
        double[] ab = minus(b, a);
        double[] ac = minus(c, a);
        double[] p = cross(direction, ac);
        double det = dot(ab, p);
        if (Math.abs(det) < 1e-9) {
            return Double.POSITIVE_INFINITY;
        }
        double[] s = minus(from, a);
        double u = dot(s, p) / det;
        double[] q = cross(s, ab);
        double v = dot(direction, q) / det;
        double distance = dot(ac, q) / det;
        double slack = 1e-9;
        return u < -slack || v < -slack || u + v > 1 + slack || distance < 0 ? Double.POSITIVE_INFINITY : distance;
    }

    private static double[] minus(double[] a, double[] b) {
        return new double[] {a[0] - b[0], a[1] - b[1], a[2] - b[2]};
    }

    private static double[] cross(double[] a, double[] b) {
        return new double[] {a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]};
    }

    private static double dot(double[] a, double[] b) {
        return a[0] * b[0] + a[1] * b[1] + a[2] * b[2];
    }

    private static int clamp(int value, int low, int high) {
        return Math.max(low, Math.min(high, value));
    }
}
