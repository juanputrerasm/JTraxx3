package com.mtm2.jtraxx.ui.panel;

import java.awt.Graphics2D;
import java.awt.Image;
import java.awt.Toolkit;
import java.awt.datatransfer.DataFlavor;
import java.awt.datatransfer.Transferable;
import java.awt.datatransfer.UnsupportedFlavorException;
import java.awt.image.BufferedImage;
import java.io.IOException;

/** Pictures on the system's clipboard. */
public final class PictureClipboard {
    private PictureClipboard() {
    }

    public static void put(BufferedImage picture) {
        Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new Content(picture), null);
    }

    /** The picture on the clipboard as it was put there, or null when there is none. */
    public static BufferedImage get() {
        Image image;
        try {
            image = (Image) Toolkit.getDefaultToolkit().getSystemClipboard().getData(DataFlavor.imageFlavor);
        } catch (UnsupportedFlavorException | IOException | IllegalStateException e) {
            return null;
        }
        if (image instanceof BufferedImage picture) {
            return picture;
        }
        if (image == null || image.getWidth(null) < 1 || image.getHeight(null) < 1) {
            return null;
        }
        BufferedImage picture = new BufferedImage(image.getWidth(null), image.getHeight(null), BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = picture.createGraphics();
        graphics.drawImage(image, 0, 0, null);
        graphics.dispose();
        return picture;
    }

    private record Content(BufferedImage picture) implements Transferable {
        @Override
        public DataFlavor[] getTransferDataFlavors() {
            return new DataFlavor[] {DataFlavor.imageFlavor};
        }

        @Override
        public boolean isDataFlavorSupported(DataFlavor flavor) {
            return DataFlavor.imageFlavor.equals(flavor);
        }

        @Override
        public Object getTransferData(DataFlavor flavor) throws UnsupportedFlavorException {
            if (!isDataFlavorSupported(flavor)) {
                throw new UnsupportedFlavorException(flavor);
            }
            return picture;
        }
    }
}
