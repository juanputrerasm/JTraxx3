package com.mtm2.jtraxx.io.sit;

import com.mtm2.jtraxx.domain.track.TrackDocument.TrackOrigin;

/** The game of a track that is stored as Traxx data inside a {@code .SIT}. */
public final class SitTrackOriginDetector {
    private SitTrackOriginDetector() {
    }

    /** {@code TRAXXV1} is for MTM1 and {@code TRAXXV2} for MTM2. */
    public static TrackOrigin fromEmbeddedTraxxMagic(byte[] bytes, int offset) {
        byte[] magic = {'T', 'R', 'A', 'X', 'X', 'V'};
        if (bytes == null || offset < 0 || offset + magic.length >= bytes.length) {
            return TrackOrigin.UNKNOWN;
        }
        for (int i = 0; i < magic.length; i++) {
            if (bytes[offset + i] != magic[i]) {
                return TrackOrigin.UNKNOWN;
            }
        }
        return switch (bytes[offset + magic.length]) {
            case '1' -> TrackOrigin.MTM1;
            case '2' -> TrackOrigin.MTM2;
            default -> TrackOrigin.UNKNOWN;
        };
    }
}
