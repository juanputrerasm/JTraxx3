package com.mtm2.jtraxx.ui.dialog;

import java.awt.Component;
import java.awt.Frame;
import javax.swing.BorderFactory;
import javax.swing.JComponent;
import javax.swing.JDialog;

/** A window that stays open beside the view while the track is edited. What it changes are edits like any other. */
public abstract class TrackWindow extends JDialog {
    private boolean placed;

    protected TrackWindow(Frame owner, String title) {
        super(owner, title, false);
        setType(Type.UTILITY);
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        DialogParts.closeOnEscape(this);
    }

    protected final void setContent(JComponent content) {
        content.setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));
        setContentPane(content);
    }

    /** Shows the track as it is now: after an edit, an undo, or another track being opened. */
    public abstract void refresh();

    /** Refreshes the window when it is on screen. */
    public final void trackChanged() {
        if (isShowing()) {
            refresh();
        }
    }

    public final void open() {
        refresh();
        if (!placed) {
            placed = true;
            pack();
            setLocationRelativeTo(getOwner());
        }
        setVisible(true);
        toFront();
    }

    protected static void enable(boolean enabled, Component... parts) {
        for (Component part : parts) {
            part.setEnabled(enabled);
        }
    }
}
