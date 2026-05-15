package com.mtm2.jtraxx.ui.dialog;

import com.mtm2.jtraxx.domain.track.ArenaParameters;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.Frame;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JSpinner;
import javax.swing.SpinnerNumberModel;
import javax.swing.WindowConstants;

public final class ArenaPropertiesDialog extends JDialog {
    private final JCheckBox arenaCheckBox = new JCheckBox("Arena mode");
    private final JSpinner xSpinner = new JSpinner(new SpinnerNumberModel(127, 0, 255, 1));
    private final JSpinner ySpinner = new JSpinner(new SpinnerNumberModel(127, 0, 255, 1));
    private final JSpinner sxSpinner = new JSpinner(new SpinnerNumberModel(18, 1, 128, 1));
    private final JSpinner sySpinner = new JSpinner(new SpinnerNumberModel(18, 1, 128, 1));
    private final boolean editable;
    private boolean accepted;

    public ArenaPropertiesDialog(Frame owner, ArenaParameters arena) {
        this(owner, arena, true);
    }

    public ArenaPropertiesDialog(Frame owner, ArenaParameters arena, boolean editable) {
        super(owner, "Arena Properties", true);
        this.editable = editable;
        setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
        loadFrom(arena);
        buildUi();
        pack();
        setResizable(false);
        setLocationRelativeTo(owner);
    }

    public boolean showDialog() {
        setVisible(true);
        return accepted;
    }

    public void applyTo(ArenaParameters arena) {
        if (!editable) {
            return;
        }
        arena.setArena(arenaCheckBox.isSelected());
        arena.setX(((Number) xSpinner.getValue()).intValue());
        arena.setY(((Number) ySpinner.getValue()).intValue());
        arena.setSx(((Number) sxSpinner.getValue()).intValue());
        arena.setSy(((Number) sySpinner.getValue()).intValue());
    }

    private void loadFrom(ArenaParameters arena) {
        arenaCheckBox.setSelected(arena.isArena());
        xSpinner.setValue(arena.getX());
        ySpinner.setValue(arena.getY());
        sxSpinner.setValue(arena.getSx());
        sySpinner.setValue(arena.getSy());
    }

    private void buildUi() {
        JPanel content = new JPanel(new BorderLayout(8, 8));
        content.setBorder(BorderFactory.createEmptyBorder(12, 12, 8, 12));

        JPanel form = new JPanel(new GridBagLayout());
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(0, 0, 6, 8);
        gbc.anchor = GridBagConstraints.WEST;

        gbc.gridx = 0;
        gbc.gridy = 0;
        gbc.gridwidth = 4;
        form.add(arenaCheckBox, gbc);
        gbc.gridwidth = 1;

        gbc.gridy = 1;
        gbc.gridx = 0;
        form.add(new JLabel("X Position"), gbc);
        gbc.gridx = 1;
        form.add(xSpinner, gbc);
        gbc.gridx = 2;
        form.add(new JLabel("X Size"), gbc);
        gbc.gridx = 3;
        form.add(sxSpinner, gbc);

        gbc.gridy = 2;
        gbc.gridx = 0;
        form.add(new JLabel("Y Position"), gbc);
        gbc.gridx = 1;
        form.add(ySpinner, gbc);
        gbc.gridx = 2;
        form.add(new JLabel("Y Size"), gbc);
        gbc.gridx = 3;
        form.add(sySpinner, gbc);

        content.add(form, BorderLayout.CENTER);

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        arenaCheckBox.setEnabled(editable);
        xSpinner.setEnabled(editable);
        ySpinner.setEnabled(editable);
        sxSpinner.setEnabled(editable);
        sySpinner.setEnabled(editable);
        JButton ok = new JButton(editable ? "OK" : "Close");
        ok.addActionListener(e -> { accepted = editable; dispose(); });
        JButton cancel = new JButton("Cancel");
        cancel.addActionListener(e -> dispose());
        buttons.add(ok);
        if (editable) {
            buttons.add(cancel);
        }
        content.add(buttons, BorderLayout.SOUTH);

        getRootPane().setDefaultButton(ok);
        setContentPane(content);
    }
}
