package com.mtm2.jtraxx.io.raw;

import com.mtm2.jtraxx.domain.track.TrackDocument;
import com.mtm2.jtraxx.domain.track.TrackGroundBox;
import com.mtm2.jtraxx.io.pod.PodArchiveGroup;
import openphotex.terrain.GroundBoxes;

/** Loads the ground boxes of the {@code .RA0}, {@code .RA1} and {@code .CL0} grids beside a terrain. */
public final class GroundBoxLayerLoader {
    private GroundBoxLayerLoader() {
    }

    public static void load(TrackDocument document, PodArchiveGroup group, String rawName) {
        int dot = rawName.lastIndexOf('.');
        String stem = dot >= 0 ? rawName.substring(0, dot) : rawName;
        byte[] lower = group.findIn("DATA", stem + ".RA0").orElse(null);
        byte[] upper = group.findIn("DATA", stem + ".RA1").orElse(null);
        byte[] faces = group.findIn("DATA", stem + ".CL0").orElse(null);
        if (lower != null && upper != null && faces != null) {
            apply(document, lower, upper, faces);
        }
    }

    /** One ground box for each cell with an upper height, as Traxx's RebuildFromRA01CL0. */
    public static void apply(TrackDocument document, byte[] lower, byte[] upper, byte[] faces) {
        document.getGroundBoxes().clear();
        for (GroundBoxes.GroundBox cell :
                GroundBoxes.decodeGroundBoxes(lower, upper, faces, document.getTerrain().getGridSize())) {
            TrackGroundBox box = new TrackGroundBox();
            box.setX(cell.x());
            box.setY(cell.y());
            box.setWidth(1);
            box.setHeight(1);
            box.setLower(cell.lower());
            box.setUpper(cell.upper());
            box.setMidX(cell.midX());
            box.setMidY(cell.midY());
            box.setMidZ(cell.midZ());
            int[] words = new int[6];
            for (int face = 0; face < 6; face++) {
                words[face] = GroundBoxes.encodeClrWord(cell.faceTexture()[face], cell.faceMirror()[face], cell.faceRotation()[face]);
            }
            box.setFaceTexture(words);
            document.getGroundBoxes().add(box);
        }
        document.setRa0(lower);
        document.setRa1(upper);
    }
}
