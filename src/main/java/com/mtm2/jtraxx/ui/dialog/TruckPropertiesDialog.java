package com.mtm2.jtraxx.ui.dialog;

import com.mtm2.jtraxx.domain.track.TrackTruck;
import java.awt.Frame;
import javax.swing.ButtonGroup;
import javax.swing.JDialog;
import javax.swing.JPanel;
import javax.swing.JRadioButton;
import javax.swing.JSpinner;
import javax.swing.JTextField;
import javax.swing.SpinnerNumberModel;

/** Where a truck starts and the course it drives. */
public final class TruckPropertiesDialog extends JDialog {
    private final TrackTruck truck;
    private final JSpinner x;
    private final JSpinner y;
    private final JSpinner aboveGround;
    private final JSpinner angle;
    private final JRadioButton[] courses = new JRadioButton[5];
    private final int angleBefore;
    private boolean accepted;

    public TruckPropertiesDialog(Frame owner, TrackTruck truck) {
        super(owner, "Truck Properties", true);
        this.truck = truck;
        x = spinner(truck.getPosition()[0], 0, 16383);
        y = spinner(truck.getPosition()[1], 0, 16383);
        aboveGround = spinner(truck.getPosition()[2], 0, 255);
        angleBefore = Math.floorMod((int) Math.toDegrees(truck.getPsi()), 360);
        angle = spinner(angleBefore, 0, 360);
        JTextField name = new JTextField(truck.getName(), 14);
        name.setEditable(false);
        ButtonGroup group = new ButtonGroup();
        JPanel line = new JPanel();
        for (int i = 0; i < courses.length; i++) {
            courses[i] = new JRadioButton(Integer.toString(i), truck.getCourse() == i);
            group.add(courses[i]);
            line.add(courses[i]);
        }
        DialogParts.Form form = new DialogParts.Form(null)
                .row("Name", name).row("X", x).row("Y", y).row("Above ground", aboveGround).row("Angle°", angle)
                .row("Course", line);
        DialogParts.finish(this, form, this::accept, true);
    }

    private static JSpinner spinner(int value, int least, int most) {
        JSpinner spinner = new JSpinner(
                new SpinnerNumberModel(value, Math.min(least, value), Math.max(most, value), 1));
        spinner.setEditor(new JSpinner.NumberEditor(spinner, "0"));
        return spinner;
    }

    private void accept() {
        truck.setPosition(new int[] {(Integer) x.getValue(), (Integer) y.getValue(), (Integer) aboveGround.getValue()});
        int degrees = (Integer) angle.getValue();
        // Traxx also rounds an angle that was left alone to whole degrees.
        if (degrees != angleBefore) {
            truck.setPsi((float) Math.toRadians(degrees));
        }
        for (int i = 0; i < courses.length; i++) {
            if (courses[i].isSelected()) {
                truck.setCourse(i);
            }
        }
        accepted = true;
        dispose();
    }

    /** @return whether the truck was changed */
    public boolean showDialog() {
        setVisible(true);
        return accepted;
    }
}
