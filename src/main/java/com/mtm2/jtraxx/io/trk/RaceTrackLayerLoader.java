package com.mtm2.jtraxx.io.trk;

import com.mtm2.jtraxx.domain.track.TrackDocument;
import com.mtm2.jtraxx.domain.track.TrackTexture;
import com.mtm2.jtraxx.io.pod.PodArchiveGroup;
import com.mtm2.jtraxx.io.tex.ArchiveTextures;
import openphotex.cpr.CprTrack;

/** Loads the road of a CART Precision Racing track, the {@code .TRK} and {@code .TTX} beside its terrain. */
public final class RaceTrackLayerLoader {
    private RaceTrackLayerLoader() {
    }

    public static void load(TrackDocument document, PodArchiveGroup group, String rawName) {
        int dot = rawName.lastIndexOf('.');
        String stem = dot >= 0 ? rawName.substring(0, dot) : rawName;
        CprTrack.CprTrk road = group.findIn("DATA", stem + ".TRK").map(CprTrack::parseCprTrk).orElse(null);
        if (road == null) {
            return;
        }
        document.getRaceTrackSurfaces().addAll(road.surfaces());
        group.findIn("DATA", stem + ".TTX").ifPresent(bytes -> {
            for (CprTrack.CprTtxEntry entry : CprTrack.parseCprTtx(bytes)) {
                TrackTexture texture = ArchiveTextures.load(document, group, entry.name());
                texture.setType((int) entry.flags());
                document.getRaceTrackTextures().add(texture);
            }
        });
    }
}
