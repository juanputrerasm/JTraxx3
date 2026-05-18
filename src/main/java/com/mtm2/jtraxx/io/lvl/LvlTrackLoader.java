package com.mtm2.jtraxx.io.lvl;

import com.mtm2.jtraxx.domain.track.TrackTerrain;
import com.mtm2.jtraxx.app.LoadProgressListener;
import com.mtm2.jtraxx.domain.track.TrackDocument;
import com.mtm2.jtraxx.domain.track.TrackModel;
import com.mtm2.jtraxx.domain.track.TrackTexture;
import com.mtm2.jtraxx.domain.track.TexturePaletteRemapper;
import com.mtm2.jtraxx.io.bin.TrackModelBinDecoder;
import com.mtm2.jtraxx.io.def.TvDefLoader;
import com.mtm2.jtraxx.io.pod.PodArchive;
import com.mtm2.jtraxx.io.pod.PodArchiveGroup;
import com.mtm2.jtraxx.io.podtrack.PodModelAssetLoader;
import com.mtm2.jtraxx.io.raw.GroundBoxLayerLoader;
import com.mtm2.jtraxx.io.tex.TexTextureListLoader;
import com.mtm2.jtraxx.io.tty.TtyMetadataLoader;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * Loads TV-family {@code .LVL} level headers from TRI POD resources ({@code .LVL} is the principal orchestration file
 * for TV-family PODs; in MTM-family PODs {@code .LVL} may appear but is secondary to {@code .SIT}).
 */
public final class LvlTrackLoader {
    private final LoadProgressListener progressListener;
    private final TrackModelBinDecoder modelDecoder;
    private final GroundBoxLayerLoader groundBoxLayerLoader;
    private final PodModelAssetLoader modelAssetLoader;
    private final TexTextureListLoader texTextureListLoader;
    private final TtyMetadataLoader ttyMetadataLoader;

    public LvlTrackLoader(
            LoadProgressListener progressListener,
            TrackModelBinDecoder modelDecoder,
            GroundBoxLayerLoader groundBoxLayerLoader,
            PodModelAssetLoader modelAssetLoader,
            TexTextureListLoader texTextureListLoader,
            TtyMetadataLoader ttyMetadataLoader) {
        this.progressListener = progressListener != null ? progressListener : LoadProgressListener.NONE;
        this.modelDecoder = modelDecoder != null ? modelDecoder : new TrackModelBinDecoder();
        this.groundBoxLayerLoader = groundBoxLayerLoader != null
                ? groundBoxLayerLoader
                : new GroundBoxLayerLoader(this.progressListener);
        this.modelAssetLoader = modelAssetLoader != null
                ? modelAssetLoader
                : new PodModelAssetLoader(this.progressListener, this.modelDecoder);
        this.texTextureListLoader = texTextureListLoader != null
                ? texTextureListLoader
                : new TexTextureListLoader(this.progressListener);
        this.ttyMetadataLoader = ttyMetadataLoader != null ? ttyMetadataLoader : new TtyMetadataLoader();
    }

