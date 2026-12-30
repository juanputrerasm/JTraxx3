package com.mtm2.jtraxx.io.sit;

import com.mtm2.jtraxx.app.LoadProgressListener;
import com.mtm2.jtraxx.domain.track.TrackBox;
import com.mtm2.jtraxx.domain.track.TrackDocument;
import com.mtm2.jtraxx.domain.track.TrackDocument.TrackOrigin;
import com.mtm2.jtraxx.domain.track.TrackModel;
import com.mtm2.jtraxx.domain.track.TrackPalette;
import com.mtm2.jtraxx.domain.track.TrackSound;
import com.mtm2.jtraxx.domain.track.TrackTerrain;
import com.mtm2.jtraxx.io.pod.PodArchive;
import com.mtm2.jtraxx.io.pod.PodArchiveGroup;
import com.mtm2.jtraxx.io.podtrack.PodModelAssetLoader;
import com.mtm2.jtraxx.io.raw.GroundBoxLayerLoader;
import com.mtm2.jtraxx.io.tex.TexTextureListLoader;
import com.mtm2.jtraxx.io.tex.TextureAnimations;
import com.mtm2.jtraxx.io.trk.RaceTrackLayerLoader;
import java.io.IOException;
import java.util.Arrays;
import java.util.Locale;
import openphotex.mtm.SitFile;

/** Loads a Monster Truck Madness or CART Precision Racing track from the {@code .SIT} entry of a POD. */
public final class PodSitTrackLoader {
    /** The height Traxx gives an object with a model. */
    private static final int MODEL_HEIGHT = 20;
    private static final int SOUND_CONTINUOUS = 1;

    private final LoadProgressListener progressListener;
    private final PodModelAssetLoader models;
    private final TexTextureListLoader textures;

    public PodSitTrackLoader(LoadProgressListener progressListener, PodModelAssetLoader models, TexTextureListLoader textures) {
        this.progressListener = progressListener != null ? progressListener : LoadProgressListener.NONE;
        this.models = models;
        this.textures = textures;
    }

    public void load(TrackDocument document, PodArchive archive, PodArchive.Entry sitEntry) throws IOException {
        byte[] text = archive.getEntryBytes(sitEntry);
        if (text.length == 0) {
            throw new IOException("SIT entry is empty: " + sitEntry.name());
        }
        PodArchiveGroup group = PodArchiveGroup.single(archive);
        SitFile.MtmSit sit = SitFile.parseMtmSit(text, sitEntry.title());
        document.setTrackOrigin(SitDocumentMapper.origin(sit.origin()));
        document.setPrefix(SitDocumentMapper.prefix(sit.lvlName(), 8));

        SitFile.MtmLvl lvl = group.findIn("LEVELS", sit.lvlName()).map(SitFile::parseMtmLvl).orElse(null);
        if (lvl != null) {
            level(document, group, lvl);
        }
        SitDocumentMapper.header(document, sit);
        document.setSmallBitmap(picture(group, sit.logoBmp()));
        document.setLargeBitmap(picture(group, sit.mapBmp()));

        progress("Reading trucks and objects", 60);
        SitDocumentMapper.trucks(document, sit.trucks());
        SitDocumentMapper.boxes(document, sit, MODEL_HEIGHT);
        SitDocumentMapper.groundHeights(document);
        for (int i = 0; i < document.getBoxes().size(); i++) {
            TrackBox box = document.getBoxes().get(i);
            progress("Loading models", 65 + 20 * i / document.getBoxes().size());
            addModel(document, group, box.getModelName());
            addModel(document, group, box.getCrushName());
            addSound(document, group, box.getSoundImpact(), 0);
            addSound(document, group, box.getSoundContinuous(), SOUND_CONTINUOUS);
        }
        progress("Reading courses", 86);
        SitDocumentMapper.courses(document, sit);
        progress("Reading backdrop", 90);
        backdrop(document, group, sit);
    }

    private static byte[] picture(PodArchiveGroup group, String name) {
        return name == null ? null : group.findIn("UI", name).orElse(null);
    }

    private void addModel(TrackDocument document, PodArchiveGroup group, String name) {
        if (name != null && !name.isBlank()) {
            models.addModel(document, group, name);
        }
    }

