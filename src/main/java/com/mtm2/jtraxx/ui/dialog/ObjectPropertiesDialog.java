package com.mtm2.jtraxx.ui.dialog;

import com.mtm2.jtraxx.domain.track.TrackBox;
import com.mtm2.jtraxx.domain.track.TrackBoxObjectType;
import com.mtm2.jtraxx.domain.track.TrackDocument;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.Frame;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.util.Objects;
import javax.swing.BorderFactory;
import javax.swing.ButtonGroup;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JRadioButton;
import javax.swing.JSpinner;
import javax.swing.JTextField;
import javax.swing.SpinnerNumberModel;

public final class ObjectPropertiesDialog extends JDialog {
    private final TrackBox box;
    private final TrackBox original;
    private boolean applied;

    private final JComboBox<String> typeCombo = new JComboBox<>(TrackBoxObjectType.comboLabels());
    private final JTextField modelField = new JTextField();
    private final JSpinner xSpinner = new JSpinner(new SpinnerNumberModel(0, 0, 16384, 1));
    private final JSpinner ySpinner = new JSpinner(new SpinnerNumberModel(0, 0, 16384, 1));
    private final JSpinner zSpinner = new JSpinner(new SpinnerNumberModel(0, -4096, 8192, 1));
    private final JSpinner massSpinner = new JSpinner(new SpinnerNumberModel(0.0, 0.0, 999999.0, 1.0));
    private final JSpinner aboveGroundSpinner = new JSpinner(new SpinnerNumberModel(0.0, -9999.0, 9999.0, 0.1));
    private final JSpinner orientationSpinner = new JSpinner(new SpinnerNumberModel(0.0, -360.0, 360.0, 1.0));
    private final JSpinner thetaSpinner = new JSpinner(new SpinnerNumberModel(0.0, -360.0, 360.0, 1.0));
    private final JSpinner phiSpinner = new JSpinner(new SpinnerNumberModel(0.0, -360.0, 360.0, 1.0));
    private final JTextField continuousSoundField = new JTextField();
    private final JTextField impactSoundField = new JTextField();
    private final JRadioButton sparseRadio = new JRadioButton("Sparse");
    private final JRadioButton normalRadio = new JRadioButton("Normal");
    private final JRadioButton complexRadio = new JRadioButton("Complex");

    public ObjectPropertiesDialog(Frame owner, TrackBox box) {
        super(owner, "Object Properties", true);
        this.box = box;
        this.original = copyBox(box);
        buildUi();
        loadFromBox();
        pack();
        setResizable(false);
        setLocationRelativeTo(owner);
    }

    public boolean showDialog() {
        setVisible(true);
        return applied;
    }

