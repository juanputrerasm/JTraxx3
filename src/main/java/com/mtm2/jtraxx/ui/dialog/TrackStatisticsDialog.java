package com.mtm2.jtraxx.ui.dialog;

import com.mtm2.jtraxx.domain.track.TrackBoxObjectType;
import com.mtm2.jtraxx.domain.track.TrackDocument;
import com.mtm2.jtraxx.editor.GroundBoxEditService;
import com.mtm2.jtraxx.editor.ModelEditService;
import com.mtm2.jtraxx.editor.ObjectEditService;
import com.mtm2.jtraxx.editor.TextureEditService;
import java.awt.Color;
import java.awt.Frame;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.SwingConstants;

/** How much of each thing the track has, and how much Traxx and the game can take. */
public final class TrackStatisticsDialog extends JDialog {
    private static final int MOVING_OBJECT_TYPE = 10;
    private static final int MAX_MODEL_TEXTURES = 1024;
    private static final int MAX_RAMPS = 10;
    private static final int MAX_MOVING = 48;

    public TrackStatisticsDialog(Frame owner, TrackDocument document) {
        super(owner, "Track Statistics", true);
        int segments = document.getPrimaryCourse().getSegments().size()
                + document.getExtendedCourses().stream().mapToInt(course -> course.getSegments().size()).sum();
        DialogParts.Form form = new DialogParts.Form(null);
        row(form, "Textures", document.getTextures().size(), TextureEditService.MAX_TEXTURES);
        row(form, "Models", document.getModels().size(), ModelEditService.MAX_MODELS);
        row(form, "Model Textures", document.getModelTextures().size(), MAX_MODEL_TEXTURES);
        row(form, "Course segments", segments, 0);
        row(form, "Ground Boxes", document.getGroundBoxes().size(), GroundBoxEditService.MAX_GROUND_BOXES);
        row(form, "Scenery Objects", document.getBoxes().size(), ObjectEditService.MAX_OBJECTS);
        row(form, "Ramps", count(document, TrackBoxObjectType.TYPE_RAMP), MAX_RAMPS);
        row(form, "Moving", count(document, MOVING_OBJECT_TYPE), MAX_MOVING);
        DialogParts.finish(this, form);
    }

    private static int count(TrackDocument document, int type) {
        return (int) document.getBoxes().stream().filter(box -> box.getType() == type).count();
    }

    private static void row(DialogParts.Form form, String label, int count, int most) {
        JLabel number = new JLabel(Integer.toString(count), SwingConstants.RIGHT);
        if (most > 0 && count > most) {
            number.setForeground(Color.RED);
        }
        form.row(label, number, most > 0 ? "max " + most : " ");
    }
}
