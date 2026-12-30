package com.mtm2.jtraxx.ui.panel;

import com.mtm2.jtraxx.domain.track.TrackDocument;
import com.mtm2.jtraxx.domain.track.TrackTexture;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferByte;
import java.awt.image.IndexColorModel;
import java.awt.image.Raster;
import java.util.Map;
import java.util.WeakHashMap;

/** Textures as pictures for lists, remembered until the texture or the palette changes. */
public final class TexturePictures {
    private record Entry(byte[] pixels, byte[] palette, BufferedImage picture) {
    }

    private final Map<TrackTexture, Entry> known = new WeakHashMap<>();

    /** The picture in the colours of the track, or null when the texture has none. */
    public BufferedImage of(TrackDocument document, TrackTexture texture) {
        byte[] pixels = texture.getData();
        byte[] palette = document.getPalette().getActData();
        if (pixels == null || texture.getWidth() < 1 || texture.getHeight() < 1
                || pixels.length < texture.getWidth() * texture.getHeight()) {
            return null;
        }
        Entry entry = known.get(texture);
        if (entry == null || entry.pixels != pixels || entry.palette != palette) {
            entry = new Entry(pixels, palette, picture(pixels, texture.getWidth(), texture.getHeight(), palette));
            known.put(texture, entry);
        }
        return entry.picture;
    }

    /** The picture of a texture's file when that is known, else as the track shows it. */
    public static BufferedImage original(TrackDocument document, TrackTexture texture) {
        return texture.getSource() == null
                ? new TexturePictures().of(document, texture)
                : picture(texture.getSource().pixels(), texture.getWidth(), texture.getHeight(), texture.getSource().palette());
    }

    /** An 8-bit picture that shares the pixels. Without a palette it is grey. */
    public static BufferedImage picture(byte[] pixels, int width, int height, byte[] palette) {
        byte[] grey = new byte[768];
        for (int i = 0; i < grey.length; i++) {
            grey[i] = (byte) (i / 3);
        }
        IndexColorModel colours =
                new IndexColorModel(8, 256, palette != null && palette.length >= 768 ? palette : grey, 0, false);
        return new BufferedImage(colours, Raster.createInterleavedRaster(
                new DataBufferByte(pixels, width * height), width, height, width, 1, new int[] {0}, null), false, null);
    }

    /** The pixels of an 8-bit picture, row by row. */
    public static byte[] pixels(BufferedImage indexed) {
        int[] samples = indexed.getRaster().getSamples(0, 0, indexed.getWidth(), indexed.getHeight(), 0, (int[]) null);
        byte[] pixels = new byte[samples.length];
        for (int i = 0; i < pixels.length; i++) {
            pixels[i] = (byte) samples[i];
        }
        return pixels;
    }

    /** The colours of an 8-bit picture as an {@code .ACT}. */
    public static byte[] palette(BufferedImage indexed) {
        IndexColorModel colours = (IndexColorModel) indexed.getColorModel();
        byte[] act = new byte[768];
        for (int i = 0; i < colours.getMapSize(); i++) {
            act[3 * i] = (byte) colours.getRed(i);
            act[3 * i + 1] = (byte) colours.getGreen(i);
            act[3 * i + 2] = (byte) colours.getBlue(i);
        }
        return act;
    }
}
