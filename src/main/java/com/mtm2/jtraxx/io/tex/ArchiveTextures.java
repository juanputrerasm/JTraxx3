package com.mtm2.jtraxx.io.tex;

import com.mtm2.jtraxx.domain.track.TexturePaletteRemapper;
import com.mtm2.jtraxx.domain.track.TrackDocument;
import com.mtm2.jtraxx.domain.track.TrackDocument.TrackOrigin;
import com.mtm2.jtraxx.domain.track.TrackTexture;
import com.mtm2.jtraxx.io.pod.PodArchiveGroup;
import java.util.List;

/** Fills textures from the {@code .RAW} and {@code .ACT} files of an archive. */
public final class ArchiveTextures {
    private ArchiveTextures() {
    }

    /** A texture named {@code name}, with its picture when the archives have one. */
    public static TrackTexture load(TrackDocument document, PodArchiveGroup group, String name) {
        TrackTexture texture = new TrackTexture();
        texture.setName(name);
        texture.setWidth(64);
        texture.setHeight(64);
        group.locateIn("ART", name).ifPresent(found -> {
            String path = found.entry().name();
            texture.setName(path);
            int dot = path.lastIndexOf('.');
            byte[] palette = dot < 0 ? null : group.find(path.substring(0, dot) + ".ACT").orElse(null);
            // Many pictures of the flight games have no palette file: they are drawn in the level's colours.
            boolean flight = document.getTrackOrigin() == TrackOrigin.TERMINAL_VELOCITY || document.getTrackOrigin() == TrackOrigin.HELLBENDER;
            if (palette == null && flight) {
                palette = document.getPalette().getActData();
            }
            TexturePaletteRemapper.setPicture(document, texture, group.readBytes(found), palette);
        });
        return texture;
    }

    /** Adds the model texture {@code name} unless the track has it. */
    public static void addModelTexture(TrackDocument document, PodArchiveGroup group, String name) {
        if (name == null || name.isBlank() || find(document.getModelTextures(), name) != null) {
            return;
        }
        TrackTexture texture = load(document, group, name);
        texture.setModelTexture(true);
        document.getModelTextures().add(texture);
    }

    /** The first texture with this file name, or null. */
    public static TrackTexture find(List<TrackTexture> textures, String name) {
        String key = TrackDocument.modelBasenameKey(name);
        for (TrackTexture texture : textures) {
            if (TrackDocument.modelBasenameKey(texture.getName()).equals(key)) {
                return texture;
            }
        }
        return null;
    }
}
