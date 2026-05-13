package com.mtm2.jtraxx.ui.dialog;

import com.mtm2.jtraxx.domain.track.TrackTruck;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.Frame;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import javax.swing.BorderFactory;
import javax.swing.ButtonGroup;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JRadioButton;
import javax.swing.JSpinner;
import javax.swing.JTextField;
import javax.swing.SpinnerNumberModel;
import javax.swing.WindowConstants;

public final class TruckPropertiesDialog extends JDialog {
    private static final double RAD_TO_DEG = 180.0 / Math.PI;
    private static final double DEG_TO_RAD = Math.PI / 180.0;

    private final JTextField nameField = new JTextField(20);
    private final JSpinner xSpinner = new JSpinner(new SpinnerNumberModel(0, Integer.MIN_VALUE, Integer.MAX_VALUE, 16));
    private final JSpinner ySpinner = new JSpinner(new SpinnerNumberModel(0, Integer.MIN_VALUE, Integer.MAX_VALUE, 16));
    private final JSpinner zSpinner = new JSpinner(new SpinnerNumberModel(0, Integer.MIN_VALUE, Integer.MAX_VALUE, 16));
    private final JSpinner angleSpinner = new JSpinner(new SpinnerNumberModel(0, 0, 359, 1));
    private final JRadioButton[] courseButtons = new JRadioButton[5];
    private boolean accepted;

    public TruckPropertiesDialog(Frame owner, TrackTruck truck) {
        super(owner, "Truck Properties", true);
        setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
        ButtonGroup courseGroup = new ButtonGroup();
        courseButtons[0] = new JRadioButton("Main");
        for (int i = 1; i < 5; i++) {
            courseButtons[i] = new JRadioButton(String.valueOf(i));
        }
        for (JRadioButton b : courseButtons) {
            courseGroup.add(b);
        }
        loadFrom(truck);
        buildUi();
        pack();
        setResizable(false);
        setLocationRelativeTo(owner);
    }

    public boolean showDialog() {
        setVisible(true);
        return accepted;
    }

    public void applyTo(TrackTruck truck) {
        truck.setName(nameField.getText().trim().isEmpty() ? null : nameField.getText().trim());
        truck.setPosition(new int[]{
            ((Number) xSpinner.getValue()).intValue(),
            ((Number) ySpinner.getValue()).intValue(),
            ((Number) zSpinner.getValue()).intValue()
        });
        int angleDeg = ((Number) angleSpinner.getValue()).intValue();
        truck.setPsi((float) (angleDeg * DEG_TO_RAD));
        for (int i = 0; i < courseButtons.length; i++) {
            if (courseButtons[i].isSelected()) {
                truck.setCourse(i);
                break;
            }
        }
    }

    private void loadFrom(TrackTruck truck) {
        nameField.setText(truck.getName() != null ? truck.getName() : "");
        int[] pos = truck.getPosition();
        xSpinner.setValue(pos[0]);
        ySpinner.setValue(pos[1]);
        zSpinner.setValue(pos[2]);
        int angleDeg = (int) (truck.getPsi() * RAD_TO_DEG);
        angleDeg = ((angleDeg % 360) + 360) % 360;
        angleSpinner.setValue(angleDeg);
        int course = Math.max(0, Math.min(4, truck.getCourse()));
        courseButtons[course].setSelected(true);
    }

    private void buildUi() {
        JPanel content = new JPanel(new BorderLayout(8, 8));
        content.setBorder(BorderFactory.createEmptyBorder(12, 12, 8, 12));

        JPanel form = new JPanel(new GridBagLayout());
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(0, 0, 6, 8);
        gbc.anchor = GridBagConstraints.WEST;
        gbc.fill = GridBagConstraints.HORIZONTAL;

        int row = 0;
        addRow(form, gbc, row++, "Name", nameField);
        addRow(form, gbc, row++, "X Position", xSpinner);
        addRow(form, gbc, row++, "Y Position", ySpinner);
        addRow(form, gbc, row++, "Z Position", zSpinner);
        addRow(form, gbc, row++, "Angle (°)", angleSpinner);

        gbc.gridx = 0;
        gbc.gridy = row;
        form.add(new JLabel("Course"), gbc);
        JPanel coursePanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 0));
        for (JRadioButton b : courseButtons) {
            coursePanel.add(b);
        }
        gbc.gridx = 1;
        form.add(coursePanel, gbc);

        content.add(form, BorderLayout.CENTER);

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        JButton ok = new JButton("OK");
        ok.addActionListener(e -> { accepted = true; dispose(); });
        JButton cancel = new JButton("Cancel");
        cancel.addActionListener(e -> dispose());
        buttons.add(ok);
        buttons.add(cancel);
        content.add(buttons, BorderLayout.SOUTH);

        getRootPane().setDefaultButton(ok);
        setContentPane(content);
    }

    private static void addRow(JPanel form, GridBagConstraints gbc, int row, String label, javax.swing.JComponent field) {
        gbc.gridx = 0;
        gbc.gridy = row;
        gbc.weightx = 0;
        form.add(new JLabel(label), gbc);
        gbc.gridx = 1;
        gbc.weightx = 1.0;
        form.add(field, gbc);
    }
}
