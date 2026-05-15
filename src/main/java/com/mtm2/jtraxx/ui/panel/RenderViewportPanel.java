package com.mtm2.jtraxx.ui.panel;

import com.mtm2.jtraxx.render.api.RenderFrame;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.BasicStroke;
import java.awt.Polygon;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.Font;
import javax.swing.JPanel;

/**
 * Simple panel that displays the latest software-rendered frame.
 */
public final class RenderViewportPanel extends JPanel {
    private BufferedImage image;
    private String emptyMessage = "Open a POD, TXX, or SIT file to begin.";
    private SelectionOverlay selectionOverlay;
    private DirectionOverlay directionOverlay;
    private CellOverlay cellOverlay;
    private CourseEditOverlay courseEditOverlay;
    private TerrainEditOverlay terrainEditOverlay;
    private FrameClickListener frameClickListener;
    private FrameClickListener frameDoubleClickListener;
    private FrameHoverListener frameHoverListener;
    private FramePopupListener framePopupListener;
    private FrameDragListener frameDragListener;
    private boolean frameDragActive;
    private boolean selectionOverlayVisible = true;
    private final boolean scaleToFit;

    public RenderViewportPanel() {
        this(false);
    }

    public RenderViewportPanel(boolean scaleToFit) {
        this.scaleToFit = scaleToFit;
        setBackground(Color.BLACK);
        if (scaleToFit) {
            setPreferredSize(new Dimension(180, 180));
        } else {
            setPreferredSize(new Dimension(800, 560));
            setMinimumSize(new Dimension(320, 240));
        }
        setFocusable(true);
        setRequestFocusEnabled(true);
        addMouseListener(new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent event) {
                requestFocusInWindow();
                FramePoint point = panelToFramePoint(event.getX(), event.getY());
                if (point == null) {
                    return;
                }
                if (event.isPopupTrigger() && framePopupListener != null) {
                    framePopupListener.onFramePopup(point.x(), point.y(), event.getX(), event.getY());
                } else if (frameDragListener != null && frameDragListener.onFrameDragStart(point.x(), point.y())) {
                    frameDragActive = true;
                } else if (frameClickListener != null) {
                    frameClickListener.onFrameClick(point.x(), point.y());
                }
            }

            @Override
            public void mouseReleased(MouseEvent event) {
                FramePoint point = panelToFramePoint(event.getX(), event.getY());
                if (frameDragActive && frameDragListener != null) {
                    if (point != null) {
                        frameDragListener.onFrameDragEnd(point.x(), point.y());
                    }
                    frameDragActive = false;
                }
                if (point != null && event.isPopupTrigger() && framePopupListener != null) {
                    framePopupListener.onFramePopup(point.x(), point.y(), event.getX(), event.getY());
                }
            }

            @Override
            public void mouseClicked(MouseEvent event) {
                if (event.getClickCount() != 2 || frameDoubleClickListener == null) {
                    return;
                }
                FramePoint point = panelToFramePoint(event.getX(), event.getY());
                if (point != null) {
                    frameDoubleClickListener.onFrameClick(point.x(), point.y());
                }
            }
        });
        addMouseMotionListener(new MouseAdapter() {
            @Override
            public void mouseMoved(MouseEvent event) {
                if (frameHoverListener != null) {
                    FramePoint point = panelToFramePoint(event.getX(), event.getY());
                    if (point != null) {
                        frameHoverListener.onFrameHover(point.x(), point.y());
                    } else {
                        frameHoverListener.onFrameHover(-1, -1);
                    }
                }
            }

            @Override
            public void mouseDragged(MouseEvent event) {
                FramePoint point = panelToFramePoint(event.getX(), event.getY());
                if (point != null && frameDragActive && frameDragListener != null) {
                    frameDragListener.onFrameDrag(point.x(), point.y());
                } else if (point != null && frameClickListener != null) {
                        frameClickListener.onFrameClick(point.x(), point.y());
                }
            }
        });
    }

    public void setFrame(RenderFrame frame) {
        if (image == null || image.getWidth() != frame.width() || image.getHeight() != frame.height()) {
            image = new BufferedImage(frame.width(), frame.height(), BufferedImage.TYPE_INT_ARGB);
        }
        int[] target = ((DataBufferInt) image.getRaster().getDataBuffer()).getData();
        System.arraycopy(frame.argbPixels(), 0, target, 0, Math.min(target.length, frame.argbPixels().length));
        repaint();
    }

    public void setEmptyMessage(String message) {
        emptyMessage = message;
        repaint();
    }

    public void setSelectionOverlay(Integer frameX, Integer frameY, String label) {
        if (frameX == null || frameY == null) {
            selectionOverlay = null;
        } else {
            selectionOverlay = new SelectionOverlay(frameX, frameY, label);
        }
        repaint();
    }

    public void setDirectionOverlay(Integer frameX, Integer frameY, Double yawDegrees, Color color) {
        if (frameX == null || frameY == null || yawDegrees == null) {
            directionOverlay = null;
        } else {
            directionOverlay = new DirectionOverlay(frameX, frameY, yawDegrees, color != null ? color : new Color(0, 220, 0));
        }
        repaint();
    }

    public void setSelectionOverlayVisible(boolean selectionOverlayVisible) {
        this.selectionOverlayVisible = selectionOverlayVisible;
        repaint();
    }

    public void setCellOverlay(int[] redX, int[] redY, int[] purpleX, int[] purpleY) {
        if (redX == null || redY == null || purpleX == null || purpleY == null) {
            cellOverlay = null;
        } else {
            cellOverlay = new CellOverlay(redX.clone(), redY.clone(), purpleX.clone(), purpleY.clone());
        }
        repaint();
    }

    public void setCourseEditOverlay(
            Integer startX,
            Integer startY,
            Integer endX,
            Integer endY,
            String label,
            CourseEditHandle activeHandle) {
        if (startX == null || startY == null || endX == null || endY == null || label == null) {
            courseEditOverlay = null;
        } else {
            courseEditOverlay = new CourseEditOverlay(startX, startY, endX, endY, label, activeHandle);
        }
        repaint();
    }

    public void setTerrainEditOverlay(
            int[] lineX1,
            int[] lineY1,
            int[] lineX2,
            int[] lineY2,
            int[] labelX,
            int[] labelY,
            String[] labelText,
            Color[] labelColor) {
        if (lineX1 == null || lineY1 == null || lineX2 == null || lineY2 == null) {
            terrainEditOverlay = null;
        } else {
            terrainEditOverlay = new TerrainEditOverlay(
                    lineX1.clone(),
                    lineY1.clone(),
                    lineX2.clone(),
                    lineY2.clone(),
                    labelX != null ? labelX.clone() : new int[0],
                    labelY != null ? labelY.clone() : new int[0],
                    labelText != null ? labelText.clone() : new String[0],
                    labelColor != null ? labelColor.clone() : new Color[0]);
        }
        repaint();
    }

    public void setFrameClickListener(FrameClickListener frameClickListener) {
        this.frameClickListener = frameClickListener;
    }

    public void setFrameDoubleClickListener(FrameClickListener frameDoubleClickListener) {
        this.frameDoubleClickListener = frameDoubleClickListener;
    }

    public void setFrameHoverListener(FrameHoverListener frameHoverListener) {
        this.frameHoverListener = frameHoverListener;
    }

    public void setFramePopupListener(FramePopupListener framePopupListener) {
        this.framePopupListener = framePopupListener;
    }

    public void setFrameDragListener(FrameDragListener frameDragListener) {
        this.frameDragListener = frameDragListener;
    }

    private FramePoint panelToFramePoint(int panelX, int panelY) {
        if (image == null) {
            return null;
        }
        int panelWidth = Math.max(1, getWidth());
        int panelHeight = Math.max(1, getHeight());
        float scale = Math.min(panelWidth / (float) image.getWidth(), panelHeight / (float) image.getHeight());
        int drawWidth = Math.round(image.getWidth() * scale);
        int drawHeight = Math.round(image.getHeight() * scale);
        int drawX = (panelWidth - drawWidth) / 2;
        int drawY = (panelHeight - drawHeight) / 2;
        if (panelX < drawX || panelX > drawX + drawWidth || panelY < drawY || panelY > drawY + drawHeight) {
            return null;
        }
        int frameX = Math.max(0, Math.min(image.getWidth() - 1, Math.round(((panelX - drawX) / (float) Math.max(1, drawWidth)) * image.getWidth())));
        int frameY = Math.max(0, Math.min(image.getHeight() - 1, Math.round(((panelY - drawY) / (float) Math.max(1, drawHeight)) * image.getHeight())));
        return new FramePoint(frameX, frameY);
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);
        Graphics2D g2 = (Graphics2D) graphics.create();
        Object interpolation = scaleToFit
                ? RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR
                : RenderingHints.VALUE_INTERPOLATION_BILINEAR;
        g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, interpolation);
        if (image == null) {
            g2.setColor(new Color(210, 210, 210));
            g2.drawString(emptyMessage, 16, 24);
            g2.dispose();
            return;
        }

        int panelWidth = Math.max(1, getWidth());
        int panelHeight = Math.max(1, getHeight());
        float scale = Math.min(panelWidth / (float) image.getWidth(), panelHeight / (float) image.getHeight());
        int drawWidth = Math.round(image.getWidth() * scale);
        int drawHeight = Math.round(image.getHeight() * scale);
        int drawX = (panelWidth - drawWidth) / 2;
        int drawY = (panelHeight - drawHeight) / 2;
        g2.drawImage(image, drawX, drawY, drawWidth, drawHeight, null);
        paintCellOverlay(g2, drawX, drawY, drawWidth, drawHeight);
        paintTerrainEditOverlay(g2, drawX, drawY, drawWidth, drawHeight);
        paintCourseEditOverlay(g2, drawX, drawY, drawWidth, drawHeight);
        paintSelectionOverlay(g2, drawX, drawY, drawWidth, drawHeight);
        paintDirectionOverlay(g2, drawX, drawY, drawWidth, drawHeight);
        g2.dispose();
    }

    private void paintTerrainEditOverlay(Graphics2D g2, int drawX, int drawY, int drawWidth, int drawHeight) {
        if (terrainEditOverlay == null || image == null) {
            return;
        }
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setStroke(new BasicStroke(1.1f));
        g2.setColor(Color.YELLOW);
        int lineCount = Math.min(
                Math.min(terrainEditOverlay.lineX1().length, terrainEditOverlay.lineY1().length),
                Math.min(terrainEditOverlay.lineX2().length, terrainEditOverlay.lineY2().length));
        for (int i = 0; i < lineCount; i++) {
            int x1 = frameToPanelX(terrainEditOverlay.lineX1()[i], drawX, drawWidth);
            int y1 = frameToPanelY(terrainEditOverlay.lineY1()[i], drawY, drawHeight);
            int x2 = frameToPanelX(terrainEditOverlay.lineX2()[i], drawX, drawWidth);
            int y2 = frameToPanelY(terrainEditOverlay.lineY2()[i], drawY, drawHeight);
            g2.drawLine(x1, y1, x2, y2);
        }
        int labelCount = Math.min(
                Math.min(terrainEditOverlay.labelX().length, terrainEditOverlay.labelY().length),
                terrainEditOverlay.labelText().length);
        for (int i = 0; i < labelCount; i++) {
            String text = terrainEditOverlay.labelText()[i];
            if (text == null || text.isBlank()) {
                continue;
            }
            int x = frameToPanelX(terrainEditOverlay.labelX()[i], drawX, drawWidth);
            int y = frameToPanelY(terrainEditOverlay.labelY()[i], drawY, drawHeight);
            Color color = i < terrainEditOverlay.labelColor().length && terrainEditOverlay.labelColor()[i] != null
                    ? terrainEditOverlay.labelColor()[i]
                    : Color.WHITE;
            g2.setColor(new Color(0, 0, 0, 150));
            int textWidth = g2.getFontMetrics().stringWidth(text);
            g2.fillRect(x - 2, y - 12, textWidth + 4, 15);
            g2.setColor(color);
            g2.drawString(text, x, y);
        }
    }

    private int frameToPanelX(int frameX, int drawX, int drawWidth) {
        return drawX + Math.round((frameX / (float) image.getWidth()) * drawWidth);
    }

    private int frameToPanelY(int frameY, int drawY, int drawHeight) {
        return drawY + Math.round((frameY / (float) image.getHeight()) * drawHeight);
    }

    private void paintCourseEditOverlay(Graphics2D g2, int drawX, int drawY, int drawWidth, int drawHeight) {
        if (courseEditOverlay == null || image == null) {
            return;
        }
        int x1 = drawX + Math.round((courseEditOverlay.startX() / (float) image.getWidth()) * drawWidth);
        int y1 = drawY + Math.round((courseEditOverlay.startY() / (float) image.getHeight()) * drawHeight);
        int x2 = drawX + Math.round((courseEditOverlay.endX() / (float) image.getWidth()) * drawWidth);
        int y2 = drawY + Math.round((courseEditOverlay.endY() / (float) image.getHeight()) * drawHeight);
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setStroke(new BasicStroke(1.2f));
        g2.setColor(Color.RED);
        g2.drawLine(x1, y1, x2, y2);
        paintCourseHandle(g2, x1, y1, courseEditOverlay.label(), courseEditOverlay.activeHandle() == CourseEditHandle.START);
        paintCourseHandle(g2, x2, y2, courseEditOverlay.label(), courseEditOverlay.activeHandle() == CourseEditHandle.END);
    }

    private void paintCourseHandle(Graphics2D g2, int x, int y, String label, boolean active) {
        Color fill = active ? Color.RED : new Color(0, 0, 0, 190);
        Color text = active ? new Color(0, 255, 0) : Color.WHITE;
        if (active && courseEditOverlay.activeHandle() == CourseEditHandle.START) {
            fill = new Color(0, 230, 0);
            text = Color.RED;
        }
        int radius = active ? 8 : 6;
        g2.setColor(fill);
        g2.fillOval(x - radius, y - radius, radius * 2, radius * 2);
        g2.setColor(Color.BLACK);
        g2.drawOval(x - radius, y - radius, radius * 2, radius * 2);
        Font oldFont = g2.getFont();
        if (active) {
            g2.setFont(oldFont.deriveFont(Font.BOLD));
        }
        int textWidth = g2.getFontMetrics().stringWidth(label);
        int textHeight = g2.getFontMetrics().getAscent();
        g2.setColor(text);
        g2.drawString(label, x - textWidth / 2, y + textHeight / 2 - 2);
        g2.setFont(oldFont);
    }

    private void paintCellOverlay(Graphics2D g2, int drawX, int drawY, int drawWidth, int drawHeight) {
        if (cellOverlay == null || image == null) {
            return;
        }
        // Draw flat brush footprint first, then terrain-conforming outline on top (Traxx-style red hover).
        g2.setStroke(new BasicStroke(1.5f));
        paintFramePolygon(g2, cellOverlay.purpleX(), cellOverlay.purpleY(), new Color(210, 0, 220), drawX, drawY, drawWidth, drawHeight);
        g2.setStroke(new BasicStroke(2.5f));
        paintFramePolygon(g2, cellOverlay.redX(), cellOverlay.redY(), new Color(255, 0, 0), drawX, drawY, drawWidth, drawHeight);
    }

    private void paintFramePolygon(
            Graphics2D g2,
            int[] frameX,
            int[] frameY,
            Color color,
            int drawX,
            int drawY,
            int drawWidth,
            int drawHeight) {
        if (frameX.length < 4 || frameY.length < 4) {
            return;
        }
        Polygon polygon = new Polygon();
        for (int i = 0; i < Math.min(frameX.length, frameY.length); i++) {
            int x = drawX + Math.round((frameX[i] / (float) image.getWidth()) * drawWidth);
            int y = drawY + Math.round((frameY[i] / (float) image.getHeight()) * drawHeight);
            polygon.addPoint(x, y);
        }
        g2.setColor(color);
        g2.drawPolygon(polygon);
    }

    private void paintSelectionOverlay(Graphics2D g2, int drawX, int drawY, int drawWidth, int drawHeight) {
        if (!selectionOverlayVisible || selectionOverlay == null || image == null) {
            return;
        }

        int screenX = drawX + Math.round((selectionOverlay.frameX() / (float) image.getWidth()) * drawWidth);
        int screenY = drawY + Math.round((selectionOverlay.frameY() / (float) image.getHeight()) * drawHeight);
        if (screenX < drawX || screenX > drawX + drawWidth || screenY < drawY || screenY > drawY + drawHeight) {
            return;
        }

        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

        if (selectionOverlay.label() != null && !selectionOverlay.label().isBlank()) {
            String label = selectionOverlay.label();
            int textWidth = g2.getFontMetrics().stringWidth(label);
            int textX = Math.max(8, Math.min(screenX + 14, getWidth() - textWidth - 8));
            int textY = Math.max(18, screenY - 14);
            g2.setColor(new Color(0, 0, 0, 170));
            g2.fillRoundRect(textX - 4, textY - 12, textWidth + 8, 18, 8, 8);
            g2.setColor(new Color(255, 232, 64));
            g2.drawString(label, textX, textY);
        }
    }

    private void paintDirectionOverlay(Graphics2D g2, int drawX, int drawY, int drawWidth, int drawHeight) {
        if (directionOverlay == null || image == null) {
            return;
        }

        int centerX = drawX + Math.round((directionOverlay.frameX() / (float) image.getWidth()) * drawWidth);
        int centerY = drawY + Math.round((directionOverlay.frameY() / (float) image.getHeight()) * drawHeight);
        double angle = Math.toRadians(directionOverlay.yawDegrees());
        int size = 8;

        Polygon triangle = new Polygon();
        triangle.addPoint(
                centerX + (int) Math.round(Math.sin(angle) * size * 1.4),
                centerY - (int) Math.round(Math.cos(angle) * size * 1.4));
        triangle.addPoint(
                centerX + (int) Math.round(Math.sin(angle + 2.5) * size),
                centerY - (int) Math.round(Math.cos(angle + 2.5) * size));
        triangle.addPoint(
                centerX + (int) Math.round(Math.sin(angle - 2.5) * size),
                centerY - (int) Math.round(Math.cos(angle - 2.5) * size));

        g2.setColor(new Color(0, 0, 0, 180));
        g2.fillOval(centerX - 2, centerY - 2, 4, 4);
        g2.setColor(directionOverlay.color());
        g2.fillPolygon(triangle);
        g2.setColor(Color.BLACK);
        g2.drawPolygon(triangle);
    }

    private record SelectionOverlay(int frameX, int frameY, String label) {
    }

    private record DirectionOverlay(int frameX, int frameY, double yawDegrees, Color color) {
    }

    private record CellOverlay(int[] redX, int[] redY, int[] purpleX, int[] purpleY) {
    }

    private record TerrainEditOverlay(
            int[] lineX1,
            int[] lineY1,
            int[] lineX2,
            int[] lineY2,
            int[] labelX,
            int[] labelY,
            String[] labelText,
            Color[] labelColor) {
    }

    public enum CourseEditHandle {
        START,
        END
    }

    private record CourseEditOverlay(
            int startX,
            int startY,
            int endX,
            int endY,
            String label,
            CourseEditHandle activeHandle) {
    }

    @FunctionalInterface
    public interface FrameClickListener {
        void onFrameClick(int frameX, int frameY);
    }

    @FunctionalInterface
    public interface FrameHoverListener {
        void onFrameHover(int frameX, int frameY);
    }

    @FunctionalInterface
    public interface FramePopupListener {
        void onFramePopup(int frameX, int frameY, int panelX, int panelY);
    }

    public interface FrameDragListener {
        boolean onFrameDragStart(int frameX, int frameY);

        void onFrameDrag(int frameX, int frameY);

        void onFrameDragEnd(int frameX, int frameY);
    }

    private record FramePoint(int x, int y) {
    }
}