    /**
     * Parses a TV-family primary {@code .LVL} entry: terrain, palette, textures, sky, DEF objects, and trailers.
     */
    public void loadTvFamilyLvl(TrackDocument document, PodArchiveGroup group, PodArchive.Entry lvlEntry) {
        PodArchive primary = group.primary();
        byte[] lvlBytes = primary.getEntryBytes(lvlEntry);
        List<String> lines = toLines(lvlBytes);
        if (lines.size() < 22) {
            document.setPrefix(prefixFromName(lvlEntry.name()));
            document.setTrackName(prettyLvlEntryTitle(lvlEntry));
            return;
        }

        document.getTerrain().setGridSize(256);
        document.getTerrain().setRawBytesPerCell(1);
        document.setPrefix(prefixFromName(lvlEntry.name()));
        document.setTrackName(displayNameForLvlLines(lines, lvlEntry));

        String txtTitle = upper(lines.get(1));
        if (!txtTitle.isBlank() && !txtTitle.startsWith("NULL.")) {
            resolveAsset(group, txtTitle).map(group::readBytes).ifPresent(document::setTextData);
        }

        String rawOrTnl = upper(lines.get(2));
        document.getFlightTunnelLinks().clear();
        if (rawOrTnl.endsWith(".TNL")) {
            resolveAsset(group, rawOrTnl)
                    .ifPresent(res -> document.getFlightTunnelLinks()
                            .add(TunnelNetworkParser.parse(
                                    lvlEntry.name(), res.entry().title(), group.readBytes(res))));
        } else if (!rawOrTnl.isBlank() && !rawOrTnl.startsWith("NULL.")) {
            resolveAsset(group, rawOrTnl).ifPresent(res -> {
                document.getTerrain().setRawName(upper(lines.get(2)));
                document.getTerrain().setRawData(group.readBytes(res));
            });
        }

        String clrTitle = upper(lines.get(3));
        if (!clrTitle.isBlank() && !clrTitle.startsWith("NULL.")) {
            resolveAsset(group, clrTitle).ifPresent(res -> {
                document.getTerrain().setClrName(upper(lines.get(3)));
                document.getTerrain().setClrData(group.readBytes(res));
            });
        }

        String actTitle = upper(lines.get(4));
        if (!actTitle.isBlank() && !actTitle.startsWith("NULL.")) {
            resolveAsset(group, actTitle).ifPresent(res -> {
                document.getPalette().setName(res.entry().name());
                document.getPalette().setActData(group.readBytes(res));
                String fogMapName = upper(res.entry().name().replace(".ACT", ".MAP"));
                String fogTail = fogMapName.substring(Math.max(fogMapName.lastIndexOf('\\'), fogMapName.lastIndexOf('/')) + 1);
                resolveAsset(group, "FOG\\" + fogTail)
                        .or(() -> resolveAsset(group, fogMapName))
                        .map(group::readBytes)
                        .ifPresent(document::setFogMap);
            });
        }

        progress("Reading terrain and palette", 28);
        resolveAsset(group, upper(lines.get(5))).ifPresent(res -> {
            if (document.getTrackOrigin() == TrackDocument.TrackOrigin.TERMINAL_VELOCITY) {
                texTextureListLoader.loadPreservingTextureSlots(document, group, res);
            } else {
                texTextureListLoader.load(document, group, res);
            }
        });
        String ttyName = upper(lines.get(5)).replace(".TEX", ".TTY");
        resolveAsset(group, ttyName).map(group::readBytes).ifPresent(bytes -> ttyMetadataLoader.load(document, bytes));

        String skyTitle = upper(lines.get(10));
        if (skyTitle.endsWith(".RAW") && !skyTitle.startsWith("NULL.")) {
            resolveAsset(group, skyTitle).ifPresent(res -> installSkyRaw(document, group, res));
        }

        String modTitle = upper(lines.get(14));
        if (!modTitle.isBlank() && !modTitle.startsWith("NULL.")) {
            resolveAsset(group, modTitle).map(group::readBytes).ifPresent(document::setMusicData);
        }
        String fogTitle = upper(lines.get(15));
        if (!fogTitle.isBlank() && !fogTitle.startsWith("NULL.")) {
            resolveAsset(group, fogTitle).map(group::readBytes).ifPresent(document::setFogFog);
        }
        String lteTitle = upper(lines.get(16));
        if (!lteTitle.isBlank() && !lteTitle.startsWith("NULL.")) {
            resolveAsset(group, lteTitle).ifPresent(res -> {
                document.getTerrain().setLteName(upper(lines.get(16)));
                document.getTerrain().setLteData(group.readBytes(res));
            });
        }

        document.setSunVector(parseIntegerTriplet(lines.get(17), document.getSunVector()));
        document.setShadowIntensity(parseInt(lines.get(18), document.getShadowIntensity()));
        document.setSunPosition(parseIntegerTriplet(lines.get(19), document.getSunPosition()));
        document.setSunIntensity(parseInt(lines.get(20), document.getSunIntensity()));
        document.setLevelValue(parseInt(lines.get(21), document.getLevelValue()));

        TrackTerrain.applyBlobInference(
                document.getTerrain(), document.getTerrain().getClrData(), document.getTerrain().getLteData());

        // Match PodSitTrackLoader: derive RA0/RA1/CL0 from the terrain slot on line 2 whenever a heightfield
        // was loaded. TV/Hellbender LVLs may use a non-.RAW extension while still shipping the RA* companion
        // files; requiring ".RAW" skipped ground boxes and left ground-box tools with no data on those maps.
        String terrainSlot = upper(lines.get(2));
        if (document.getTerrain().getRawData() != null
                && !terrainSlot.isBlank()
                && !terrainSlot.startsWith("NULL.")
                && !terrainSlot.endsWith(".TNL")) {
            groundBoxLayerLoader.load(document, group, lines.get(2));
        }

        parseTvFamilyLvlTrailers(document, lines);

        String defTitle = upper(lines.get(12));
        if (!defTitle.isBlank() && !defTitle.startsWith("NULL.")) {
            progress("Reading DEF objects", 72);
            TvDefLoader.loadObjects(document, group, defTitle, modelDecoder, progressListener);
            for (TrackModel model : document.getModels()) {
                modelAssetLoader.registerModelTextureReferences(document, group, model);
            }
        }
    }

