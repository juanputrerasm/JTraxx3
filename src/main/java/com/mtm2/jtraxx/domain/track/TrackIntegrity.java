package com.mtm2.jtraxx.domain.track;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * What a track still lacks before the game can use it: {@code CTrackPOD::CheckIntegrity} of Traxx 1.5.12, without its
 * limit of 32 lines.
 */
public final class TrackIntegrity {
    private static final int TYPE_CHECKPOINT = 6;

    private TrackIntegrity() {}

    /** One line per problem; empty when the track is complete. */
    public static List<String> check(TrackDocument track) {
        List<String> problems = new ArrayList<>();
        if ("new track".equals(track.getTrackName()) || isBlank(track.getTrackName())) {
            problems.add("Track name not specified.");
        }
        if (isEmpty(track.getMusicData())) {
            problems.add("Music MOD/WAV not specified.");
        }
        if (isEmpty(track.getSmallBitmap())) {
            problems.add("Thumbnail/browse bitmap not specified.");
        }
        if (isEmpty(track.getLargeBitmap())) {
            problems.add("Zoom (MTM1) or Icon (MTM2) bitmap not specified.");
        }
        if (track.getBackdrop() == null) {
            problems.add("Backdrop model not specified.");
        }
        if (track.getPrimaryCourse().getSegments().isEmpty()) {
            problems.add("Main course segments not specified.");
        }
        if (track.getExtendedCourses().size() < 2) {
            problems.add("Extended courses not specified.");
        }
        if (track.getBoxes().stream().noneMatch(box -> box.getType() == TYPE_CHECKPOINT)) {
            problems.add("Checkpoints not specified.");
        }
        checkTextures(track.getTextures(), "Bad texture ", problems);
        checkTextures(track.getModelTextures(), "Bad model texture ", problems);
        checkModels(track, problems);
        return problems;
    }

    private static void checkTextures(List<TrackTexture> textures, String message, List<String> problems) {
        for (int i = 0; i < textures.size(); i++) {
            TrackTexture texture = textures.get(i);
            if (isBlank(texture.getName())) {
                problems.add(message + "#" + i);
            } else if (texture.isBad() || isEmpty(texture.getData())) {
                problems.add(message + texture.getName());
            }
        }
    }

    private static void checkModels(TrackDocument track, List<String> problems) {
        Set<String> loaded = new HashSet<>();
        track.getModelTextures().forEach(texture -> loaded.add(key(texture.getName())));
        Set<String> models = new HashSet<>();
        track.getModels().forEach(model -> models.add(key(model.getName())));
        for (TrackModel model : track.getModels()) {
            for (String frame : model.getFrameModelNames()) {
                if (!models.contains(key(frame))) {
                    problems.add("Missing BIN animation " + key(frame));
                }
            }
            Set<String> wanted = new LinkedHashSet<>();
            for (TrackModelPolygon polygon : model.getPolygons()) {
                if (!polygon.isSolidColorFace()) {
                    wanted.add(key(polygon.textureName()));
                }
            }
            model.getAnimatedTextureNames().forEach(name -> wanted.add(key(name)));
            for (String name : wanted) {
                if (!name.isEmpty() && !loaded.contains(name)) {
                    problems.add("Missing model texture " + name + " (" + model.getName() + ")");
                }
            }
        }
    }

    /** A file name without its folder, in upper case. */
    private static String key(String name) {
        return name == null ? "" : name.substring(name.replace('/', '\\').indexOf('\\') + 1).trim().toUpperCase(Locale.ROOT);
    }

    private static boolean isBlank(String text) {
        return text == null || text.isBlank();
    }

    private static boolean isEmpty(byte[] data) {
        return data == null || data.length == 0;
    }
}
