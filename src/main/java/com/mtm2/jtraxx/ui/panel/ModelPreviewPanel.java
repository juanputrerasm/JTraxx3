package com.mtm2.jtraxx.ui.panel;

import com.mtm2.jtraxx.domain.track.TrackDocument;
import com.mtm2.jtraxx.domain.track.TrackModel;
import com.mtm2.jtraxx.domain.track.TrackModelPolygon;
import com.mtm2.jtraxx.render.api.ModelPreview;
import com.mtm2.jtraxx.render.api.RenderFrame;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.event.HierarchyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.MouseWheelEvent;
import java.awt.image.BufferedImage;
import javax.swing.JComponent;
import javax.swing.Timer;

/** One model that the mouse turns, and the wheel brings nearer. */
public final class ModelPreviewPanel extends JComponent {
    private static final int BACKGROUND = 0x303438;
    private static final int ANIMATION_MILLIS = 66;

    private final ModelPreview renderer;
    private final Timer timer = new Timer(ANIMATION_MILLIS, event -> repaint());
    private TrackDocument document;
    private TrackModel model;
    private double yaw = 30;
    private double elevation = 20;
    private double zoom = 1;
    private Point grabbed;
    private Runnable turned = () -> { };
    private String failure;

    public ModelPreviewPanel(ModelPreview renderer, int width, int height) {
        this.renderer = renderer;
        setPreferredSize(new Dimension(width, height));
        setToolTipText("Drag to turn, use the wheel to zoom");
        MouseAdapter mouse = new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent event) {
                grabbed = event.getPoint();
            }

            @Override
            public void mouseDragged(MouseEvent event) {
                turnTo(yaw + (event.getX() - grabbed.x) * 0.6, elevation + (event.getY() - grabbed.y) * 0.6);
                grabbed = event.getPoint();
                turned.run();
            }

            @Override
            public void mouseWheelMoved(MouseWheelEvent event) {
                zoom = Math.max(0.3, Math.min(8, zoom * Math.pow(1.1, -event.getPreciseWheelRotation())));
                repaint();
            }
        };
        addMouseListener(mouse);
        addMouseMotionListener(mouse);
        addMouseWheelListener(mouse);
        addHierarchyListener(event -> {
            if ((event.getChangeFlags() & HierarchyEvent.SHOWING_CHANGED) != 0) {
                animate();
            }
        });
    }

    /** Called when the mouse turned the model. */
    public void onTurned(Runnable listener) {
        turned = listener;
    }

    public void show(TrackDocument newDocument, TrackModel newModel) {
        document = newDocument;
        model = newModel;
        renderer.forget();
        animate();
        repaint();
    }

    private void animate() {
        boolean moves = model != null && model.getPolygons().stream().anyMatch(ModelPreviewPanel::isAnimated);
        if (moves && isShowing()) {
            timer.start();
        } else {
            timer.stop();
        }
    }

    private static boolean isAnimated(TrackModelPolygon face) {
        return face.textureFrames().size() > 1 && face.frameSeconds() > 0;
    }

    /** Degrees; the heading goes round, the height stops overhead and underneath. */
    public void turnTo(double newYaw, double newElevation) {
        yaw = ((newYaw + 180) % 360 + 360) % 360 - 180;
        elevation = Math.max(-90, Math.min(90, newElevation));
        repaint();
    }

    public int yaw() {
        return (int) Math.round(yaw);
    }

    public int elevation() {
        return (int) Math.round(elevation);
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        Graphics2D g = (Graphics2D) graphics;
        BufferedImage picture = null;
        String message = model == null ? "" : model.isMissingPodAsset() ? "The BIN file is missing"
                : model.getPolygons().isEmpty() ? "This model has no shape" : failure;
        if (model != null && message == null) {
            try {
                int scale = Math.max(1, (int) Math.ceil(g.getTransform().getScaleX()));
                RenderFrame frame = renderer.render(document, model, new ModelPreview.View(
                        getWidth(), getHeight(), scale, yaw, elevation, zoom, System.nanoTime() / 1e9), BACKGROUND);
                picture = new BufferedImage(frame.pixelWidth(), frame.pixelHeight(), BufferedImage.TYPE_INT_RGB);
                picture.setRGB(0, 0, frame.pixelWidth(), frame.pixelHeight(), frame.argbPixels(), 0, frame.pixelWidth());
            } catch (RuntimeException | LinkageError e) {
                // Without OpenGL there is no preview; the rest of the window works.
                failure = "No preview: " + e.getMessage();
                message = failure;
            }
        }
        if (picture != null) {
            g.drawImage(picture, 0, 0, getWidth(), getHeight(), null);
            return;
        }
        g.setColor(new Color(BACKGROUND));
        g.fillRect(0, 0, getWidth(), getHeight());
        g.setColor(Color.LIGHT_GRAY);
        g.drawString(message, 10, getHeight() / 2);
    }
}
