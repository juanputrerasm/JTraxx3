package com.mtm2.jtraxx.ui.panel;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/** Lines, labels and knobs drawn over the picture. All places are pixels of the picture; a null place is left out. */
public final class ViewportOverlay {
    private static final int KNOB_RADIUS = 8;

    private final List<Consumer<Graphics2D>> shapes = new ArrayList<>();

    public void line(int[] from, int[] to, Color color, float width) {
        if (from == null || to == null) {
            return;
        }
        shapes.add(g -> {
            g.setStroke(new BasicStroke(width));
            g.setColor(color);
            g.drawLine(from[0], from[1], to[0], to[1]);
        });
    }

    /** A closed line; the sides with an end behind the eye are left out. */
    public void outline(List<int[]> corners, Color color, float width) {
        for (int i = 0; i < corners.size(); i++) {
            line(corners.get(i), corners.get((i + 1) % corners.size()), color, width);
        }
    }

    public void label(int[] at, String text, Color color) {
        if (at == null) {
            return;
        }
        shapes.add(g -> {
            FontMetrics metrics = g.getFontMetrics();
            g.setColor(new Color(0, 0, 0, 150));
            g.fillRect(at[0] - 2, at[1] - metrics.getAscent(), metrics.stringWidth(text) + 4, metrics.getHeight());
            g.setColor(color);
            g.drawString(text, at[0], at[1]);
        });
    }

    /** A disc with a short text in it, to take hold of. */
    public void knob(int[] at, String text, Color fill, Color ink) {
        if (at == null) {
            return;
        }
        shapes.add(g -> {
            FontMetrics metrics = g.getFontMetrics();
            int radius = Math.max(KNOB_RADIUS, metrics.stringWidth(text) / 2 + 3);
            g.setStroke(new BasicStroke(1));
            g.setColor(fill);
            g.fillOval(at[0] - radius, at[1] - radius, 2 * radius, 2 * radius);
            g.setColor(Color.BLACK);
            g.drawOval(at[0] - radius, at[1] - radius, 2 * radius, 2 * radius);
            g.setColor(ink);
            g.drawString(text, at[0] - metrics.stringWidth(text) / 2, at[1] + metrics.getAscent() / 2 - 1);
        });
    }

    void paint(Graphics2D graphics) {
        graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        shapes.forEach(shape -> shape.accept(graphics));
    }
}
