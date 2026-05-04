package com.mtm2.jtraxx.ui.panel;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import javax.imageio.ImageIO;
import javax.swing.ImageIcon;

public final class UiImageSupport {
    private static final String[] APP_ICON_CANDIDATES = {
        "jtraxx_icon2.png",
        "..\\jtraxx_icon2.png",
        "jtraxx_icon.png",
        "..\\jtraxx_icon.png"
    };

    private UiImageSupport() {
    }

    public static BufferedImage loadAppIcon() {
        for (String candidate : APP_ICON_CANDIDATES) {
            Path path = Path.of(candidate);
            if (Files.isRegularFile(path)) {
                try (InputStream input = Files.newInputStream(path)) {
                    BufferedImage image = ImageIO.read(input);
                    if (image != null) {
                        return image;
                    }
                } catch (IOException ignored) {
                    // Fall through to the next candidate.
                }
            }
        }
        try (InputStream input = UiImageSupport.class.getResourceAsStream("/jtraxx_icon2.png")) {
            BufferedImage image = input != null ? ImageIO.read(input) : null;
            if (image != null) {
                return image;
            }
        } catch (IOException ignored) {
            // Fall through to legacy classpath icon.
        }
        try (InputStream input = UiImageSupport.class.getResourceAsStream("/jtraxx_icon.png")) {
            return input != null ? ImageIO.read(input) : null;
        } catch (IOException ignored) {
            return null;
        }
    }

    public static BufferedImage decodeImage(byte[] data) {
        if (data == null || data.length == 0) {
            return null;
        }
        try (ByteArrayInputStream input = new ByteArrayInputStream(data)) {
            return ImageIO.read(input);
        } catch (IOException ignored) {
            return null;
        }
    }

    public static byte[] encodePng(BufferedImage image) {
        if (image == null) {
            return null;
        }
        try (ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            ImageIO.write(image, "png", output);
            return output.toByteArray();
        } catch (IOException ignored) {
            return null;
        }
    }

    public static BufferedImage fitToCanvas(BufferedImage source, int width, int height, Color background) {
        BufferedImage canvas = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics = canvas.createGraphics();
        try {
            graphics.setColor(background);
            graphics.fillRect(0, 0, width, height);
            if (source != null && source.getWidth() > 0 && source.getHeight() > 0) {
                graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
                graphics.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
                graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                double scale = Math.min(width / (double) source.getWidth(), height / (double) source.getHeight());
                int drawWidth = Math.max(1, (int) Math.round(source.getWidth() * scale));
                int drawHeight = Math.max(1, (int) Math.round(source.getHeight() * scale));
                int x = (width - drawWidth) / 2;
                int y = (height - drawHeight) / 2;
                graphics.drawImage(source, x, y, drawWidth, drawHeight, null);
            }
        } finally {
            graphics.dispose();
        }
        return canvas;
    }

    public static ImageIcon scaledIcon(BufferedImage image, int width, int height) {
        if (image == null) {
            return null;
        }
        return new ImageIcon(fitToCanvas(image, width, height, new Color(0, 0, 0, 0)));
    }
}



