package com.mtm2.jtraxx.ui.viewport;

import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.awt.print.PageFormat;
import java.awt.print.Printable;
import java.awt.print.PrinterJob;

/** Prints one picture, as large as the page allows. */
public record PicturePrinter(BufferedImage picture) implements Printable {
    public static PageFormat landscape(PrinterJob job) {
        PageFormat page = job.defaultPage();
        page.setOrientation(PageFormat.LANDSCAPE);
        return page;
    }

    @Override
    public int print(Graphics graphics, PageFormat page, int index) {
        if (index > 0) {
            return NO_SUCH_PAGE;
        }
        double scale = Math.min(page.getImageableWidth() / picture.getWidth(),
                page.getImageableHeight() / picture.getHeight());
        Graphics2D g = (Graphics2D) graphics.create();
        g.translate(page.getImageableX(), page.getImageableY());
        g.scale(scale, scale);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.drawImage(picture, 0, 0, null);
        g.dispose();
        return PAGE_EXISTS;
    }
}