    /** The track's own sounds; a name the POD does not have is one of the game's. */
    private static void addSound(TrackDocument document, PodArchiveGroup group, String name, int flags) {
        if (name == null || name.isBlank() || name.toUpperCase(Locale.ROOT).startsWith("NULL")) {
            return;
        }
        for (TrackSound sound : document.getSounds()) {
            if (TrackDocument.modelBasenameKey(sound.getName()).equals(TrackDocument.modelBasenameKey(name))) {
                sound.setFlags(sound.getFlags() | flags);
                return;
            }
        }
        group.findIn("SOUND", name).ifPresent(data -> {
            TrackSound sound = new TrackSound();
            sound.setName("SOUND\\" + TrackDocument.modelBasenameKey(name));
            sound.setData(data);
            sound.setFlags(flags);
            document.getSounds().add(sound);
        });
    }

    private void backdrop(TrackDocument document, PodArchiveGroup group, SitFile.MtmSit sit) {
        SitFile.SitArena arena = sit.arena();
        String name = null;
        if (arena != null && group.locateIn("MODELS", arena.modelName()).isPresent()) {
            name = arena.modelName();
            document.getArena().setArena(true);
            if (arena.placed()) {
                document.getArena().setX((int) arena.x());
                document.getArena().setY((int) arena.y());
                document.getArena().setSx((int) arena.sx());
                document.getArena().setSy((int) arena.sy());
            }
        } else if (sit.backdropModelNames() != null && !sit.backdropModelNames().isEmpty()) {
            name = sit.backdropModelNames().get(0);
        }
        if (name != null) {
            TrackModel model = models.load(document, group, name);
            model.setBackdrop(true);
            document.setBackdrop(model);
        }
    }

    private void level(TrackDocument document, PodArchiveGroup group, SitFile.MtmLvl lvl) {
        progress("Reading level data", 18);
        TrackTerrain terrain = document.getTerrain();
        group.find(lvl.textName()).ifPresent(document::setTextData);
        group.findIn("DATA", lvl.rawName()).ifPresent(data -> {
            terrain.setRawName(lvl.rawName());
            terrain.setRawData(data);
        });
        group.findIn("DATA", lvl.clrName()).ifPresent(data -> {
            terrain.setClrName(lvl.clrName());
            terrain.setClrData(data);
        });
        if (lvl.lteName() != null) {
            group.findIn("DATA", lvl.lteName()).ifPresent(data -> {
                terrain.setLteName(lvl.lteName());
                terrain.setLteData(data);
            });
        }
        TrackTerrain.applyBlobInference(terrain, terrain.getClrData(), terrain.getLteData());
        palette(document, group, lvl.actName());

        progress("Reading textures", 28);
        textures.load(document, group, lvl.texName());
        if (lvl.aniName() != null) {
            TextureAnimations.load(document, group, lvl.aniName());
        }
        group.find(lvl.musicName()).ifPresent(document::setMusicData);
        fogTables(document, group, lvl.fogName());
        SitDocumentMapper.light(document, lvl);

        progress("Building ground boxes", 54);
        GroundBoxLayerLoader.load(document, group, lvl.rawName());
        if (document.getTrackOrigin() == TrackOrigin.CPR) {
            RaceTrackLayerLoader.load(document, group, lvl.rawName());
        }
    }

    private static void palette(TrackDocument document, PodArchiveGroup group, String actName) {
        group.locateIn("ART", actName).ifPresent(found -> {
            byte[] colours = Arrays.copyOf(group.readBytes(found), 768);
            TrackPalette.applySystemColours(colours);
            document.getPalette().setName(TrackDocument.modelBasenameKey(actName));
            document.getPalette().setActData(colours);
        });
        String stem = stem(actName);
        group.findIn("FOG", stem + ".MAP").ifPresent(document::setFogMap);
        group.findIn("FOG", stem + ".MIX").ifPresent(document::setFogMix);
    }

    /** The {@code .FOG} the level names and the {@code .LTE} beside it, which only MTM1 has. */
    private static void fogTables(TrackDocument document, PodArchiveGroup group, String fogName) {
        if (fogName == null || fogName.isBlank()) {
            return;
        }
        group.findIn("FOG", fogName).ifPresent(data -> {
            document.setFogFog(data);
            group.locateIn("FOG", stem(fogName) + ".LTE")
                    .filter(found -> found.entry().name().toUpperCase(Locale.ROOT).startsWith("FOG"))
                    .map(group::readBytes)
                    .ifPresent(document::setFogLte);
        });
    }

    private static String stem(String name) {
        String title = TrackDocument.modelBasenameKey(name);
        int dot = title.lastIndexOf('.');
        return dot >= 0 ? title.substring(0, dot) : title;
    }

    private void progress(String message, int percent) {
        progressListener.onProgress(message, percent);
    }
}
