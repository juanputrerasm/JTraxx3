package com.mtm2.jtraxx.editor;

import com.mtm2.jtraxx.domain.track.TrackBox;
import com.mtm2.jtraxx.domain.track.TrackDocument;

/**
 * Object edit helpers that are independent of Swing.
 */
public final class ObjectEditService {

    public void translateBox(TrackBox box, int dx, int dy, int dz) {
        int[] position = box.getPosition() != null ? box.getPosition() : new int[3];
        position[0] += dx;
        position[1] += dy;
        position[2] += dz;
        box.setPosition(position);
    }
}


