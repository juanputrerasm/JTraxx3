package com.mtm2.jtraxx.ui.dialog;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Frame;
import java.awt.Graphics;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.nio.charset.StandardCharsets;
import javax.swing.BorderFactory;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.WindowConstants;

/**
 * Displays the 18 built-in MTM2 stock track icons in a 3-column × 6-row grid.
 * Returns the selected icon name and encodes the result into a 32-byte block
 * matching the C++ CStockIconDlg / TraxxComponentsDlg large_bmp format.
 */
public final class StockIconPickerDialog extends JDialog {
    static final String[][] NAMES = {
        {"TNCIRCIT", "TN-FM29",  "TNNONE"},
        {"TNRALLY",  "TN-GRAVE", "TN-SWNDR"},
        {"TN-98",    "TN-HIGHT", "TN-THORN"},
        {"TN-BNECK", "TN-JUNK",  "TN-TORT"},
        {"TNDRAG",   "TNKING",   "TN-TWED"},
        {"TN-EXCAV", "TN-NEW",   "TN-VOODO"}
    };
    private static final int COLS = 3;
    private static final int ROWS = 6;
    private static final int CELL_W = 90;
    private static final int CELL_H = 36;

    private int selX = -1;
    private int selY = -1;

    public StockIconPickerDialog(Frame owner) {
        super(owner, "Select Stock Icon", true);
        setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
        buildUi();
        pack();
        setResizable(false);
        setLocationRelativeTo(owner);
    }

    /** Returns the selected 32-byte large_bmp block, or {@code null} if cancelled. */
    public byte[] selectedLargeBitmap() {
        if (selX < 0 || selY < 0) {
            return null;
        }
        byte[] data = new byte[32];
        String name = NAMES[selY][selX] + ".BMP";
        byte[] nameBytes = name.getBytes(StandardCharsets.US_ASCII);
        System.arraycopy(nameBytes, 0, data, 0, Math.min(nameBytes.length, 29));
        data[30] = (byte) selX;
        data[31] = (byte) selY;
        return data;
    }

    /** Returns the icon filename (e.g. {@code "TNCIRCIT.BMP"}), or {@code null} if cancelled. */
    public String selectedIconName() {
        return selX >= 0 && selY >= 0 ? NAMES[selY][selX] + ".BMP" : null;
    }

    /**
     * Decodes a 32-byte large_bmp block into the icon name, or returns an empty string
     * when the block is null, too short, or not a stock icon reference.
     */
    public static String decodeIconName(byte[] largeBitmap) {
        if (largeBitmap == null || largeBitmap.length < 32) {
            return "";
        }
        int cx = largeBitmap[30] & 0xFF;
        int cy = largeBitmap[31] & 0xFF;
        if (cx >= COLS || cy >= ROWS) {
            return "";
        }
        return NAMES[cy][cx] + ".BMP";
    }

    public static boolean isStockIconBlock(byte[] largeBitmap) {
        return !decodeIconName(largeBitmap).isEmpty();
    }

    private void buildUi() {
        JLabel hint = new JLabel("Click an icon to select it");
        hint.setBorder(BorderFactory.createEmptyBorder(6, 8, 4, 8));

        IconGridPanel grid = new IconGridPanel();
        grid.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                int cx = e.getX() / CELL_W;
                int cy = e.getY() / CELL_H;
                if (cx >= 0 && cx < COLS && cy >= 0 && cy < ROWS) {
                    selX = cx;
                    selY = cy;
                    dispose();
                }
            }
        });

        JPanel content = new JPanel();
        content.setLayout(new java.awt.BorderLayout());
        content.add(hint, java.awt.BorderLayout.NORTH);
        content.add(grid, java.awt.BorderLayout.CENTER);
        setContentPane(content);
    }

    private static final class IconGridPanel extends JPanel {
        private static final Color BORDER_COLOR = Color.GRAY;
        private static final Color BG = new Color(0xF4, 0xF4, 0xF4);
        private static final Color HOVER_BG = new Color(0xCC, 0xE4, 0xFF);

        private int hoverX = -1;
        private int hoverY = -1;

        IconGridPanel() {
            setPreferredSize(new Dimension(COLS * CELL_W, ROWS * CELL_H));
            setFont(new Font(Font.MONOSPACED, Font.PLAIN, 11));
            addMouseMotionListener(new MouseAdapter() {
                @Override
                public void mouseMoved(MouseEvent e) {
                    int nx = e.getX() / CELL_W;
                    int ny = e.getY() / CELL_H;
                    if (nx != hoverX || ny != hoverY) {
                        hoverX = nx;
                        hoverY = ny;
                        repaint();
                    }
                }
            });
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            for (int row = 0; row < ROWS; row++) {
                for (int col = 0; col < COLS; col++) {
                    int x = col * CELL_W;
                    int y = row * CELL_H;
                    boolean hover = col == hoverX && row == hoverY;
                    g.setColor(hover ? HOVER_BG : BG);
                    g.fillRect(x, y, CELL_W, CELL_H);
                    g.setColor(BORDER_COLOR);
                    g.drawRect(x, y, CELL_W - 1, CELL_H - 1);
                    g.setColor(Color.BLACK);
                    String name = NAMES[row][col];
                    java.awt.FontMetrics fm = g.getFontMetrics();
                    int tx = x + (CELL_W - fm.stringWidth(name)) / 2;
                    int ty = y + (CELL_H + fm.getAscent() - fm.getDescent()) / 2;
                    g.drawString(name, tx, ty);
                }
            }
        }
    }
}
