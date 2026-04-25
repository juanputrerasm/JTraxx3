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
        paintSelectionOverlay(g2, drawX, drawY, drawWidth, drawHeight);
        paintDirectionOverlay(g2, drawX, drawY, drawWidth, drawHeight);
        g2.dispose();
    }

    private void paintSelectionOverlay(Graphics2D g2, int drawX, int drawY, int drawWidth, int drawHeight) {
        if (selectionOverlay == null || image == null) {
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
        g2.drawOval(screenX - 10, screenY - 10, 20, 20);
        g2.drawLine(screenX - 16, screenY, screenX - 4, screenY);
        g2.drawLine(screenX + 4, screenY, screenX + 16, screenY);
        g2.drawLine(screenX, screenY - 16, screenX, screenY - 4);
        g2.drawLine(screenX, screenY + 4, screenX, screenY + 16);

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
}
