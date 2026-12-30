package com.mtm2.jtraxx.ui;

import com.mtm2.jtraxx.domain.track.TrackCourse;
import com.mtm2.jtraxx.domain.track.TrackDocument;
import com.mtm2.jtraxx.domain.track.TrackModel;
import com.mtm2.jtraxx.domain.track.TrackTexture;
import com.mtm2.jtraxx.io.stock.StockAssets;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;

/** The text of the Track Summary window. */
public final class TrackSummary {
    private TrackSummary() {
    }

    public static String text(TrackDocument d, Path source) {
        String location = source != null ? source.toAbsolutePath().normalize().toString() : "(not saved to disk)";
        String type = TrackRaceTypeUi.displayName(d);
        byte[] music = d.getMusicData();
        String musicLine = music == null || music.length == 0
                ? "Music: none embedded in track file"
                : "Music: embedded, " + music.length + " bytes";

        int texTotal = d.getTextures().size();
        int texLoaded = countTexturesWithPixels(d.getTextures());
        int modelTexTotal = d.getModelTextures().size();
        int modelTexLoaded = countTexturesWithPixels(d.getModelTextures());
        int modelsTotal = d.getModels().size();
        int modelsLoaded = countModelsWithMesh(d.getModels());
        String backdropLine = d.getBackdrop() != null && d.getBackdrop().getName() != null
                ? "Backdrop model: " + d.getBackdrop().getName()
                : "Backdrop model: none";

        int courseSegments = d.getPrimaryCourse().getSegments().size();
        int extCourses = d.getExtendedCourses().size();
        int extSegments = 0;
        for (TrackCourse c : d.getExtendedCourses()) {
            extSegments += c.getSegments().size();
        }

        StringBuilder sb = new StringBuilder();
        sb.append("Name: ").append(Objects.toString(d.getTrackName(), "")).append(System.lineSeparator());
        sb.append("Locale: ").append(Objects.toString(d.getLocaleName(), "")).append(System.lineSeparator());
        sb.append("Location: ").append(location).append(System.lineSeparator());
        sb.append("Source file: ").append(Objects.toString(d.getSourceName(), "")).append(System.lineSeparator());
        sb.append("Track type: ").append(type).append(System.lineSeparator());
        sb.append(musicLine).append(System.lineSeparator());
        sb.append("Ambient sound: ").append(d.getAmbientSound())
                .append(" (").append(soundTheme(d.getAmbientSound())).append(")")
                .append(System.lineSeparator());
        sb.append("Palette: ").append(Objects.toString(d.getPalette().getName(), "(default)")).append(System.lineSeparator());
        sb.append("Water level: ").append(d.getWaterLevel()).append(" / 255").append(System.lineSeparator());
        sb.append(backdropLine).append(System.lineSeparator());
        sb.append(System.lineSeparator());
        sb.append("Textures (terrain list): ").append(texLoaded).append(" loaded / ").append(texTotal).append(" entries")
                .append(System.lineSeparator());
        sb.append("Textures (model materials): ").append(modelTexLoaded).append(" with pixels / ")
                .append(modelTexTotal).append(" entries").append(System.lineSeparator());
        sb.append("Models: ").append(modelsLoaded).append(" decoded / ").append(modelsTotal).append(" entries")
                .append(System.lineSeparator());
        sb.append("Box objects: ").append(d.getBoxes().size()).append(System.lineSeparator());
        sb.append("Ground boxes: ").append(d.getGroundBoxes().size()).append(System.lineSeparator());
        if (d.getTunnel() != null) {
            sb.append("Tunnel segments: ")
                    .append(d.getTunnel().segments().size())
                    .append(System.lineSeparator());
        }
        if (!d.getFlightVideoPaths().isEmpty()) {
            sb.append("Flight video refs: ")
                    .append(d.getFlightVideoPaths().size())
                    .append(System.lineSeparator());
        }
        if (!d.getFlightAuxiliaryResources().isEmpty()) {
            sb.append("Flight auxiliary: ")
                    .append(String.join(", ", d.getFlightAuxiliaryResources()))
                    .append(System.lineSeparator());
        }
        sb.append("Trucks: ").append(d.getTrucks().size()).append(System.lineSeparator());
        sb.append("Sounds: ").append(d.getSounds().size()).append(System.lineSeparator());
        sb.append("Animated textures: ").append(d.getAnimatedTextures().size()).append(System.lineSeparator());
        sb.append("Courses: primary ").append(courseSegments).append(" segments; ")
                .append(extCourses).append(" extra course(s), ").append(extSegments).append(" extra segments")
                .append(System.lineSeparator());
        String comment = Objects.toString(d.getComment(), "").trim();
        if (!comment.isEmpty()) {
            sb.append(System.lineSeparator()).append("Comment: ").append(comment).append(System.lineSeparator());
        }
        return sb.toString();
    }

    private static int countTexturesWithPixels(List<TrackTexture> textures) {
        int n = 0;
        for (TrackTexture t : textures) {
            byte[] data = t.getData();
            if (data != null && data.length > 0) {
                n++;
            }
        }
        return n;
    }

    private static int countModelsWithMesh(List<TrackModel> models) {
        int n = 0;
        for (TrackModel m : models) {
            if (m.getData() != null && m.getData().length > 0 && !m.getPolygons().isEmpty()) {
                n++;
            }
        }
        return n;
    }

    private static String soundTheme(int number) {
        return number >= 0 && number < StockAssets.SOUND_THEMES.size() ? StockAssets.SOUND_THEMES.get(number) : "unknown";
    }
}
