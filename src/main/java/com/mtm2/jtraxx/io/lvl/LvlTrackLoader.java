package com.mtm2.jtraxx.io.lvl;

import com.mtm2.jtraxx.app.LoadProgressListener;
import com.mtm2.jtraxx.domain.track.TexturePaletteRemapper;
import com.mtm2.jtraxx.domain.track.TrackDocument;
import com.mtm2.jtraxx.domain.track.TrackDocument.TrackOrigin;
import com.mtm2.jtraxx.domain.track.TrackTerrain;
import com.mtm2.jtraxx.domain.track.TrackTexture;
import com.mtm2.jtraxx.io.def.TvDefLoader;
import com.mtm2.jtraxx.io.pod.PodArchive;
import com.mtm2.jtraxx.io.pod.PodArchiveGroup;
import com.mtm2.jtraxx.io.podtrack.PodModelAssetLoader;
import com.mtm2.jtraxx.io.raw.GroundBoxLayerLoader;
import com.mtm2.jtraxx.io.tex.ArchiveTextures;
import com.mtm2.jtraxx.io.tex.TexTextureListLoader;
import com.mtm2.jtraxx.io.tex.TextureAnimations;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;
import openphotex.terrain.HbCavern;
import openphotex.texture.Sky;
import openphotex.tv.TvLevel;
import openphotex.tv.TvTnl;

/** Loads a Terminal Velocity, Fury3 or Hellbender level: a landscape, or a tunnel. */
public final class LvlTrackLoader {
    private final LoadProgressListener progressListener;
    private final PodModelAssetLoader models;
    private final TexTextureListLoader textures;

    public LvlTrackLoader(LoadProgressListener progressListener, PodModelAssetLoader models, TexTextureListLoader textures) {
        this.progressListener = progressListener != null ? progressListener : LoadProgressListener.NONE;
        this.models = models;
        this.textures = textures;
    }

    public void load(TrackDocument document, PodArchiveGroup group, PodArchive.Entry entry) throws IOException {
        byte[] text = group.primary().getEntryBytes(entry);
        TvLevel.TvLvl lvl = TvLevel.parseTvLvl(text);
        if (!lvl.complete()) {
            throw new IOException(entry.name() + " is not a level: it has " + lvl.lineCount() + " lines");
        }
        String title = TvLevel.tvLvlFallbackName(entry.name());
        document.setPrefix(title.substring(0, Math.min(8, title.length())));
        document.setTrackName(lvl.displayName() != null ? lvl.displayName() : title);
        if (named(lvl.briefingName())) {
            group.find(lvl.briefingName()).ifPresent(document::setTextData);
        }

        progressListener.onProgress("Reading terrain and palette", 20);
        String shape = lvl.rawOrTnlName();
        boolean tunnel = shape != null && shape.toUpperCase(Locale.ROOT).endsWith(".TNL");
        if (named(lvl.actName())) {
            group.locateIn("ART", lvl.actName()).ifPresent(found -> {
                document.getPalette().setName(TrackDocument.modelBasenameKey(lvl.actName()));
                document.getPalette().setActData(group.readBytes(found));
            });
        }
        if (tunnel) {
            TvTnl.TvTunnel tube = group.findIn("DATA", shape).map(TvTnl::parseTvTunnel).orElse(null);
            if (tube == null || tube.segments().isEmpty()) {
                throw new IOException("The tunnel " + shape + " is missing or damaged");
            }
            document.setTunnel(tube);
        } else {
            terrain(document, group, lvl);
        }

        if (named(lvl.texName())) {
            textures.load(document, group, lvl.texName());
        }
        if (named(lvl.aniName())) {
            TextureAnimations.load(document, group, lvl.aniName());
        }
        sky(document, group, lvl);
        if (named(lvl.musicLine())) {
            group.find(lvl.musicLine().trim()).ifPresent(document::setMusicData);
        }
        light(document, lvl);
        extraLines(document, text);

        if (!tunnel) {
            progressListener.onProgress("Reading ground boxes and objects", 60);
            GroundBoxLayerLoader.load(document, group, shape);
            if (document.getTrackOrigin() == TrackOrigin.HELLBENDER) {
                String stem = shape.substring(0, Math.max(0, shape.lastIndexOf('.')));
                document.setCavern(HbCavern.decodeHbUnderground(
                        group.findIn("DATA", stem + ".RA2").orElse(null),
                        group.findIn("DATA", stem + ".RA3").orElse(null),
                        group.findIn("DATA", stem + ".CL1").orElse(null),
                        document.getTerrain().getGridSize()));
            }
        }
        if (named(lvl.defName())) {
            TvDefLoader.loadObjects(document, group, lvl.defName(), models);
        }
        if (!tunnel && named(lvl.pupName())) {
            TvDefLoader.loadPowerups(document, group, lvl.pupName(), models);
        }
    }

