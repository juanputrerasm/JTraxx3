package com.mtm2.jtraxx.io.tex;

import com.mtm2.jtraxx.app.LoadProgressListener;
import com.mtm2.jtraxx.domain.track.TrackDocument;
import com.mtm2.jtraxx.domain.track.TrackTexture;
import com.mtm2.jtraxx.domain.track.TexturePaletteRemapper;
import com.mtm2.jtraxx.io.pod.PodArchive;
import com.mtm2.jtraxx.io.pod.PodArchiveGroup;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * Loads legacy TEX texture lists and hydrates terrain textures from archive assets.
 */
public final class TexTextureListLoader {
    private final LoadProgressListener progressListener;

    public TexTextureListLoader() {
        this(LoadProgressListener.NONE);
    }

    public TexTextureListLoader(LoadProgressListener progressListener) {
        this.progressListener = progressListener != null ? progressListener : LoadProgressListener.NONE;
    }

    public void load(TrackDocument document, PodArchive archive, PodArchive.Entry texEntry) {
        load(document, PodArchiveGroup.single(archive), new PodArchiveGroup.Resolved(archive, texEntry));
    }

    public void load(TrackDocument document, PodArchiveGroup group, PodArchiveGroup.Resolved texRef) {
        load(document, group, texRef, false);
    }

    public void loadPreservingTextureSlots(TrackDocument document, PodArchiveGroup group, PodArchiveGroup.Resolved texRef) {
        load(document, group, texRef, true);
    }

    private void load(
            TrackDocument document,
            PodArchiveGroup group,
            PodArchiveGroup.Resolved texRef,
            boolean preserveTextureSlots) {
        List<String> lines = toLines(group.readBytes(texRef));
        int textureCount = parseInt(lines.isEmpty() ? "0" : lines.get(0), 0);
        for (int i = 0; i < textureCount && i + 1 < lines.size(); i++) {
            String textureName = upper(lines.get(i + 1));
            progress("Loading texture " + textureName, scaleProgress(i, textureCount, 30, 52));
            TrackTexture texture = preserveTextureSlots
                    ? appendTextureSlot(document.getTextures(), textureName)
                    : findOrCreateTexture(document.getTextures(), textureName);
            resolveAsset(group, textureName).ifPresent(res -> {
                texture.setName(res.entry().name());
                texture.setData(group.readBytes(res));
                if (res.entry().length() == 4096) {
                    texture.setWidth(64);
                    texture.setHeight(64);
                } else if (res.entry().length() == 65536) {
                    texture.setWidth(256);
                    texture.setHeight(256);
                }
                TexturePaletteRemapper.remapTexturePixelsToTrackPalette(
                        document,
                        texture,
                        resolveTexturePalette(group, texture.getName()));
            });
        }
    }

    private TrackTexture appendTextureSlot(List<TrackTexture> textures, String textureName) {
        TrackTexture texture = new TrackTexture();
        texture.setName(textureName);
        textures.add(texture);
        return texture;
    }

    private byte[] resolveTexturePalette(PodArchiveGroup group, String textureName) {
        String actName = replaceExtension(textureName, ".ACT");
        return resolveAsset(group, actName)
                .map(group::readBytes)
                .orElseGet(TexturePaletteRemapper::defaultTexturePalette);
    }

    private Optional<PodArchiveGroup.Resolved> resolveAsset(PodArchiveGroup group, String title) {
        return group.locateAsset(upper(title));
    }

    private TrackTexture findOrCreateTexture(List<TrackTexture> textures, String textureName) {
        String normalizedName = normalizeResourceKey(textureName);
        for (TrackTexture texture : textures) {
            if (normalizeResourceKey(texture.getName()).equals(normalizedName)) {
                return texture;
            }
        }
        TrackTexture texture = new TrackTexture();
        texture.setName(textureName);
        textures.add(texture);
        return texture;
    }

    private List<String> toLines(byte[] data) {
        String text = new String(data, StandardCharsets.ISO_8859_1);
        String[] rawLines = text.replace("\r\n", "\n").replace('\r', '\n').split("\n");
        List<String> lines = new ArrayList<>(rawLines.length);
        for (String line : rawLines) {
            String trimmed = line.trim();
            if (!trimmed.isEmpty()) {
                lines.add(trimmed);
            }
        }
        return lines;
    }

    private int parseInt(String value, int fallback) {
        try {
            return Integer.parseInt(value.trim());
        } catch (NumberFormatException ex) {
            return fallback;
        }
    }

    private String replaceExtension(String value, String newExtension) {
        String upper = upper(value);
        int dot = upper.lastIndexOf('.');
        return dot >= 0 ? upper.substring(0, dot) + newExtension : upper + newExtension;
    }

    private String normalizeResourceKey(String value) {
        String upper = upper(value);
        int slash = Math.max(upper.lastIndexOf('/'), upper.lastIndexOf('\\'));
        return slash >= 0 ? upper.substring(slash + 1) : upper;
    }

    private String upper(String value) {
        return value == null ? "" : value.trim().toUpperCase(Locale.ROOT);
    }

    private void progress(String message, int percent) {
        progressListener.onProgress(message, percent);
    }

    private static int scaleProgress(int index, int total, int start, int end) {
        if (total <= 1) {
            return end;
        }
        return start + Math.round((index / (float) (total - 1)) * (end - start));
    }
}

