package com.mtm2.jtraxx.domain.track;

/**
 * Human-readable names for stock MTM2 music and sound assets.
 * Index values match the ambient-sound slot numbers used in SIT files.
 */
public final class StockAssetNames {

    /** Nine stock music tracks, indexed 0–8. */
    public static final String[] MUSIC = {
        "AZTEC",
        "BREAK",
        "FARM",
        "GRAVEX",
        "ROCKX",
        "SCRAP",
        "SPLASH",
        "SURF",
        "VOODOO",
    };

    /** Continuous (looping) ambient sound effect names. */
    public static final String[] SOUNDS_CONTINUOUS = {
        "BEEHIVE",
        "BIRDS",
        "BLIMP",
        "BUBBLES",
        "CAMPFIRE",
        "CRICKETS",
        "DRONE",
        "FOUNTAIN",
        "FROGS",
        "INSECTS",
        "STREAM",
        "WATERFALL",
        "WIND",
    };

    /** Discrete (one-shot) sound effect names. */
    public static final String[] SOUNDS_DISCRETE = {
        "BELL",
        "BOMB",
        "BOUNCE",
        "CANNON",
        "CLICK",
        "CRASH",
        "EXPLOSION",
        "HORN",
        "RICOCHET",
        "SCREAM",
        "SPLASH",
        "SQUEAL",
        "THUNDER",
    };

    private StockAssetNames() {
    }

    /**
     * Returns the display name for a music slot index, or a numeric fallback if out of range.
     * Slot 0 = AZTEC … Slot 8 = VOODOO; slot 14 is the default "no music" value.
     */
    public static String musicName(int index) {
        if (index >= 0 && index < MUSIC.length) {
            return MUSIC[index];
        }
        return index == 14 ? "None" : "Slot " + index;
    }
}
