package com.mtm2.jtraxx.editor;

import com.mtm2.jtraxx.domain.track.TrackDocument;
import com.mtm2.jtraxx.domain.track.TrackGroundBox;
import java.util.Arrays;

/**
 * The ground box tools of TraxxViewEdit.cpp. A box fills one cell between two heights; the track also keeps those
 * heights in two maps, one byte a cell.
 */
public final class GroundBoxEditService {
    public static final int FACE_TOP = 4;
    public static final int MAX_GROUND_BOXES = 2048;
    private static final int FACES = 6;

    /** Which faces a click paints. */
    public enum Paint {
        FACE, SIDES, TOP_AND_BOTTOM, ALL
    }

    /** The ground box on a cell, or null. */
    public TrackGroundBox at(TrackDocument document, int x, int y) {
        for (TrackGroundBox box : document.getGroundBoxes()) {
            if (x >= box.getX() && x < box.getX() + Math.max(1, box.getWidth())
                    && y >= box.getY() && y < box.getY() + Math.max(1, box.getHeight())) {
                return box;
            }
        }
        return null;
    }

    /**
     * Adds a box to a free cell.
     *
     * @param texture for all its faces, or -1 to leave them on texture 0
     * @return null when the cell is taken or the track is full
     */
    public TrackGroundBox insert(TrackDocument document, int x, int y, int lower, int upper, int texture) {
        int[] faces = new int[FACES];
        Arrays.fill(faces, Math.max(0, texture));
        return add(document, x, y, lower, upper, faces);
    }

    /** Adds a copy of a box to a free cell; null when the cell is taken or the track is full. */
    public TrackGroundBox paste(TrackDocument document, TrackGroundBox copied, int x, int y) {
        return add(document, x, y, copied.getLower(), copied.getUpper(), copied.getFaceTexture().clone());
    }

    private TrackGroundBox add(TrackDocument document, int x, int y, int lower, int upper, int[] faces) {
        if (at(document, x, y) != null || document.getGroundBoxes().size() >= MAX_GROUND_BOXES) {
            return null;
        }
        TrackGroundBox box = new TrackGroundBox();
        box.setX(x);
        box.setY(y);
        box.setWidth(1);
        box.setHeight(1);
        box.setFaceTexture(faces);
        document.getGroundBoxes().add(box);
        setHeights(document, box, lower, upper);
        return box;
    }

    public void delete(TrackDocument document, TrackGroundBox box) {
        if (document.getGroundBoxes().remove(box)) {
            mark(document, box, 0, 0);
        }
    }

    /** Both heights are single bytes in the file. The top stays above the bottom. */
    public void setHeights(TrackDocument document, TrackGroundBox box, int lower, int upper) {
        lower = Math.max(0, Math.min(254, lower));
        upper = Math.max(lower + 1, Math.min(255, upper));
        box.setLower(lower);
        box.setUpper(upper);
        box.setMidX((box.getX() << 6) + (Math.max(1, box.getWidth()) << 5));
        box.setMidY((box.getY() << 6) + (Math.max(1, box.getHeight()) << 5));
        box.setMidZ((lower + upper) >> 1);
        mark(document, box, lower, upper);
    }

    private static void mark(TrackDocument document, TrackGroundBox box, int lower, int upper) {
        int cell = box.getX() + (box.getY() << 8);
        if (cell >= 0 && cell < document.getRa1().length) {
            document.getRa0()[cell] = (byte) lower;
            document.getRa1()[cell] = (byte) upper;
        }
    }

    /** Changes the texture of the clicked face, or of its group; each face stays turned and mirrored as it was. */
    public void paint(TrackGroundBox box, int face, Paint mode, int texture) {
        int first = mode == Paint.FACE ? face : mode == Paint.TOP_AND_BOTTOM ? FACE_TOP : 0;
        int last = mode == Paint.FACE ? face : mode == Paint.SIDES ? FACE_TOP - 1 : FACES - 1;
        int[] faces = box.getFaceTexture().clone();
        for (int i = first; i <= last; i++) {
            faces[i] = TextureEditService.withIndex(faces[i], texture);
        }
        box.setFaceTexture(faces);
    }

    public void rotate(TrackGroundBox box, int face) {
        int[] faces = box.getFaceTexture().clone();
        faces[face] = TextureEditService.rotated(faces[face]);
        box.setFaceTexture(faces);
    }

    public void mirror(TrackGroundBox box, int face) {
        int[] faces = box.getFaceTexture().clone();
        faces[face] = TextureEditService.mirrored(faces[face]);
        box.setFaceTexture(faces);
    }
}
