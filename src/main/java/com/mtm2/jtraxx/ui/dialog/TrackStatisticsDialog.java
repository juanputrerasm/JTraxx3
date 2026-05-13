package com.mtm2.jtraxx.ui.dialog;

import com.mtm2.jtraxx.domain.track.TrackBox;
import com.mtm2.jtraxx.domain.track.TrackBoxObjectType;
import com.mtm2.jtraxx.domain.track.TrackCourse;
import com.mtm2.jtraxx.domain.track.TrackDocument;
import java.awt.Frame;
import java.awt.GridLayout;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.WindowConstants;

public final class TrackStatisticsDialog extends JDialog {
    private static final int MOVING_OBJECT_TYPE = 10;

    public TrackStatisticsDialog(Frame owner, TrackDocument document) {
        super(owner, "Track Statistics", true);
        setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
        buildUi(document);
        pack();
        setResizable(false);
        setLocationRelativeTo(owner);
    }

    private void buildUi(TrackDocument document) {
        int courseSegments = document.getPrimaryCourse().getSegments().size();
        for (TrackCourse course : document.getExtendedCourses()) {
            courseSegments += course.getSegments().size();
        }
        int objects = document.getBoxes().size();
        int ramps = 0;
        int moving = 0;
        for (TrackBox box : document.getBoxes()) {
            if (box.getType() == TrackBoxObjectType.TYPE_RAMP) ramps++;
            if (box.getType() == MOVING_OBJECT_TYPE) moving++;
        }

        JPanel form = new JPanel(new GridLayout(0, 2, 12, 6));
        form.setBorder(BorderFactory.createEmptyBorder(12, 16, 8, 16));
        addRow(form, "Course segments:", courseSegments);
        addRow(form, "Ground boxes:", document.getGroundBoxes().size());
        addRow(form, "Models:", document.getModels().size());
        addRow(form, "Model textures:", document.getModelTextures().size());
        addRow(form, "Objects:", objects);
        addRow(form, "Textures:", document.getTextures().size());
        addRow(form, "Moving objects:", moving);
        addRow(form, "Ramps:", ramps);

        JPanel buttons = new JPanel();
        JButton ok = new JButton("OK");
        ok.addActionListener(e -> dispose());
        buttons.add(ok);
        getRootPane().setDefaultButton(ok);

        java.awt.Container content = getContentPane();
        content.setLayout(new java.awt.BorderLayout(0, 0));
        content.add(form, java.awt.BorderLayout.CENTER);
        content.add(buttons, java.awt.BorderLayout.SOUTH);
    }

    private static void addRow(JPanel panel, String label, int value) {
        panel.add(new JLabel(label));
        panel.add(new JLabel(String.valueOf(value)));
    }
}
