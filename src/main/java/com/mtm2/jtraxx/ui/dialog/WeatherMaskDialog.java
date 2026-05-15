package com.mtm2.jtraxx.ui.dialog;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JDialog;
import javax.swing.JPanel;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.Frame;
import java.awt.GridLayout;

public final class WeatherMaskDialog extends JDialog {
    private final JCheckBox[] boxes = new JCheckBox[9];
    private final boolean editable;
    private int mask;
    private boolean accepted;

    public WeatherMaskDialog(Frame owner, int initialMask) {
        this(owner, initialMask, true);
    }

    public WeatherMaskDialog(Frame owner, int initialMask, boolean editable) {
        super(owner, "Weather Mask", true);
        this.editable = editable;
        this.mask = initialMask == 0 ? 0x0001 : initialMask;
        buildUi();
        loadMask();
        pack();
        setResizable(false);
        setLocationRelativeTo(owner);
    }

    public boolean showDialog() {
        setVisible(true);
        return accepted;
    }

    public int mask() {
        return mask;
    }

    private void buildUi() {
        JPanel content = new JPanel(new BorderLayout(8, 8));
        content.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
        JPanel grid = new JPanel(new GridLayout(0, 1, 4, 4));
        grid.setBorder(BorderFactory.createTitledBorder("Allowed weather slots"));
        String[] weatherNames = {
            "Clear", "Cloudy", "Foggy", "Dense Fog", "Rain", "Snow", "Dusk", "Night", "Pitch Black"
        };
        for (int i = 0; i < boxes.length; i++) {
            int bit = i;
            boxes[i] = new JCheckBox(weatherNames[i]);
            boxes[i].addActionListener(event -> {
                updateMask();
                if ((mask & 0x01FF) == 0) {
                    mask |= 0x0001;
                    loadMask();
                }
            });
            boxes[i].setToolTipText("Bit " + bit);
            boxes[i].setEnabled(editable);
            grid.add(boxes[i]);
        }
        content.add(grid, BorderLayout.CENTER);

        JPanel shortcuts = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        JButton allowAll = new JButton("Allow All");
        allowAll.addActionListener(event -> {
            mask = 0xFFFF;
            loadMask();
        });
        JButton onlyClear = new JButton("Only Clear");
        onlyClear.addActionListener(event -> {
            mask = 0x0001;
            loadMask();
        });
        allowAll.setEnabled(editable);
        onlyClear.setEnabled(editable);
        shortcuts.add(allowAll);
        shortcuts.add(onlyClear);
        content.add(shortcuts, BorderLayout.NORTH);

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        JButton ok = new JButton("OK");
        ok.addActionListener(event -> {
            updateMask();
            accepted = true;
            dispose();
        });
        ok.setEnabled(editable);
        JButton cancel = new JButton("Cancel");
        cancel.addActionListener(event -> dispose());
        buttons.add(ok);
        buttons.add(cancel);
        content.add(buttons, BorderLayout.SOUTH);
        setContentPane(content);
    }

    private void loadMask() {
        for (int i = 0; i < boxes.length; i++) {
            boxes[i].setSelected((mask & (1 << i)) != 0);
        }
    }

    private void updateMask() {
        mask = 0;
        for (int i = 0; i < boxes.length; i++) {
            if (boxes[i].isSelected()) {
                mask |= 1 << i;
            }
        }
    }
}