    private void installSkyRaw(TrackDocument document, PodArchiveGroup group, PodArchiveGroup.Resolved rawRef) {
        byte[] data = group.readBytes(rawRef);
        TrackTexture sky = new TrackTexture();
        sky.setName(rawRef.entry().name());
        sky.setData(data);
        if (data.length == 65536) {
            sky.setWidth(256);
            sky.setHeight(256);
        } else if (data.length == 4096) {
            sky.setWidth(64);
            sky.setHeight(64);
        }
        TexturePaletteRemapper.remapTexturePixelsToTrackPalette(
                document,
                sky,
                resolveTexturePalette(group, sky.getName()));
        document.setSkyTexture(sky);
    }

    /** Parses optional video/auxiliary resource lines after the fixed LVL header block. */
    private void parseTvFamilyLvlTrailers(TrackDocument document, List<String> lines) {
        document.getFlightVideoPaths().clear();
        document.getFlightAuxiliaryResources().clear();
        for (int i = 22; i < lines.size(); i++) {
            String t = lines.get(i).trim();
            if (t.isEmpty() || t.startsWith(";")) {
                continue;
            }
            String lower = t.toLowerCase(Locale.ROOT);
            if (lower.equals("null")) {
                continue;
            }
            if (lower.endsWith(".smk") || lower.endsWith(".tvi")) {
                document.getFlightVideoPaths().add(upper(t));
            }
        }
        if (document.getTrackOrigin() == TrackDocument.TrackOrigin.HELLBENDER) {
            int g = indexOfLine(lines, "!New ground additions");
            if (g >= 0 && g + 3 < lines.size()) {
                String crs = lines.get(g + 2).trim();
                String glt = lines.get(g + 3).trim();
                if (!crs.isEmpty() && !crs.equalsIgnoreCase("null")) {
                    document.getFlightAuxiliaryResources().add(upper(crs));
                }
                if (!glt.isEmpty() && !glt.equalsIgnoreCase("null")) {
                    document.getFlightAuxiliaryResources().add(upper(glt));
                }
            }
        }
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

    private List<String> toLines(byte[] data) {
        String text = new String(data, StandardCharsets.ISO_8859_1);
        return Arrays.stream(text.split("\n", -1))
                .map(line -> line.endsWith("\r") ? line.substring(0, line.length() - 1) : line)
                .toList();
    }

    private int indexOfLine(List<String> lines, String value) {
        for (int i = 0; i < lines.size(); i++) {
            if (lines.get(i).equals(value)) {
                return i;
            }
        }
        return -1;
    }

    private int[] parseIntegerTriplet(String value, int[] fallback) {
        String[] parts = value.split(",", -1);
        if (parts.length < 3) {
            return fallback;
        }
        return new int[] {
            parseInt(parts[0], fallback[0]),
            parseInt(parts[1], fallback[1]),
            parseInt(parts[2], fallback[2])
        };
    }

    private int parseInt(String value, int fallback) {
        try {
            return Integer.parseInt(value.trim());
        } catch (NumberFormatException ex) {
            return fallback;
        }
    }

    private String prefixFromName(String name) {
        String upper = upper(name);
        int dot = upper.indexOf('.');
        String base = dot >= 0 ? upper.substring(0, dot) : upper;
        return base.length() > 8 ? base.substring(0, 8) : base;
    }

    private String replaceExtension(String value, String newExtension) {
        String upper = upper(value);
        int dot = upper.lastIndexOf('.');
        return dot >= 0 ? upper.substring(0, dot) + newExtension : upper + newExtension;
    }

    private String upper(String value) {
        return value == null ? "" : value.trim().toUpperCase(Locale.ROOT);
    }

    private String displayNameForLvlLines(List<String> lines, PodArchive.Entry entry) {
        if (lines.size() > 22) {
            String candidate = lines.get(22).trim();
            if (!candidate.isEmpty()
                    && !candidate.startsWith("!")
                    && !candidate.startsWith(";")
                    && !candidate.equalsIgnoreCase("null")) {
                return candidate;
            }
        }
        return prettyLvlEntryTitle(entry);
    }

    private String prettyLvlEntryTitle(PodArchive.Entry entry) {
        String name = entry.title();
        String upper = name.toUpperCase(Locale.ROOT);
        if (upper.endsWith(".LVL")) {
            name = name.substring(0, name.length() - 4);
        }
        return name;
    }

    private void progress(String message, int percent) {
        progressListener.onProgress(message, percent);
    }
}


