package com.mtm2.jtraxx.ui;

import com.mtm2.jtraxx.render.api.RenderFrame;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.BasicStroke;
import java.awt.Polygon;
import java.awt.image.BufferedImage;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import javax.swing.JPanel;

/**
 * Simple panel that displays the latest software-rendered frame.
 */
final class RenderViewportPanel extends JPanel {
    private BufferedImage image;
    private String emptyMessage = "Open a POD or TXX file to begin.";
    private SelectionOverlay selectionOverlay;
    private DirectionOverlay directionOverlay;
    private CellOverlay cellOverlay;
    private FrameClickListener frameClickListener;
    private FrameHoverListener frameHoverListener;
    private FramePopupListener framePopupListener;
    private boolean selectionOverlayVisible = true;
    private final boolean scaleToFit;

    RenderViewportPanel() {
        this(false);
    }

    RenderViewportPanel(boolean scaleToFit) {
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
                } else if (frameClickListener != null) {
                    frameClickListener.onFrameClick(point.x(), point.y());
                }
            }

            @Override
            public void mouseReleased(MouseEvent event) {
                FramePoint point = panelToFramePoint(event.getX(), event.getY());
                if (point != null && event.isPopupTrigger() && framePopupListener != null) {
                    framePopupListener.onFramePopup(point.x(), point.y(), event.getX(), event.getY());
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
                if (frameClickListener != null) {
                    FramePoint point = panelToFramePoint(event.getX(), event.getY());
                    if (point != null) {
                        frameClickListener.onFrameClick(point.x(), point.y());
                    }
                }
            }
        });
    }

    void setFrame(RenderFrame frame) {
        BufferedImage next = new BufferedImage(frame.width(), frame.height(), BufferedImage.TYPE_INT_ARGB);
        next.setRGB(0, 0, frame.width(), frame.height(), frame.argbPixels(), 0, frame.width());
        image = next;
        repaint();
    }

    void setEmptyMessage(String message) {
        emptyMessage = message;
        repaint();
    }

    void setSelectionOverlay(Integer frameX, Integer frameY, String label) {
        if (frameX == null || frameY == null) {
            selectionOverlay = null;
        } else {
            selectionOverlay = new SelectionOverlay(frameX, frameY, label);
        }
        repaint();
    }

    void setDirectionOverlay(Integer frameX, Integer frameY, Double yawDegrees, Color color) {
        if (frameX == null || frameY == null || yawDegrees == null) {
            directionOverlay = null;
        } else {
            directionOverlay = new DirectionOverlay(frameX, frameY, yawDegrees, color != null ? color : new Color(0, 220, 0));
        }
        repaint();
    }

    void setSelectionOverlayVisible(boolean selectionOverlayVisible) {
        this.selectionOverlayVisible = selectionOverlayVisible;
        repaint();
    }

    void setCellOverlay(int[] redX, int[] redY, int[] purpleX, int[] purpleY) {
        if (redX == null || redY == null || purpleX == null || purpleY == null) {
            cellOverlay = null;
        } else {
            cellOverlay = new CellOverlay(redX.clone(), redY.clone(), purpleX.clone(), purpleY.clone());
        }
        repaint();
    }

    void setFrameClickListener(FrameClickListener frameClickListener) {
        this.frameClickListener = frameClickListener;
    }

    void setFrameHoverListener(FrameHoverListener frameHoverListener) {
        this.frameHoverListener = frameHoverListener;
    }

    void setFramePopupListener(FramePopupListener framePopupListener) {
        this.framePopupListener = framePopupListener;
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
        paintSelectionOverlay(g2, drawX, drawY, drawWidth, drawHeight);
        paintDirectionOverlay(g2, drawX, drawY, drawWidth, drawHeight);
        g2.dispose();
    }

    private void paintCellOverlay(Graphics2D g2, int drawX, int drawY, int drawWidth, int drawHeight) {
        if (cellOverlay == null || image == null) {
            return;
        }
        g2.setStroke(new BasicStroke(1.5f));
        paintFramePolygon(g2, cellOverlay.redX(), cellOverlay.redY(), new Color(255, 0, 0), drawX, drawY, drawWidth, drawHeight);
        paintFramePolygon(g2, cellOverlay.purpleX(), cellOverlay.purpleY(), new Color(210, 0, 220), drawX, drawY, drawWidth, drawHeight);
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
        g2.setColor(new Color(255, 232, 64));
        g2.setStroke(new BasicStroke(2.0f));
        g2.drawOval(screenX - 6, screenY - 6, 12, 12);
        g2.drawLine(screenX - 10, screenY, screenX - 3, screenY);
        g2.drawLine(screenX + 3, screenY, screenX + 10, screenY);
        g2.drawLine(screenX, screenY - 10, screenX, screenY - 3);
        g2.drawLine(screenX, screenY + 3, screenX, screenY + 10);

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

    @FunctionalInterface
    interface FrameClickListener {
        void onFrameClick(int frameX, int frameY);
    }

    @FunctionalInterface
    interface FrameHoverListener {
        void onFrameHover(int frameX, int frameY);
    }

    @FunctionalInterface
    interface FramePopupListener {
        void onFramePopup(int frameX, int frameY, int panelX, int panelY);
    }

    private record FramePoint(int x, int y) {
    }
}
