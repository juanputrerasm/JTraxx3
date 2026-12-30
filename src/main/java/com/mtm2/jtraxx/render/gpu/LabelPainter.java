package com.mtm2.jtraxx.render.gpu;

import com.mtm2.jtraxx.domain.track.TrackBox;
import com.mtm2.jtraxx.domain.track.TrackBoxObjectType;
import com.mtm2.jtraxx.domain.track.TrackCourse;
import com.mtm2.jtraxx.domain.track.TrackCourseSegment;
import com.mtm2.jtraxx.domain.track.TrackDocument;
import com.mtm2.jtraxx.domain.track.TrackDocument.TrackOrigin;
import com.mtm2.jtraxx.render.api.ViewportColors;
import com.mtm2.jtraxx.render.api.ViewportDefinition;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Ellipse2D;

/** Numbers, names and map dots, drawn over the finished picture so they stay sharp at any size. */
final class LabelPainter {
    private static final Font FONT = new Font(Font.SANS_SERIF, Font.BOLD, 11);
    private static final Font SMALL = new Font(Font.SANS_SERIF, Font.PLAIN, 9);

    private LabelPainter() {
    }

    static void paint(Graphics2D g, TrackDocument document, ViewportDefinition view, ViewCamera camera, ViewportColors colors) {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setFont(FONT);
        if (!camera.perspective && view.showObjects()) {
            mapObjects(g, document, view, camera, colors);
        }
        for (TrackCourse course : ScenePass.shownCourses(document, view)) {
            int number = 0;
            for (TrackCourseSegment segment : course.getSegments()) {
                Vec3f p = ScenePass.coursePoint(segment.getStart());
                if (near(view, p)) {
                    text(g, camera.project(p.x(), p.y(), p.z()), Integer.toString(number), Color.WHITE, true);
                }
                number++;
            }
        }
        if (view.showCourses() || view.showObjects()) {
            for (int i = 1; i < Math.min(9, document.getTrucks().size()); i++) {
                Vec3f[] p = ScenePass.chevron(document.getTrucks().get(i));
                if (near(view, p[0])) {
                    text(g, camera.project((p[0].x() + p[1].x() + p[2].x()) / 3, (p[0].y() + p[1].y() + p[2].y()) / 3, p[0].z()),
                            Integer.toString(i), Color.BLACK, false);
                }
            }
        }
        int selected = view.selectedBoxIndex();
        if (camera.perspective && view.showObjects() && view.showSelectionText() && selected >= 0 && selected < document.getBoxes().size()) {
            TrackBox box = document.getBoxes().get(selected);
            if (box.getModelName() == null || box.getModelName().isBlank()) {
                text(g, camera.project(box.getPosition()[0], box.getPosition()[1], TerrainPass.ALTITUDE_SCALE * box.getPosition()[2]),
                        box.getType() == TrackBoxObjectType.TYPE_RAMP ? "RAMP" : "BOX", Color.WHITE, true);
            }
        }
    }

    /** Within the drawn part of the track. */
    private static boolean near(ViewportDefinition view, Vec3f p) {
        return view.projectionMode() == ViewportDefinition.ProjectionMode.TOP_DOWN
                || Math.max(Math.abs(p.x() - view.cameraWorldX()), Math.abs(p.y() - view.cameraWorldY())) <= view.farClipWorld();
    }

    private static void mapObjects(Graphics2D g, TrackDocument document, ViewportDefinition view, ViewCamera camera, ViewportColors colors) {
        boolean details = document.getTrackOrigin() == TrackOrigin.HELLBENDER
                && !"false".equalsIgnoreCase(System.getProperty("jtraxx.debugDefMapLabels", "true").trim());
        for (int i = 0; i < document.getBoxes().size(); i++) {
            TrackBox box = document.getBoxes().get(i);
            if (ScenePass.isHidden(document, view, box)) {
                continue;
            }
            int[] at = box.getPosition();
            float[] p = camera.project(at[0], at[1], 0);
            if (p == null || p[0] < -8 || p[1] < -8 || p[0] > view.width() + 8 || p[1] > view.height() + 8) {
                continue;
            }
            g.setColor(new Color(i == view.selectedBoxIndex() ? 0xFFFF5A
                    : box.getType() == TrackBoxObjectType.TYPE_RAMP ? 0xFFFF00 : colors.objOutline() & 0xFFFFFF));
            g.fill(new Ellipse2D.Float(p[0] - 2.5f, p[1] - 2.5f, 5, 5));
            if (details && box.getFlightDefPlacementIndex() >= 0) {
                g.setFont(SMALL);
                g.setColor(new Color(0x00E5FF));
                g.drawString("#" + box.getFlightDefPlacementIndex() + " " + box.getModelName(), p[0] + 5, p[1] - 12);
                g.drawString(Math.floorDiv(at[0], 64) + ", " + Math.floorDiv(at[1], 64)
                        + "  raw " + box.getFlightDefRawX() + ":" + box.getFlightDefRawZ(), p[0] + 5, p[1] - 3);
                g.setFont(FONT);
            }
        }
    }

    private static void text(Graphics2D g, float[] at, String text, Color color, boolean shadow) {
        if (at == null) {
            return;
        }
        float x = at[0] - g.getFontMetrics().stringWidth(text) / 2f;
        float y = at[1] + 4;
        if (shadow) {
            g.setColor(new Color(0, 0, 0, 170));
            g.drawString(text, x + 1, y + 1);
        }
        g.setColor(color);
        g.drawString(text, x, y);
    }
}