    /** The games share one sky picture, drawn in sixteen colours that the level's sky palette supplies. */
    private static void sky(TrackDocument document, PodArchiveGroup group, TvLevel.TvLvl lvl) {
        if (!named(lvl.skyName())) {
            return;
        }
        if (lvl.skyName().toUpperCase(Locale.ROOT).endsWith(".VOX")) {
            document.setSkyHorizon(0);
            return;
        }
        byte[] gradient = named(lvl.skyActName()) ? Sky.skyGradient(group.findIn("ART", lvl.skyActName()).orElse(null)) : null;
        group.findIn("ART", lvl.skyName()).ifPresent(pixels -> {
            TrackTexture texture = ArchiveTextures.load(document, group, lvl.skyName());
            if (gradient != null) {
                byte[] colours = new byte[768];
                System.arraycopy(gradient, 0, colours, Sky.SKY_PALETTE_FIRST_SLOT * 3, gradient.length);
                TexturePaletteRemapper.setPicture(document, texture, pixels, colours);
                double[] horizon = Sky.skyHorizon(gradient);
                document.setSkyHorizon((int) horizon[0] << 16 | (int) horizon[1] << 8 | (int) horizon[2]);
            }
            document.setSkyTexture(texture);
        });
    }

    private static boolean named(String name) {
        return name != null && !name.isBlank() && !TvLevel.isNullAssetName(name.trim().toUpperCase(Locale.ROOT));
    }

    private static void terrain(TrackDocument document, PodArchiveGroup group, TvLevel.TvLvl lvl) throws IOException {
        TrackTerrain terrain = document.getTerrain();
        terrain.setRawName(lvl.rawOrTnlName());
        terrain.setRawData(group.findIn("DATA", lvl.rawOrTnlName())
                .orElseThrow(() -> new IOException("The terrain " + lvl.rawOrTnlName() + " is not in the POD")));
        if (named(lvl.clrName())) {
            terrain.setClrName(lvl.clrName());
            terrain.setClrData(group.findIn("DATA", lvl.clrName()).orElse(null));
        }
        if (named(lvl.lteName())) {
            terrain.setLteName(lvl.lteName());
            terrain.setLteData(group.findIn("DATA", lvl.lteName()).orElse(null));
        }
        TrackTerrain.applyBlobInference(terrain, terrain.getClrData(), terrain.getLteData());
    }

    private static void light(TrackDocument document, TvLevel.TvLvl lvl) {
        if (lvl.sunVector() != null) {
            document.setSunVector(ints(lvl.sunVector()));
        }
        if (lvl.sunPosition() != null) {
            document.setSunPosition(ints(lvl.sunPosition()));
        }
        document.setShadowIntensity(lvl.shadowIntensity().intValue());
        document.setSunIntensity(lvl.sunIntensity().intValue());
        document.setLevelValue(lvl.levelValue().intValue());
    }

    private static int[] ints(double[] values) {
        return new int[] {(int) values[0], (int) values[1], (int) values[2]};
    }

    /** The films and Hellbender's extra files that some levels name after the header, for the track's details. */
    private static void extraLines(TrackDocument document, byte[] text) {
        List<String> lines = new String(text, StandardCharsets.ISO_8859_1).lines().map(String::trim).toList();
        for (String line : lines.subList(Math.min(22, lines.size()), lines.size())) {
            String upper = line.toUpperCase(Locale.ROOT);
            if (upper.endsWith(".SMK") || upper.endsWith(".TVI")) {
                document.getFlightVideoPaths().add(upper);
            }
        }
        int additions = lines.indexOf("!New ground additions");
        for (int i = additions + 2; additions >= 0 && i <= additions + 3 && i < lines.size(); i++) {
            if (!lines.get(i).isEmpty() && !lines.get(i).equalsIgnoreCase("null")) {
                document.getFlightAuxiliaryResources().add(lines.get(i).toUpperCase(Locale.ROOT));
            }
        }
    }
}
