package com.mtm2.jtraxx.ui.viewport;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.awt.print.PageFormat;
import java.awt.print.Paper;
import java.awt.print.Printable;
import org.junit.jupiter.api.Test;

class PicturePrinterTest {
    @Test
    void thePictureFillsThePageInItsOwnShape() {
        BufferedImage picture = new BufferedImage(200, 50, BufferedImage.TYPE_INT_RGB);
        for (int i = 0; i < 200 * 50; i++) {
            picture.setRGB(i % 200, i / 200, 0xFF0000);
        }
        Paper paper = new Paper();
        paper.setSize(120, 220);
        paper.setImageableArea(10, 10, 100, 200);
        PageFormat page = new PageFormat();
        page.setPaper(paper);
        page.setOrientation(PageFormat.PORTRAIT);
        BufferedImage printed = new BufferedImage(120, 220, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = printed.createGraphics();
        PicturePrinter printer = new PicturePrinter(picture);
        assertEquals(Printable.PAGE_EXISTS, printer.print(g, page, 0));
        assertEquals(Printable.NO_SUCH_PAGE, printer.print(g, page, 1));
        // 100 x 25 from the corner of the printable area.
        assertEquals(0xFFFF0000, printed.getRGB(12, 12));
        assertEquals(0xFFFF0000, printed.getRGB(107, 32));
        assertEquals(0xFF000000, printed.getRGB(60, 38));
        assertEquals(0xFF000000, printed.getRGB(5, 20));
    }
}
