package com.mtm2.jtraxx.domain.track;

/**
 * Legacy Traxx object (box) types: combo indices 0–11 match stored {@link TrackBox#getType()};
 * {@link #TYPE_RAMP} and {@link #TYPE_CRUSH} use combo indices 12 and 13 (see {@code ObjectPropertiesDlg} / {@code TraxxViewEdit}).
 */
public final class TrackBoxObjectType {

    public static final int TYPE_CRUSH = 98;
    public static final int TYPE_RAMP = 99;
    public static final int TYPE_CHECKPOINT = 6;
    public static final int TYPE_NO_COLLIDE = 7;
    public static final int TYPE_NO_COLLIDE_FACING = 8;

    private static final String[] COMBO_LABELS = {
        "Default",
        "Sign",
        "Barricade",
        "Tree",
        "Cone",
        "Vehicle",
        "Checkpoint",
        "No collide",
        "No collide (facing)",
        "Collide (facing)",
        "Moving",
        "Post",
        "Ramp",
        "Top-Crush",
    };

    private TrackBoxObjectType() {
    }

    public static String[] comboLabels() {
        return COMBO_LABELS.clone();
    }

    public static int comboCount() {
        return COMBO_LABELS.length;
    }

    /** User-visible name for a value stored in {@link TrackBox#setType(int)}. */
    public static String label(int storedType) {
        if (storedType == TYPE_RAMP) {
            return "Ramp";
        }
        if (storedType == TYPE_CRUSH) {
            return "Top-Crush";
        }
        if (storedType >= 0 && storedType < 12) {
            return COMBO_LABELS[storedType];
        }
        return "Type " + storedType;
    }

    public static int comboIndexToStoredType(int comboIndex) {
        if (comboIndex == 12) {
            return TYPE_RAMP;
        }
        if (comboIndex == 13) {
            return TYPE_CRUSH;
        }
        if (comboIndex >= 0 && comboIndex <= 11) {
            return comboIndex;
        }
        return 0;
    }

    public static int storedTypeToComboIndex(int storedType) {
        if (storedType == TYPE_RAMP) {
            return 12;
        }
        if (storedType == TYPE_CRUSH) {
            return 13;
        }
        if (storedType >= 0 && storedType <= 11) {
            return storedType;
        }
        return 0;
    }
}
