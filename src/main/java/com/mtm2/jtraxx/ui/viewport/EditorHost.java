package com.mtm2.jtraxx.ui.viewport;

import com.mtm2.jtraxx.domain.track.TrackDocument;
import com.mtm2.jtraxx.render.pick.ViewportPicker;
import java.nio.file.Path;
import java.util.function.BooleanSupplier;
import javax.swing.JComponent;

/** What the editing tools need from the window around them. */
public interface EditorHost {
    /** The open track, or null. */
    TrackDocument document();

    boolean isEditable();

    /** Runs a change as one undo step; false when it did nothing or the track is view only. */
    boolean edit(String description, BooleanSupplier change);

    /** Opens an undo step that {@link #commit} closes; false on a view-only track. */
    boolean begin(String description);

    void commit();

    /** Finds things in the picture as it is seen now. */
    ViewportPicker picker();

    /** Draws the picture again. */
    void redraw();

    /** Objects, ground boxes or trucks were added, removed or changed: updates every list and the picture. */
    void sceneChanged();

    /** The object, ground box or truck chosen in the scene list, or null. */
    Object selected();

    /** Chooses an object, ground box or truck in the scene list; null for none. */
    void select(Object target);

    /** The texture to paint with, or -1 after telling the user that none is chosen. */
    int textureToPaint();

    /** The texture to paint with, or -1. */
    int chosenTexture();

    void chooseTexture(int index);

    /** Textures were added or their pictures changed. */
    void texturesChanged();

    /** The folder with loose {@code .RAW} and {@code .ACT} files, or null. */
    Path artFolder();

    /** The folder with loose {@code .BIN} files, or null. */
    Path modelsFolder();

    void status(String text);

    void tell(String message);

    /** Whether the cell under the mouse is written beside it. */
    boolean showsCoordinates();

    /** The picture, for windows and menus to belong to. */
    JComponent view();

    void showTextures();

    void showModels();

    void showPatterns();

    void showProperties();
}