    private void buildUi() {
        JPanel content = new JPanel(new BorderLayout(8, 8));
        content.setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));
        content.add(buildForm(), BorderLayout.CENTER);
        content.add(buildButtons(), BorderLayout.EAST);
        setContentPane(content);
    }

    private JPanel buildForm() {
        JPanel form = new JPanel(new GridBagLayout());
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(2, 2, 2, 2);
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.weightx = 1.0;

        addRow(form, gbc, 0, "Type", typeCombo, "vx", new JTextField("0", 3), "vy", new JTextField("0", 3));
        addRow(form, gbc, 1, "Model", modelField, "X", xSpinner, "Y", ySpinner);

        JPanel settings = new JPanel(new GridBagLayout());
        settings.setBorder(BorderFactory.createTitledBorder("Settings"));
        GridBagConstraints sg = new GridBagConstraints();
        sg.insets = new Insets(2, 2, 2, 2);
        sg.fill = GridBagConstraints.HORIZONTAL;
        sg.weightx = 1.0;
        addRow(settings, sg, 0, "Mass (Lbs)", massSpinner);
        addRow(settings, sg, 1, "Above ground", aboveGroundSpinner);
        addRow(settings, sg, 2, "Orientation", orientationSpinner);
        addRow(settings, sg, 3, "X", thetaSpinner, "Y", phiSpinner);
        gbc.gridx = 0;
        gbc.gridy = 2;
        gbc.gridwidth = 6;
        form.add(settings, gbc);

        JPanel sounds = new JPanel(new GridBagLayout());
        sounds.setBorder(BorderFactory.createTitledBorder("Sounds"));
        GridBagConstraints soundGbc = new GridBagConstraints();
        soundGbc.insets = new Insets(2, 2, 2, 2);
        soundGbc.fill = GridBagConstraints.HORIZONTAL;
        soundGbc.weightx = 1.0;
        addRow(sounds, soundGbc, 0, "Cont.", continuousSoundField);
        addRow(sounds, soundGbc, 1, "Impact", impactSoundField);
        gbc.gridx = 0;
        gbc.gridy = 3;
        gbc.gridwidth = 4;
        form.add(sounds, gbc);

        JPanel level = new JPanel(new GridBagLayout());
        level.setBorder(BorderFactory.createTitledBorder("Level"));
        ButtonGroup levels = new ButtonGroup();
        levels.add(sparseRadio);
        levels.add(normalRadio);
        levels.add(complexRadio);
        GridBagConstraints lg = new GridBagConstraints();
        lg.gridx = 0;
        lg.anchor = GridBagConstraints.WEST;
        level.add(sparseRadio, lg);
        lg.gridy = 1;
        level.add(normalRadio, lg);
        lg.gridy = 2;
        level.add(complexRadio, lg);
        gbc.gridx = 4;
        gbc.gridy = 3;
        gbc.gridwidth = 2;
        form.add(level, gbc);

        return form;
    }

    private JPanel buildButtons() {
        JPanel buttons = new JPanel(new GridBagLayout());
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.gridx = 0;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.insets = new Insets(0, 0, 6, 0);
        JButton ok = new JButton("OK");
        ok.addActionListener(event -> {
            applyToBox();
            applied = true;
            dispose();
        });
        buttons.add(ok, gbc);
        gbc.gridy = 1;
        JButton cancel = new JButton("Cancel");
        cancel.addActionListener(event -> dispose());
        buttons.add(cancel, gbc);
        gbc.gridy = 2;
        JButton reset = new JButton("Reset");
        reset.addActionListener(event -> {
            copyInto(original, box);
            loadFromBox();
        });
        buttons.add(reset, gbc);
        return buttons;
    }

    private void loadFromBox() {
        int comboIdx = TrackBoxObjectType.storedTypeToComboIndex(box.getType());
        typeCombo.setSelectedIndex(Math.max(0, Math.min(typeCombo.getItemCount() - 1, comboIdx)));
        modelField.setText(Objects.toString(box.getModelName(), ""));
        int[] position = box.getPosition();
        xSpinner.setValue(position.length > 0 ? position[0] : 0);
        ySpinner.setValue(position.length > 1 ? position[1] : 0);
        zSpinner.setValue(position.length > 2 ? position[2] : 0);
        massSpinner.setValue((double) box.getMass());
        aboveGroundSpinner.setValue(box.getHeightAboveGround() / 64.0);
        orientationSpinner.setValue((double) box.getPsi());
        thetaSpinner.setValue((double) box.getTheta());
        phiSpinner.setValue((double) box.getPhi());
        continuousSoundField.setText(Objects.toString(box.getSoundContinuous(), "NULL"));
        impactSoundField.setText(Objects.toString(box.getSoundImpact(), "NULL"));
        if (box.getPriority() <= 0) {
            sparseRadio.setSelected(true);
        } else if (box.getPriority() == 1) {
            normalRadio.setSelected(true);
        } else {
            complexRadio.setSelected(true);
        }
    }

    private void applyToBox() {
        box.setType(TrackBoxObjectType.comboIndexToStoredType(typeCombo.getSelectedIndex()));
        box.setModelName(blankToNull(modelField.getText()));
        box.setPosition(new int[] {
            ((Number) xSpinner.getValue()).intValue(),
            ((Number) ySpinner.getValue()).intValue(),
            ((Number) zSpinner.getValue()).intValue()
        });
        box.setMass(((Number) massSpinner.getValue()).floatValue());
        box.setHeightAboveGround((int) Math.round(((Number) aboveGroundSpinner.getValue()).doubleValue() * 64.0));
        box.setPsi(((Number) orientationSpinner.getValue()).floatValue());
        box.setTheta(((Number) thetaSpinner.getValue()).floatValue());
        box.setPhi(((Number) phiSpinner.getValue()).floatValue());
        box.setSoundContinuous(blankToNull(continuousSoundField.getText()));
        box.setSoundImpact(blankToNull(impactSoundField.getText()));
        box.setPriority(complexRadio.isSelected() ? 2 : normalRadio.isSelected() ? 1 : 0);
    }

    private static void addRow(JPanel panel, GridBagConstraints gbc, int row, String label, java.awt.Component component) {
        gbc.gridy = row;
        gbc.gridwidth = 1;
        gbc.gridx = 0;
        gbc.weightx = 0.0;
        panel.add(new JLabel(label), gbc);
        gbc.gridx = 1;
        gbc.weightx = 1.0;
        panel.add(component, gbc);
    }

    private static void addRow(
            JPanel panel,
            GridBagConstraints gbc,
            int row,
            String labelA,
            java.awt.Component componentA,
            String labelB,
            java.awt.Component componentB) {
        addRow(panel, gbc, row, labelA, componentA);
        gbc.gridx = 2;
        gbc.weightx = 0.0;
        panel.add(new JLabel(labelB), gbc);
        gbc.gridx = 3;
        gbc.weightx = 1.0;
        panel.add(componentB, gbc);
    }

    private static void addRow(
            JPanel panel,
            GridBagConstraints gbc,
            int row,
            String labelA,
            java.awt.Component componentA,
            String labelB,
            java.awt.Component componentB,
            String labelC,
            java.awt.Component componentC) {
        addRow(panel, gbc, row, labelA, componentA, labelB, componentB);
        gbc.gridx = 4;
        gbc.weightx = 0.0;
        panel.add(new JLabel(labelC), gbc);
        gbc.gridx = 5;
        gbc.weightx = 1.0;
        panel.add(componentC, gbc);
    }

    private static TrackBox copyBox(TrackBox source) {
        TrackBox copy = new TrackBox();
        copyInto(source, copy);
        return copy;
    }

    private static void copyInto(TrackBox source, TrackBox target) {
        target.setPosition(source.getPosition() != null ? source.getPosition().clone() : new int[3]);
        target.setTheta(source.getTheta());
        target.setPhi(source.getPhi());
        target.setPsi(source.getPsi());
        target.setLength(source.getLength());
        target.setWidth(source.getWidth());
        target.setHeight(source.getHeight());
        target.setMass(source.getMass());
        target.setBvel(source.getBvel() != null ? source.getBvel().clone() : new float[3]);
        target.setP(source.getP());
        target.setQ(source.getQ());
        target.setR(source.getR());
        target.setType(source.getType());
        target.setFlags(source.getFlags());
        target.setPriority(source.getPriority());
        target.setSoundContinuous(source.getSoundContinuous());
        target.setSoundImpact(source.getSoundImpact());
        target.setCheckpointSequence(source.getCheckpointSequence());
        target.setHeightAboveGround(source.getHeightAboveGround());
        target.setzFraction(source.getzFraction());
        target.setCrushX(source.getCrushX());
        target.setCrushY(source.getCrushY());
        target.setCrushZ(source.getCrushZ());
        target.setModelName(source.getModelName());
        target.setCrushName(source.getCrushName());
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }
}





