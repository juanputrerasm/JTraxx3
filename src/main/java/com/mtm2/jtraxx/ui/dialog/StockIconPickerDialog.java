package com.mtm2.jtraxx.ui.dialog;

import com.mtm2.jtraxx.io.stock.StockAssets;
import com.mtm2.jtraxx.ui.panel.UiImageSupport;
import java.awt.GridLayout;
import java.awt.Image;
import java.awt.Insets;
import java.awt.Window;
import java.awt.image.BufferedImage;
import java.nio.charset.StandardCharsets;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JPanel;

/**
 * The 18 icons that MTM2 has. A track with one keeps 32 bytes instead of a picture: the name of the game's file, and
 * the icon's column and row here in the last two.
 */
final class StockIconPickerDialog extends JDialog {
    private static final int LENGTH = 32;
    private static final int WIDTH = 32;
    private static final int HEIGHT = 24;
    private static final String[][] NAMES = {
        {"TNCIRCIT", "TN-FM29", "TNNONE"},
        {"TNRALLY", "TN-GRAVE", "TN-SWNDR"},
        {"TN-98", "TN-HIGHT", "TN-THORN"},
        {"TN-BNECK", "TN-JUNK", "TN-TORT"},
        {"TNDRAG", "TNKING", "TN-TWED"},
        {"TN-EXCAV", "TN-NEW", "TN-VOODO"},
    };

    private byte[] chosen;

    StockIconPickerDialog(Window owner) {
        super(owner, "Icons", ModalityType.APPLICATION_MODAL);
        JPanel grid = new JPanel(new GridLayout(0, NAMES[0].length, 2, 2));
        for (int row = 0; row < NAMES.length; row++) {
            for (int column = 0; column < NAMES[row].length; column++) {
                byte[] block = block(column, row);
                Image large = picture(block).getScaledInstance(2 * WIDTH, 2 * HEIGHT, Image.SCALE_FAST);
                JButton button = new JButton(new ImageIcon(large));
                button.setMargin(new Insets(2, 2, 2, 2));
                button.setToolTipText(NAMES[row][column] + ".BMP");
                button.addActionListener(event -> {
                    chosen = block;
                    dispose();
                });
                grid.add(button);
            }
        }
        setContentPane(grid);
        DialogParts.closeOnEscape(this);
        pack();
        setResizable(false);
        setLocationRelativeTo(owner);
    }

    /** @return what the track keeps for the chosen icon, or null */
    byte[] choose() {
        setVisible(true);
        return chosen;
    }

    private static byte[] block(int column, int row) {
        byte[] block = new byte[LENGTH];
        byte[] name = (NAMES[row][column] + ".BMP").getBytes(StandardCharsets.US_ASCII);
        System.arraycopy(name, 0, block, 0, name.length);
        block[LENGTH - 2] = (byte) column;
        block[LENGTH - 1] = (byte) row;
        return block;
    }

    /** The picture of one of the game's icons; null when {@code icon} is not one. */
    static BufferedImage picture(byte[] icon) {
        if (icon == null || icon.length < LENGTH || icon[0] == 'B' && icon[1] == 'M') {
            return null;
        }
        int column = icon[LENGTH - 2];
        int row = icon[LENGTH - 1];
        if (row < 0 || row >= NAMES.length || column < 0 || column >= NAMES[0].length) {
            return null;
        }
        return UiImageSupport.decodeImage(StockAssets.stockIcons())
                .getSubimage(WIDTH * column, HEIGHT * row, WIDTH, HEIGHT);
    }
}
