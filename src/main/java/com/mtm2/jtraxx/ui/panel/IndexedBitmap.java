package com.mtm2.jtraxx.ui.panel;

import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.awt.image.IndexColorModel;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import javax.imageio.ImageIO;

/** The kind of {@code .BMP} the games show in their menus: 256 colours, not compressed. */
public final class IndexedBitmap {
    private IndexedBitmap() {
    }

    /** True for a file the games can show as it is. */
    public static boolean isUsable(byte[] file) {
        return file.length > 54 && file[0] == 'B' && file[1] == 'M'
                && (file[28] & 255) == 8 && file[29] == 0
                && file[30] == 0 && file[31] == 0 && file[32] == 0 && file[33] == 0;
    }

    /** Makes a bitmap of a given size from any picture, with the 256 colours that suit it. */
    public static byte[] from(BufferedImage picture, int width, int height) {
        try {
            ByteArrayOutputStream file = new ByteArrayOutputStream();
            ImageIO.write(indexed(scaled(picture, width, height)), "bmp", file);
            return file.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** The picture in 256 colours, one byte a pixel. One that is so already keeps its colours and their order. */
    public static BufferedImage indexed(BufferedImage picture) {
        if (picture.getType() == BufferedImage.TYPE_BYTE_INDEXED
                && picture.getColorModel().getPixelSize() == 8) {
            return picture;
        }
        int width = picture.getWidth();
        int height = picture.getHeight();
        int[] pixels = picture.getRGB(0, 0, width, height, null, 0, width);
        int[] colours = colours(pixels);
        byte[][] channels = new byte[3][256];
        for (int i = 0; i < colours.length; i++) {
            channels[0][i] = (byte) (colours[i] >> 16);
            channels[1][i] = (byte) (colours[i] >> 8);
            channels[2][i] = (byte) colours[i];
        }
        BufferedImage indexed = new BufferedImage(width, height, BufferedImage.TYPE_BYTE_INDEXED,
                new IndexColorModel(8, 256, channels[0], channels[1], channels[2]));
        for (int i = 0; i < pixels.length; i++) {
            indexed.getRaster().setSample(i % width, i / width, 0, nearest(colours, pixels[i]));
        }
        return indexed;
    }

    /** Halves the picture until the last step, so that no pixel is skipped. */
    private static BufferedImage scaled(BufferedImage picture, int width, int height) {
        BufferedImage now = picture;
        while (true) {
            int nextWidth = Math.max(width, now.getWidth() / 2);
            int nextHeight = Math.max(height, now.getHeight() / 2);
            BufferedImage next = new BufferedImage(nextWidth, nextHeight, BufferedImage.TYPE_INT_RGB);
            Graphics2D graphics = next.createGraphics();
            graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            graphics.drawImage(now, 0, 0, nextWidth, nextHeight, null);
            graphics.dispose();
            now = next;
            if (nextWidth == width && nextHeight == height) {
                return now;
            }
        }
    }

    /** Splits the colours in two at the middle of their widest channel, until there are 256 groups. */
    private static int[] colours(int[] pixels) {
        List<int[]> groups = new ArrayList<>();
        groups.add(pixels.clone());
        while (groups.size() < 256) {
            int[] widest = groups.stream().max(Comparator.comparingInt(group -> widest(group)[1])).orElseThrow();
            int[] channel = widest(widest);
            if (channel[1] == 0) {
                break;
            }
            int shift = channel[0];
            int[] sorted = Arrays.stream(widest).boxed()
                    .sorted(Comparator.comparingInt(pixel -> pixel >> shift & 255)).mapToInt(Integer::intValue).toArray();
            int middle = sorted.length / 2;
            // Equal values stay together.
            while (middle > 1 && (sorted[middle] >> shift & 255) == (sorted[middle - 1] >> shift & 255)) {
                middle--;
            }
            while (middle < sorted.length - 1 && (sorted[middle] >> shift & 255) == (sorted[middle - 1] >> shift & 255)) {
                middle++;
            }
            groups.remove(widest);
            groups.add(Arrays.copyOfRange(sorted, 0, middle));
            groups.add(Arrays.copyOfRange(sorted, middle, sorted.length));
        }
        return groups.stream().mapToInt(IndexedBitmap::mean).toArray();
    }

    /** The bit where the channel with the widest range starts, and that range. */
    private static int[] widest(int[] group) {
        int[] best = {0, -1};
        for (int shift = 0; shift <= 16; shift += 8) {
            int least = 255;
            int most = 0;
            for (int pixel : group) {
                int value = pixel >> shift & 255;
                least = Math.min(least, value);
                most = Math.max(most, value);
            }
            if (most - least > best[1]) {
                best = new int[] {shift, most - least};
            }
        }
        return best;
    }

    private static int mean(int[] group) {
        long red = 0;
        long green = 0;
        long blue = 0;
        for (int pixel : group) {
            red += pixel >> 16 & 255;
            green += pixel >> 8 & 255;
            blue += pixel & 255;
        }
        int size = group.length;
        return (int) (red / size) << 16 | (int) (green / size) << 8 | (int) (blue / size);
    }

    private static int nearest(int[] colours, int pixel) {
        int best = 0;
        int least = Integer.MAX_VALUE;
        for (int i = 0; i < colours.length && least > 0; i++) {
            int red = (colours[i] >> 16 & 255) - (pixel >> 16 & 255);
            int green = (colours[i] >> 8 & 255) - (pixel >> 8 & 255);
            int blue = (colours[i] & 255) - (pixel & 255);
            int distance = red * red + green * green + blue * blue;
            if (distance < least) {
                least = distance;
                best = i;
            }
        }
        return best;
    }
}
