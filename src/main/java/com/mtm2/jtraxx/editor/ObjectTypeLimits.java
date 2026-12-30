package com.mtm2.jtraxx.editor;

import com.mtm2.jtraxx.domain.track.TrackBox;
import com.mtm2.jtraxx.domain.track.TrackBoxObjectType;
import com.mtm2.jtraxx.domain.track.TrackDocument;
import java.util.Map;

/** How many objects of a type one track may hold, as Traxx 1.5.12 enforces it. */
final class ObjectTypeLimits {
    private static final int TYPE_MOVING = 10;

    private record Limit(int most, String name) {
    }

    private static final Map<Integer, Limit> LIMITS = Map.of(
            TrackBoxObjectType.TYPE_CHECKPOINT, new Limit(20, "Checkpoints"),
            TrackBoxObjectType.TYPE_RAMP, new Limit(10, "Ramps"),
            TrackBoxObjectType.TYPE_CRUSH, new Limit(10, "Top-Crush"),
            TYPE_MOVING, new Limit(48, "Moving objects"));

    private ObjectTypeLimits() {
    }

    /** The message to show when the track cannot take another object of a type, or null when it can. */
    static String refusal(TrackDocument document, TrackBox except, int type) {
        Limit limit = LIMITS.get(type);
        return limit == null || count(document, except, type) < limit.most()
                ? null : "Max. " + limit.most() + " " + limit.name() + "!";
    }

    static int count(TrackDocument document, TrackBox except, int type) {
        return (int) document.getBoxes().stream().filter(box -> box != except && box.getType() == type).count();
    }
}
