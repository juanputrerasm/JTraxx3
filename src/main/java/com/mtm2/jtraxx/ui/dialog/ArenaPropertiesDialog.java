package com.mtm2.jtraxx.ui.dialog;

import com.mtm2.jtraxx.domain.track.ArenaParameters;
import java.awt.Window;
import javax.swing.JDialog;
import javax.swing.JSpinner;
import javax.swing.SpinnerNumberModel;

/** Where an arena stands and how large it is inside, in cells. */
final class ArenaPropertiesDialog extends JDialog {
    private final JSpinner x;
    private final JSpinner y;
    private final JSpinner sizeX;
    private final JSpinner sizeY;
    private boolean accepted;

    ArenaPropertiesDialog(Window owner, ArenaParameters arena, boolean editable) {
        super(owner, "Arena Properties", ModalityType.APPLICATION_MODAL);
        x = spinner(arena.getX(), 0, 255);
        y = spinner(arena.getY(), 0, 255);
        sizeX = spinner(arena.getSx(), 1, 128);
        sizeY = spinner(arena.getSy(), 1, 128);
        DialogParts.Form form = new DialogParts.Form(null)
                .row("Center location", "X", x, "Y", y)
                .row("Internal size", "X", sizeX, "Y", sizeY);
        DialogParts.finish(this, form, () -> {
            accepted = true;
            dispose();
        }, editable);
    }

    private static JSpinner spinner(int value, int least, int most) {
        return new JSpinner(new SpinnerNumberModel(Math.max(least, Math.min(most, value)), least, most, 1));
    }

    boolean showDialog() {
        setVisible(true);
        return accepted;
    }

    void applyTo(ArenaParameters arena) {
        arena.setX((Integer) x.getValue());
        arena.setY((Integer) y.getValue());
        arena.setSx((Integer) sizeX.getValue());
        arena.setSy((Integer) sizeY.getValue());
    }
}
