package com.mtm2.jtraxx.editor;

import static com.mtm2.jtraxx.domain.track.TrackBoxObjectType.TYPE_CHECKPOINT;
import static com.mtm2.jtraxx.domain.track.TrackBoxObjectType.TYPE_CRUSH;
import static com.mtm2.jtraxx.domain.track.TrackBoxObjectType.TYPE_RAMP;

import com.mtm2.jtraxx.domain.track.TrackBox;
import com.mtm2.jtraxx.domain.track.TrackDocument;
import com.mtm2.jtraxx.domain.track.TrackModel;
import com.mtm2.jtraxx.domain.track.TrackTerrain;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * The object tools of TraxxViewEdit.cpp.
 *
 * <p>An object's height is kept above the ground in whole steps with a fraction of 256ths; its position holds the
 * ground's height plus the whole steps. Angles are radians.
 */
public final class ObjectEditService {
    public static final int MAX_OBJECTS = 541;
    private static final int MAX_HEIGHT_ABOVE_GROUND = 500;

    private final ClipboardService clipboard = new ClipboardService();

    /** Adds a default object on the ground, or returns null when the track holds no more. */
    public TrackBox insert(TrackDocument document, int x, int y) {
        if (document.getBoxes().size() >= MAX_OBJECTS) {
            return null;
        }
        TrackBox box = new TrackBox();
        // A new TrackBox has -1, for the games without checkpoints; a new object in Traxx has 0.
        box.setCheckpointSequence(0);
        place(document.getTerrain(), box, x, y);
        document.getBoxes().add(box);
        return box;
    }

    /**
     * Adds a copy of an object at another place; null when the track holds no more. One over the limit of its type
     * becomes a Default object: compare the types to tell.
     */
    public TrackBox paste(TrackDocument document, TrackBox copied, int x, int y) {
        if (document.getBoxes().size() >= MAX_OBJECTS) {
            return null;
        }
        TrackBox box = clipboard.copyBox(copied);
        if (ObjectTypeLimits.refusal(document, null, box.getType()) != null) {
            box.setType(0);
        }
        if (box.getType() == TYPE_CHECKPOINT) {
            // Traxx keeps the copied number, so that two checkpoints share it. Here the copy becomes the last one.
            box.setCheckpointSequence(ObjectTypeLimits.count(document, null, TYPE_CHECKPOINT));
        }
        place(document.getTerrain(), box, x, y);
        document.getBoxes().add(box);
        return box;
    }

    /** Moves an object, keeping its height above the ground. */
    public void place(TrackTerrain terrain, TrackBox box, int x, int y) {
        box.setPosition(new int[] {x, y, terrain.interpolateHeightAt(x, y) + box.getHeightAboveGround()});
    }

    /** As {@link #place}. Traxx's keys leave the height as it was, so that the object sinks or floats. */
    public void move(TrackTerrain terrain, TrackBox box, int dx, int dy) {
        int last = terrain.getGridSize() * 64 - 1;
        place(terrain, box,
                Math.max(0, Math.min(last, box.getPosition()[0] + dx)),
                Math.max(0, Math.min(last, box.getPosition()[1] + dy)));
    }

    /** @param hundredths of a step */
    public void raise(TrackTerrain terrain, TrackBox box, int hundredths) {
        int change = (int) (256f * (hundredths / 100f));
        setHeightAboveGround(terrain, box, 256 * box.getHeightAboveGround() + box.getzFraction() + change);
    }

    /** @param height above the ground in 256ths of a step */
    public void setHeightAboveGround(TrackTerrain terrain, TrackBox box, int height) {
        height = Math.min(256 * MAX_HEIGHT_ABOVE_GROUND, height);
        box.setHeightAboveGround(height >> 8);
        box.setzFraction((short) (height & 255));
        place(terrain, box, box.getPosition()[0], box.getPosition()[1]);
    }

    public void resize(TrackBox box, int width, int length, int height) {
        box.setWidth(Math.max(1, box.getWidth() + width));
        box.setLength(Math.max(1, box.getLength() + length));
        box.setHeight(Math.max(0, box.getHeight() + height));
    }

    /** @param radians added to the heading, which stays within one turn */
    public void rotate(TrackBox box, double radians) {
        double turn = 2 * Math.PI;
        double heading = (box.getPsi() + radians) % turn;
        box.setPsi((float) (heading < 0 ? heading + turn : heading));
    }

    /** Tilts an object by hundredths of a degree. */
    public void tilt(TrackBox box, int phi, int theta) {
        box.setPhi(tilted(box.getPhi(), phi));
        box.setTheta(tilted(box.getTheta(), theta));
    }

    private static float tilted(float radians, int hundredths) {
        double degrees = Math.floor(Math.toDegrees(radians) * 100000 + 0.5) / 100000 + hundredths / 100.0;
        degrees = degrees < 0 ? degrees + 360 : degrees >= 360 ? degrees - 360 : degrees;
        return (float) Math.toRadians(degrees);
    }

    /**
     * Gives an object a model and stands it on the ground by its lowest point. An animated model on a top-crush object
     * becomes its crushable part.
     *
     * @return false for a ramp, which takes no model
     */
    public boolean setModel(TrackTerrain terrain, TrackBox box, TrackModel model) {
        if (box.getType() == TYPE_RAMP) {
            return false;
        }
        String title = TrackDocument.modelBasenameKey(model.getName());
        if (box.getType() == TYPE_CRUSH && !model.getFrameModelNames().isEmpty()) {
            box.setCrushName(title);
            return true;
        }
        box.setModelName(title);
        setHeightAboveGround(terrain, box, -model.getBaseZ());
        return true;
    }

    /**
     * Changes what an object is. When the track already has the most of that type allowed, it becomes a Default object
     * and the message to show is returned; otherwise null.
     */
    public String setType(TrackDocument document, TrackBox box, int type) {
        String refusal = ObjectTypeLimits.refusal(document, box, type);
        if (refusal != null) {
            type = 0;
        }
        if (type == TYPE_RAMP) {
            box.setModelName(null);
        }
        if (type != TYPE_CRUSH) {
            box.setCrushName(null);
        }
        box.setType(type);
        return refusal;
    }

    /**
     * Gives a checkpoint its number. The others make room, all are renumbered from 0 without gaps, and they are put in
     * that order among the places checkpoints hold in the list.
     */
    public void setCheckpointNumber(TrackDocument document, TrackBox checkpoint, int number) {
        List<TrackBox> boxes = document.getBoxes();
        List<TrackBox> checkpoints = new ArrayList<>();
        checkpoints.add(checkpoint);
        for (TrackBox box : boxes) {
            if (box != checkpoint && box.getType() == TYPE_CHECKPOINT) {
                if (box.getCheckpointSequence() >= number) {
                    box.setCheckpointSequence(box.getCheckpointSequence() + 1);
                }
                checkpoints.add(box);
            }
        }
        checkpoint.setCheckpointSequence(number);
        checkpoints.sort(Comparator.comparingInt(TrackBox::getCheckpointSequence));
        int next = 0;
        for (int i = 0; i < boxes.size(); i++) {
            if (boxes.get(i).getType() == TYPE_CHECKPOINT) {
                TrackBox box = checkpoints.get(next);
                box.setCheckpointSequence(next++);
                boxes.set(i, box);
            }
        }
    }
}
