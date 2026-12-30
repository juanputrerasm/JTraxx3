package com.mtm2.jtraxx.io.def;

import com.mtm2.jtraxx.domain.track.TrackBox;
import com.mtm2.jtraxx.domain.track.TrackBoxObjectType;
import com.mtm2.jtraxx.domain.track.TrackDocument;
import com.mtm2.jtraxx.domain.track.TrackDocument.TrackOrigin;
import com.mtm2.jtraxx.io.pod.PodArchiveGroup;
import com.mtm2.jtraxx.io.podtrack.PodModelAssetLoader;
import java.util.List;
import java.util.Locale;
import openphotex.tv.TvCoords;
import openphotex.tv.TvDef;
import openphotex.tv.TvPup;

/** Places the objects and powerups of a Terminal Velocity, Fury3 or Hellbender level. */
public final class TvDefLoader {
    /** The game's units in one of ours: a cell of 64 is 2^20 of them. */
    private static final double TV_UNITS_ACROSS = (1 << 20) / 64.0;

    private TvDefLoader() {
    }

    static String origin(TrackDocument document) {
        return document.getTrackOrigin() == TrackOrigin.HELLBENDER ? "HB" : "TV_F3";
    }

    public static void loadObjects(TrackDocument document, PodArchiveGroup group, String defName, PodModelAssetLoader models) {
        TvDef.DefFile def = group.findIn("DATA", defName).map(TvDef::parseDef).orElse(null);
        if (def == null) {
            return;
        }
        boolean hellbender = document.getTrackOrigin() == TrackOrigin.HELLBENDER;
        int grid = document.terrainGridCells();
        List<TvDef.DefPlacement> placements = def.placements();
        for (int i = 0; i < placements.size(); i++) {
            TvDef.DefPlacement placement = placements.get(i);
            int index = (int) placement.defIndex();
            if (placement.strength() == 0 || index < 0 || index >= def.definitions().size()) {
                continue;
            }
            TvDef.DefDefinition definition = def.definitions().get(index);
            String model = definition.binForHydration();
            if (!model.toUpperCase(Locale.ROOT).endsWith(".BIN")) {
                continue;
            }
            double[] at = document.getTunnel() != null ? inTunnel(placement, definition)
                    : hellbender ? TvCoords.hbPlacementToEditor(placement.x(), placement.y(), placement.z(), grid)
                    : TvDef.defPlacementToEditor(placement, definition, grid, origin(document));
            TrackBox box = add(document, group, models, model, at);
            box.setTheta((float) (placement.pitch() * TvDef.TR_ANGLE_TO_RAD));
            box.setPhi((float) (placement.roll() * TvDef.TR_ANGLE_TO_RAD));
            box.setPsi((float) (placement.yaw() * TvDef.TR_ANGLE_TO_RAD));
            box.setFlightDefPlacementIndex(i);
            box.setFlightDefRawX((int) placement.x());
            box.setFlightDefRawZ((int) placement.z());
            box.setFlightDefFirstPreBinField(definition.prefix().length > 0 ? (int) definition.prefix()[0] : 0);
            box.setHellbenderUndergroundHidden(hellbender && placement.y() < 0);
        }
    }

    /** A tunnel's objects are in the tube's own frame, which has no map to wrap round and no ground. */
    private static double[] inTunnel(TvDef.DefPlacement placement, TvDef.DefDefinition definition) {
        int[] start = TrackDocument.TUNNEL_START;
        return new double[] {
            start[0] + placement.x() / TV_UNITS_ACROSS, start[1] + placement.z() / TV_UNITS_ACROSS,
            start[2] + (placement.y() + definition.groundOffsetY()) / TvCoords.TV_UNITS_PER_HEIGHT_STEP
        };
    }

    public static void loadPowerups(TrackDocument document, PodArchiveGroup group, String pupName, PodModelAssetLoader models) {
        byte[] data = group.findIn("DATA", pupName).orElse(null);
        for (TvPup.Powerup powerup : TvPup.parsePowerups(data, document.terrainGridCells(), origin(document))) {
            if (powerup.modelName() != null && !powerup.modelName().isEmpty() && group.locateIn("MODELS", powerup.modelName()).isPresent()) {
                TrackBox box = add(document, group, models, powerup.modelName(), powerup.position());
                box.setType(TrackBoxObjectType.TYPE_NO_COLLIDE);
                box.setHellbenderUndergroundHidden(powerup.position()[2] < 0);
            }
        }
    }

    private static TrackBox add(
            TrackDocument document, PodArchiveGroup group, PodModelAssetLoader models, String model, double[] at) {
        TrackBox box = new TrackBox();
        box.setModelName(TrackDocument.modelBasenameKey(model));
        int height = (int) Math.floor(at[2]);
        box.setPosition(new int[] {(int) Math.round(at[0]), (int) Math.round(at[1]), height});
        box.setzFraction((short) (256 * (at[2] - height)));
        box.setLength(32);
        box.setWidth(32);
        box.setHeight(24);
        document.getBoxes().add(box);
        models.addModel(document, group, model);
        return box;
    }
}
