package com.mtm2.jtraxx.ui.panel;

import com.mtm2.jtraxx.render.api.RenderFrame;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Polygon;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.util.function.Consumer;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;

/** Shows the last drawn picture with an overlay, and tells a handler what the mouse does over it. */
public final class RenderViewportPanel extends JPanel {
    /** A move with the button held counts as a drag only this long after the press, as in Traxx. */
    private static final long CLICK_MILLIS = 200;
    private static final int MARKER = 8;

    /** Mouse events in the pixels of the picture. */
    public interface MouseHandler {
        /** The mouse moved with no button held; null when it left the picture. */
        void moved(Pointer pointer);

        void pressed(Pointer pointer);

        void dragged(Pointer pointer, int dx, int dy);

        void released();

        void doubleClicked(Pointer pointer);

        void menuAsked(Pointer pointer, int panelX, int panelY);
    }

    private final boolean map;
    private BufferedImage image;
    /** The picture's size in viewport pixels, which the overlay and the mouse use; the image may be finer. */
    private int frameWidth;
    private int frameHeight;
    private String emptyMessage = "Open a POD, TXX, or SIT file to begin.";
    private MouseHandler handler;
    private Consumer<ViewportOverlay> overlaySource;
    private Polygon marker;

    /** @param map true for the small overview, false for the main view */
    public RenderViewportPanel(boolean map) {
        this.map = map;
        setBackground(Color.BLACK);
        setPreferredSize(map ? new Dimension(180, 180) : new Dimension(800, 560));
        setMinimumSize(map ? new Dimension(180, 180) : new Dimension(320, 240));
        setFocusable(true);
        // Tab belongs to the tools.
        setFocusTraversalKeysEnabled(map);
        Mouse mouse = new Mouse();
        addMouseListener(mouse);
        addMouseMotionListener(mouse);
    }

    private final class Mouse extends MouseAdapter {
        private boolean held;
        private long pressedAt;
        private Pointer last;

        @Override
        public void mousePressed(MouseEvent event) {
            requestFocusInWindow();
            Pointer pointer = pointer(event);
            if (handler == null || pointer == null || askedMenu(event, pointer) || !SwingUtilities.isLeftMouseButton(event)) {
                return;
            }
            held = true;
            pressedAt = event.getWhen();
            last = pointer;
            handler.pressed(pointer);
        }

        @Override
        public void mouseReleased(MouseEvent event) {
            if (handler == null) {
                return;
            }
            if (held && SwingUtilities.isLeftMouseButton(event)) {
                // Also outside the picture: a drag left open would swallow the next edits.
                held = false;
                handler.released();
            }
            Pointer pointer = pointer(event);
            if (pointer != null) {
                askedMenu(event, pointer);
            }
        }

        private boolean askedMenu(MouseEvent event, Pointer pointer) {
            if (event.isPopupTrigger()) {
                handler.moved(pointer);
                handler.menuAsked(pointer, event.getX(), event.getY());
                return true;
            }
            return false;
        }

        @Override
        public void mouseClicked(MouseEvent event) {
            Pointer pointer = pointer(event);
            if (handler != null && pointer != null && event.getClickCount() == 2 && SwingUtilities.isLeftMouseButton(event)) {
                handler.doubleClicked(pointer);
            }
        }

        @Override
        public void mouseMoved(MouseEvent event) {
            if (handler != null) {
                handler.moved(pointer(event));
            }
        }

        @Override
        public void mouseExited(MouseEvent event) {
            if (handler != null && !held) {
                handler.moved(null);
            }
        }

        @Override
        public void mouseDragged(MouseEvent event) {
            Pointer pointer = pointer(event);
            if (held && pointer != null && event.getWhen() - pressedAt >= CLICK_MILLIS) {
                handler.dragged(pointer, pointer.x() - last.x(), pointer.y() - last.y());
                last = pointer;
            }
        }
    }

    public void setMouseHandler(MouseHandler handler) {
        this.handler = handler;
    }

    /** Fills the overlay every time the panel is painted. */
    public void setOverlaySource(Consumer<ViewportOverlay> source) {
        overlaySource = source;
    }

    public void setFrame(RenderFrame frame) {
        if (image == null || image.getWidth() != frame.pixelWidth() || image.getHeight() != frame.pixelHeight()) {
            image = new BufferedImage(frame.pixelWidth(), frame.pixelHeight(), BufferedImage.TYPE_INT_ARGB);
        }
        frameWidth = frame.width();
        frameHeight = frame.height();
        int[] target = ((DataBufferInt) image.getRaster().getDataBuffer()).getData();
        System.arraycopy(frame.argbPixels(), 0, target, 0, Math.min(target.length, frame.argbPixels().length));
        repaint();
    }

    public void setEmptyMessage(String message) {
        emptyMessage = message;
        repaint();
    }

    /** Shows where the camera is and where it looks. */
    public void setMarker(int x, int y, double yawDegrees) {
        double angle = Math.toRadians(yawDegrees);
        marker = new Polygon();
        for (double[] corner : new double[][] {{0, 1.4}, {2.5, 1}, {-2.5, 1}}) {
            marker.addPoint(
                    x + (int) Math.round(Math.sin(angle + corner[0]) * MARKER * corner[1]),
                    y - (int) Math.round(Math.cos(angle + corner[0]) * MARKER * corner[1]));
        }
        repaint();
    }

    private double scale() {
        return Math.min(getWidth() / (double) frameWidth, getHeight() / (double) frameHeight);
    }

    private Pointer pointer(MouseEvent event) {
        if (image == null || getWidth() == 0 || getHeight() == 0) {
            return null;
        }
        double scale = scale();
        int x = (int) Math.floor((event.getX() - (getWidth() - frameWidth * scale) / 2) / scale);
        int y = (int) Math.floor((event.getY() - (getHeight() - frameHeight * scale) / 2) / scale);
        return x < 0 || y < 0 || x >= frameWidth || y >= frameHeight
                ? null : new Pointer(x, y, event.isShiftDown(), event.isControlDown());
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);
        Graphics2D g = (Graphics2D) graphics.create();
        if (image == null) {
            g.setColor(new Color(210, 210, 210));
            g.drawString(emptyMessage, 16, 24);
            g.dispose();
            return;
        }
        double scale = scale();
        g.translate((getWidth() - frameWidth * scale) / 2, (getHeight() - frameHeight * scale) / 2);
        g.scale(scale, scale);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, map
                ? RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR : RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.drawImage(image, 0, 0, frameWidth, frameHeight, null);
        g.clipRect(0, 0, frameWidth, frameHeight);
        if (overlaySource != null) {
            ViewportOverlay overlay = new ViewportOverlay();
            overlaySource.accept(overlay);
            overlay.paint(g);
        }
        if (marker != null) {
            g.setColor(new Color(0, 220, 0));
            g.fillPolygon(marker);
            g.setColor(Color.BLACK);
            g.drawPolygon(marker);
        }
        g.dispose();
    }
}
