package com.mtm2.jtraxx.ui.dialog;

import java.awt.BorderLayout;
import java.awt.Frame;
import java.awt.GridLayout;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JDialog;
import javax.swing.JPanel;

/** The weathers a race on the track may have. */
public final class WeatherMaskDialog extends JDialog {
    private static final int ALL = 0xFFFF;
    private static final int CLEAR = 1;
    private static final String[] NAMES = {
        "Clear", "Cloudy", "Foggy", "Dense Fog", "Rain", "Snow", "Dusk", "Night", "Pitch Black",
    };

    private final JCheckBox[] boxes = new JCheckBox[NAMES.length];
    /** All weathers is kept as 16 bits, not as the 9 that have a name. */
    private int mask;
    private boolean accepted;

    public WeatherMaskDialog(Frame owner, int mask, boolean editable) {
        super(owner, "Weather Mask", true);
        this.mask = mask;
        JPanel grid = new JPanel(new GridLayout(0, 1, 2, 2));
        grid.setBorder(BorderFactory.createTitledBorder("Allowed weather"));
        for (int i = 0; i < boxes.length; i++) {
            boxes[i] = new JCheckBox(NAMES[i]);
            boxes[i].setEnabled(editable);
            boxes[i].addActionListener(event -> readBoxes());
            grid.add(boxes[i]);
        }
        showMask();
        JButton all = DialogParts.button("Allow All", null, () -> choose(ALL));
        JButton clear = DialogParts.button("Only Clear", null, () -> choose(CLEAR));
        all.setEnabled(editable);
        clear.setEnabled(editable);
        JPanel content = new JPanel(new BorderLayout(6, 6));
        content.add(DialogParts.line(all, clear), BorderLayout.NORTH);
        content.add(grid, BorderLayout.CENTER);
        DialogParts.finish(this, content, () -> {
            accepted = true;
            dispose();
        }, editable);
    }

    private void choose(int newMask) {
        mask = newMask;
        showMask();
    }

    private void showMask() {
        for (int i = 0; i < boxes.length; i++) {
            boxes[i].setSelected((mask >> i & 1) != 0);
        }
    }

    private void readBoxes() {
        int chosen = 0;
        for (int i = 0; i < boxes.length; i++) {
            if (boxes[i].isSelected()) {
                chosen |= 1 << i;
            }
        }
        choose(chosen == 0 ? CLEAR : chosen);
    }

    public boolean showDialog() {
        setVisible(true);
        return accepted;
    }

    public int mask() {
        return mask;
    }
}
