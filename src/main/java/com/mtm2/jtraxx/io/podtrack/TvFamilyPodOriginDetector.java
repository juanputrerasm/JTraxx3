package com.mtm2.jtraxx.io.podtrack;

import com.mtm2.jtraxx.domain.track.TrackDocument;
import com.mtm2.jtraxx.io.pod.PodArchive;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

/**
 * Classifies TV-family track data as either {@link TrackDocument.TrackOrigin#TERMINAL_VELOCITY} (Terminal Velocity and
 * Fury³) or {@link TrackDocument.TrackOrigin#HELLBENDER} using only the POD byte stream (catalogued
 * entry payloads).
 *
 * <p>Retail TV and Fury³ master PODs are not meaningfully different as containers: the same TRI layout, and neither
 * ships Hellbender’s ground-box layer files ({@code .RA0}/{@code .RA1}/{@code .CL0}), {@code .GLT} resources, or
 * {@code !New ground additions} LVL sections. Those features appear in Hellbender (e.g. {@code GAME.POD}).
 */
public final class TvFamilyPodOriginDetector {

    private static final byte[] NEW_GROUND_ADDITIONS = "!New ground additions".getBytes(StandardCharsets.ISO_8859_1);

    private TvFamilyPodOriginDetector() {}

    /**
     * Returns {@link TrackDocument.TrackOrigin#HELLBENDER} if the archive contains Hellbender-specific assets or LVL
     * markers; otherwise {@link TrackDocument.TrackOrigin#TERMINAL_VELOCITY} (Terminal Velocity and Fury³ are not
     * distinguished from POD contents alone).
     */
    public static TrackDocument.TrackOrigin fromPodArchive(PodArchive pod) {
        if (pod == null) {
            return TrackDocument.TrackOrigin.TERMINAL_VELOCITY;
        }
        if (isHellbenderPod(pod)) {
            return TrackDocument.TrackOrigin.HELLBENDER;
        }
        return TrackDocument.TrackOrigin.TERMINAL_VELOCITY;
    }

    private static boolean isHellbenderPod(PodArchive pod) {
        int ra0 = 0;
        int ra1 = 0;
        int cl0 = 0;
        for (PodArchive.Entry e : pod.getEntries()) {
            String n = e.name();
            if (n == null || n.isEmpty()) {
                continue;
            }
            String u = n.toUpperCase(Locale.ROOT);
            if (u.endsWith(".GLT")) {
                return true;
            }
            if (u.endsWith(".RA0")) {
                ra0++;
            } else if (u.endsWith(".RA1")) {
                ra1++;
            } else if (u.endsWith(".CL0")) {
                cl0++;
            }
            if (u.endsWith(".LVL") && lvlHasNewGroundAdditions(pod, e)) {
                return true;
            }
        }
        return ra0 > 0 && ra1 > 0 && cl0 > 0;
    }

    private static boolean lvlHasNewGroundAdditions(PodArchive pod, PodArchive.Entry lvl) {
        byte[] data = pod.getEntryBytes(lvl);
        return indexOf(data, NEW_GROUND_ADDITIONS) >= 0;
    }

    private static int indexOf(byte[] data, byte[] needle) {
        if (needle.length == 0 || data.length < needle.length) {
            return -1;
        }
        outer:
        for (int i = 0; i <= data.length - needle.length; i++) {
            for (int j = 0; j < needle.length; j++) {
                if (data[i + j] != needle[j]) {
                    continue outer;
                }
            }
            return i;
        }
        return -1;
    }
}
