package com.mtm2.jtraxx.io.tex;

import com.mtm2.jtraxx.app.LoadProgressListener;
import com.mtm2.jtraxx.domain.track.TrackDocument;
import com.mtm2.jtraxx.domain.track.TrackTexture;
import com.mtm2.jtraxx.io.pod.PodArchiveGroup;
import java.util.List;
import openphotex.mtm.SitFile;

/** Loads a {@code .TEX} texture list and the {@code .TTY} surface types beside it. */
public final class TexTextureListLoader {
    private final LoadProgressListener progressListener;

    public TexTextureListLoader(LoadProgressListener progressListener) {
        this.progressListener = progressListener != null ? progressListener : LoadProgressListener.NONE;
    }

    /** One texture per line, repeated names included: the terrain's texture words are line numbers. */
    public void load(TrackDocument document, PodArchiveGroup group, String texName) {
        group.findIn("DATA", texName).ifPresent(bytes -> {
            List<String> names = SitFile.parseTexList(bytes);
            for (int i = 0; i < names.size(); i++) {
                progressListener.onProgress("Loading texture " + names.get(i), 30 + 22 * i / names.size());
                document.getTextures().add(ArchiveTextures.load(document, group, names.get(i)));
            }
        });
        int dot = texName.lastIndexOf('.');
        if (dot >= 0) {
            group.findIn("DATA", texName.substring(0, dot) + ".TTY").ifPresent(bytes -> applyTypes(document, bytes));
        }
    }

    /** Entries for textures the track does not have are left out, as Traxx does. */
    public static void applyTypes(TrackDocument document, byte[] tty) {
        for (SitFile.TtyEntry entry : SitFile.parseTty(tty)) {
            TrackTexture texture = ArchiveTextures.find(document.getTextures(), entry.name());
            if (texture != null) {
                texture.setType((int) entry.type());
                texture.setDepth((int) entry.depth());
            }
        }
    }
}
