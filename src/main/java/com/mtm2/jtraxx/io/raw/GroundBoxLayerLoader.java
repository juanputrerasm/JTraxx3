package com.mtm2.jtraxx.io.raw;

import com.mtm2.jtraxx.app.LoadProgressListener;
import com.mtm2.jtraxx.domain.track.TrackDocument;
import com.mtm2.jtraxx.domain.track.TrackGroundBox;
import com.mtm2.jtraxx.io.pod.PodArchive;
import com.mtm2.jtraxx.io.pod.PodArchiveGroup;
import java.util.Locale;
import java.util.Optional;

/**
 * Loads MTM ground-box layers from companion RA0, RA1, and CL0 resources.
 */
public final class GroundBoxLayerLoader {
    private final LoadProgressListener progressListener;

    public GroundBoxLayerLoader() {
        this(LoadProgressListener.NONE);
    }

    public GroundBoxLayerLoader(LoadProgressListener progressListener) {
        this.progressListener = progressListener != null ? progressListener : LoadProgressListener.NONE;
    }

    public void load(TrackDocument document, PodArchive archive, String rawName) {
        load(document, PodArchiveGroup.single(archive), rawName);
    }

    public void load(TrackDocument document, PodArchiveGroup group, String rawName) {
        progress("Reading ground box layers", 42);
        String ra0Name = replaceExtension(rawName, ".RA0");
        String ra1Name = replaceExtension(rawName, ".RA1");
        String cl0Name = replaceExtension(rawName, ".CL0");

        Optional<PodArchiveGroup.Resolved> ra0Entry = resolveAsset(group, ra0Name);
        Optional<PodArchiveGroup.Resolved> ra1Entry = resolveAsset(group, ra1Name);
        Optional<PodArchiveGroup.Resolved> cl0Entry = resolveAsset(group, cl0Name);
        if (ra0Entry.isEmpty() || ra1Entry.isEmpty() || cl0Entry.isEmpty()) {
            return;
        }

        byte[] ra0 = group.readBytes(ra0Entry.get());
        byte[] ra1 = group.readBytes(ra1Entry.get());
        byte[] cl0 = group.readBytes(cl0Entry.get());
        int grid = document.getTerrain().getGridSize();
        int cells = grid * grid;
        if (ra0.length < cells || ra1.length < cells || cl0.length < cells * 12L) {
            return;
        }

        document.setRa0(ra0);
        document.setRa1(ra1);
        document.getGroundBoxes().clear();

        for (int y = 0; y < grid; y++) {
            if ((y & 31) == 0) {
                progress("Building ground boxes", 43 + Math.round((y / (float) Math.max(1, grid - 1)) * 7.0f));
            }
            for (int x = 0; x < grid; x++) {
                int index = x + y * grid;
                int upper = Byte.toUnsignedInt(ra1[index]);
                if (upper < 1) {
                    continue;
                }

                TrackGroundBox groundBox = new TrackGroundBox();
                groundBox.setX(x);
                groundBox.setY(y);
                groundBox.setWidth(1);
                groundBox.setHeight(1);
                groundBox.setLower(Byte.toUnsignedInt(ra0[index]));
                groundBox.setUpper(upper);
                groundBox.setMidX((x << 6) + 32);
                groundBox.setMidY((y << 6) + 32);
                groundBox.setMidZ((groundBox.getLower() + groundBox.getUpper()) >> 1);

                int[] faceTexture = new int[6];
                int cl0Offset = index * 12;
                for (int face = 0; face < faceTexture.length; face++) {
                    int offset = cl0Offset + face * 2;
                    faceTexture[face] = Byte.toUnsignedInt(cl0[offset]) | (Byte.toUnsignedInt(cl0[offset + 1]) << 8);
                }
                groundBox.setFaceTexture(faceTexture);
                document.getGroundBoxes().add(groundBox);
            }
        }
    }

    private Optional<PodArchiveGroup.Resolved> resolveAsset(PodArchiveGroup group, String title) {
        return group.locateAsset(upper(title));
    }

    private String replaceExtension(String value, String newExtension) {
        int dot = value.lastIndexOf('.');
        String base = dot >= 0 ? value.substring(0, dot) : value;
        return base + newExtension;
    }

    private String upper(String value) {
        return value == null ? "" : value.trim().toUpperCase(Locale.ROOT);
    }

    private void progress(String message, int percent) {
        progressListener.onProgress(message, percent);
    }
}

