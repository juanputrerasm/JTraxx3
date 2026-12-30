package com.mtm2.jtraxx.editor;

import com.mtm2.jtraxx.domain.track.TrackBox;
import com.mtm2.jtraxx.domain.track.TrackDocument;
import com.mtm2.jtraxx.domain.track.TrackSound;
import com.mtm2.jtraxx.io.stock.StockAssets;
import java.util.Locale;

/** The two sounds of an object: one that plays all the time and one for when it is hit. */
public final class SoundService {
    public static final String NONE = "NULL.WAV";
    private static final int CONTINUOUS = 1;
    private static final int MAX_SOUNDS = 256;

    private SoundService() {
    }

    /**
     * Gives an object a sound of the game or one of the track's own, whose file is added to the track.
     *
     * @param name with or without an extension; empty for no sound
     * @param wave the {@code .WAV} of a sound that may not be in the track yet; null when none was chosen
     * @return a message to show when the object got no sound, or null
     */
    public static String assign(TrackDocument document, TrackBox box, boolean continuous, String name, byte[] wave) {
        String file = fileName(name);
        String refusal = null;
        if (!isStock(file)) {
            TrackSound loaded = find(document, file);
            if (loaded != null && (loaded.getFlags() & CONTINUOUS) != 0 != continuous) {
                file = NONE;
                refusal = (continuous
                        ? "Continuous sound already loaded as impact sound."
                        : "Impact sound already loaded as continuous sound.")
                        + "\nSounds can only be used as one or the other.";
            } else if (loaded == null && wave != null && document.getSounds().size() < MAX_SOUNDS) {
                TrackSound sound = new TrackSound();
                sound.setName("SOUND\\" + file);
                sound.setData(wave);
                sound.setFlags(continuous ? CONTINUOUS : 0);
                document.getSounds().add(sound);
            }
        }
        if (continuous) {
            box.setSoundContinuous(file);
        } else {
            box.setSoundImpact(file);
        }
        return refusal;
    }

    /** Eight upper-case letters at most and {@code .WAV}. */
    static String fileName(String name) {
        String stem = title(name);
        return stem.isEmpty() ? NONE : stem.substring(0, Math.min(8, stem.length())) + ".WAV";
    }

    /** A sound's name without its extension, in upper case; empty for none. */
    public static String title(String name) {
        String stem = name == null ? "" : name.trim().toUpperCase(Locale.ROOT);
        int dot = stem.indexOf('.');
        return dot < 0 ? stem : stem.substring(0, dot);
    }

    private static boolean isStock(String file) {
        String stem = title(file);
        return StockAssets.impactSounds().stream().anyMatch(sound -> sound.name().equalsIgnoreCase(stem))
                || StockAssets.continuousSounds().stream().anyMatch(sound -> sound.name().equalsIgnoreCase(stem));
    }

    private static TrackSound find(TrackDocument document, String file) {
        return document.getSounds().stream()
                .filter(sound -> TrackDocument.modelBasenameKey(sound.getName()).equals(file)).findFirst().orElse(null);
    }
}
