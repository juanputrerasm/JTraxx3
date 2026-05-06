package com.mtm2.jtraxx.io.podtrack;

import com.mtm2.jtraxx.app.LoadProgressListener;
import com.mtm2.jtraxx.domain.track.TrackDocument;
import com.mtm2.jtraxx.domain.track.TrackModel;
import com.mtm2.jtraxx.domain.track.TrackTexture;
import com.mtm2.jtraxx.domain.track.TexturePaletteRemapper;
import com.mtm2.jtraxx.io.bin.TrackModelBinDecoder;
import com.mtm2.jtraxx.io.pod.PodArchive;
import com.mtm2.jtraxx.io.pod.PodArchiveGroup;
import java.io.IOException;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * Resolves model and texture assets referenced from POD archives: finds {@code .BIN} / RAW entries, decodes geometry
 * with {@link TrackModelBinDecoder}, and fills {@link TrackTexture} slots in {@code modelTextures} with optional
 * {@link TexturePaletteRemapper} using companion {@code .ACT} palettes when present.
 */
public final class PodModelAssetLoader {
    private final LoadProgressListener progressListener;
    private final TrackModelBinDecoder modelDecoder;

    public PodModelAssetLoader(LoadProgressListener progressListener, TrackModelBinDecoder modelDecoder) {
        this.progressListener = progressListener != null ? progressListener : LoadProgressListener.NONE;
        this.modelDecoder = modelDecoder != null ? modelDecoder : new TrackModelBinDecoder();
    }

    /**
     * Locates or creates a {@link TrackModel} by {@code requestedName}, pulls POD entry bytes, runs BIN decode, and
     * registers referenced model textures from polygon/animated texture names.
     */
    public TrackModel hydrateModelStub(
            TrackDocument document,
            PodArchive archive,
            String requestedName,
            boolean backdrop) {
        progress((backdrop ? "Loading backdrop model " : "Loading model ") + requestedName, backdrop ? 93 : 76);
        TrackModel model = findOrCreateModel(document, requestedName);
        resolveByTitle(archive, requestedName).ifPresent(entry -> {
            String canonical = TrackDocument.modelBasenameKey(entry.name());
            model.setName(canonical.isBlank() ? entry.name() : canonical);
            model.setData(archive.getEntryBytes(entry));
            try {
                modelDecoder.decodeInto(model);
                registerModelTextureReferences(document, archive, model);
            } catch (IOException ex) {
                throw new IllegalStateException("Failed to decode model " + entry.name(), ex);
            }
        });
        model.setBackdrop(backdrop);
        return model;
    }

    /** Loads RAW/ACT-backed textures for every polygon and animated texture name on a single-POD model. */
    public void registerModelTextureReferences(TrackDocument document, PodArchive archive, TrackModel model) {
        for (var polygon : model.getPolygons()) {
            if (polygon.textureName() != null && !polygon.textureName().isBlank()) {
                hydrateModelTexture(document, archive, polygon.textureName());
            }
        }
        for (String animatedTextureName : model.getAnimatedTextureNames()) {
            if (!animatedTextureName.isBlank()) {
                hydrateModelTexture(document, archive, animatedTextureName);
            }
        }
    }

    /** Same as {@link #registerModelTextureReferences(TrackDocument, PodArchive, TrackModel)} for multi-POD groups. */
    public void registerModelTextureReferences(TrackDocument document, PodArchiveGroup group, TrackModel model) {
        for (var polygon : model.getPolygons()) {
            if (polygon.textureName() != null && !polygon.textureName().isBlank()) {
                hydrateModelTexture(document, group, polygon.textureName());
            }
        }
        for (String animatedTextureName : model.getAnimatedTextureNames()) {
            if (!animatedTextureName.isBlank()) {
                hydrateModelTexture(document, group, animatedTextureName);
            }
        }
    }

    private void hydrateModelTexture(TrackDocument document, PodArchive archive, String requestedName) {
        TrackTexture texture = findOrCreateTexture(document.getModelTextures(), upper(requestedName));
        resolveByTitle(archive, requestedName).ifPresent(entry -> {
            texture.setName(entry.name());
            texture.setData(archive.getEntryBytes(entry));
            applyTextureSize(texture, entry.length());
            TexturePaletteRemapper.remapTexturePixelsToTrackPalette(
                    document,
                    texture,
                    resolveTexturePalette(archive, texture.getName()));
        });
    }

    private void hydrateModelTexture(TrackDocument document, PodArchiveGroup group, String requestedName) {
        TrackTexture texture = findOrCreateTexture(document.getModelTextures(), upper(requestedName));
        resolveAsset(group, requestedName).ifPresent(res -> {
            texture.setName(res.entry().name());
            texture.setData(group.readBytes(res));
            applyTextureSize(texture, res.entry().length());
            TexturePaletteRemapper.remapTexturePixelsToTrackPalette(
                    document,
                    texture,
                    resolveTexturePalette(group, texture.getName()));
        });
    }

    private void applyTextureSize(TrackTexture texture, long length) {
        if (length == 4096) {
            texture.setWidth(64);
            texture.setHeight(64);
        } else if (length == 65536) {
            texture.setWidth(256);
            texture.setHeight(256);
        }
    }

    private byte[] resolveTexturePalette(PodArchive archive, String textureName) {
        String actName = replaceExtension(textureName, ".ACT");
        return resolveByTitle(archive, actName)
                .map(archive::getEntryBytes)
                .orElseGet(TexturePaletteRemapper::defaultTexturePalette);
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

    private Optional<PodArchive.Entry> resolveByTitle(PodArchive archive, String title) {
        String upper = upper(title);
        return archive.findEntry(upper).or(() -> archive.findEntryByTitle(upper));
    }

    private TrackTexture findOrCreateTexture(List<TrackTexture> textures, String textureName) {
        String normalizedName = normalizeResourceKey(textureName);
        for (TrackTexture texture : textures) {
            if (normalizeResourceKey(texture.getName()).equals(normalizedName)) {
                texture.setModelTexture(true);
                return texture;
            }
        }
        TrackTexture texture = new TrackTexture();
        texture.setName(textureName);
        texture.setModelTexture(true);
        textures.add(texture);
        return texture;
    }

    private TrackModel findOrCreateModel(TrackDocument document, String modelName) {
        String normalizedName = normalizeResourceKey(modelName);
        for (TrackModel model : document.getModels()) {
            if (normalizeResourceKey(model.getName()).equals(normalizedName)) {
                return model;
            }
        }
        TrackModel model = new TrackModel();
        model.setName(modelName);
        document.getModels().add(model);
        return model;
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
}

