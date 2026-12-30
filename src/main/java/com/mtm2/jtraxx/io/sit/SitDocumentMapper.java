package com.mtm2.jtraxx.io.sit;

import com.mtm2.jtraxx.domain.track.TrackBox;
import com.mtm2.jtraxx.domain.track.TrackBoxObjectType;
import com.mtm2.jtraxx.domain.track.TrackCourse;
import com.mtm2.jtraxx.domain.track.TrackCourseSegment;
import com.mtm2.jtraxx.domain.track.TrackDocument;
import com.mtm2.jtraxx.domain.track.TrackDocument.TrackOrigin;
import com.mtm2.jtraxx.domain.track.TrackDocument.TrackType;
import com.mtm2.jtraxx.domain.track.TrackTruck;
import java.util.List;
import openphotex.mtm.SitFile;

/** Puts what OpenPhotex reads from a {@code .SIT} and a {@code .LVL} into a track, in Traxx's units. */
final class SitDocumentMapper {
    private static final int TRUCKS = 9;
    private static final int VERSION_MTM2_ONLY = 1;

    private SitDocumentMapper() {
    }

    static TrackOrigin origin(SitFile.SitOrigin origin) {
        return switch (origin) {
            case MTM1 -> TrackOrigin.MTM1;
            case MTM2 -> TrackOrigin.MTM2;
            case CPR -> TrackOrigin.CPR;
        };
    }

    static void header(TrackDocument document, SitFile.MtmSit sit) {
        if (sit.trackName() != null) {
            document.setTrackName(sit.trackName());
        }
        if (sit.localeName() != null) {
            document.setLocaleName(sit.localeName());
        }
        if (sit.trackTypeCode() != null) {
            document.setTrackType(TrackType.fromLegacyValue(sit.trackTypeCode().intValue()));
        }
        if (sit.ambientSound() != null) {
            document.setVersionFlags(document.getVersionFlags() | VERSION_MTM2_ONLY);
            document.setAmbientSound(sit.ambientSound().intValue());
            document.setWeatherMask(sit.weatherMask().intValue());
        }
    }

    static void light(TrackDocument document, SitFile.MtmLvl lvl) {
        if (lvl.sunVector() != null) {
            document.setSunVector(ints(lvl.sunVector()));
        }
        if (lvl.shadowIntensity() != null) {
            document.setShadowIntensity(lvl.shadowIntensity().intValue());
        }
        if (lvl.sunPosition() != null) {
            document.setSunPosition(ints(lvl.sunPosition()));
        }
        if (lvl.sunIntensity() != null) {
            document.setSunIntensity(lvl.sunIntensity().intValue());
        }
        if (lvl.levelValue() != null) {
            document.setLevelValue(lvl.levelValue().intValue());
        }
        if (lvl.waterHeight() != null) {
            document.setWaterLevel(lvl.waterHeight().intValue() / 4);
        }
    }

    private static int[] ints(double[] values) {
        return new int[] {(int) values[0], (int) values[1], (int) values[2]};
    }

    /** Traxx has nine trucks: the player's old slot and eight more. */
    static void trucks(TrackDocument document, List<SitFile.SitTruck> trucks) {
        document.getTrucks().clear();
        // A file without the player's slot still starts at truck 1.
        if (trucks.isEmpty() || trucks.get(0).playerSlot() == null) {
            document.getTrucks().add(new TrackTruck());
        }
        for (SitFile.SitTruck from : trucks) {
            TrackTruck truck = new TrackTruck();
            truck.setName(from.name());
            truck.setPosition(position(from.positionFt()));
            truck.setTheta((float) from.theta());
            truck.setPhi((float) from.phi());
            truck.setPsi((float) from.psi());
            truck.setCourse(from.playerSlot() != null || from.courseToFollow() == null ? 0 : from.courseToFollow().intValue());
            document.getTrucks().add(truck);
        }
        while (document.getTrucks().size() < TRUCKS) {
            document.getTrucks().add(new TrackTruck());
        }
    }

    /** Ramps, then objects, then top-crush cars, as Traxx orders them. */
    static void boxes(TrackDocument document, SitFile.MtmSit sit, int modelHeight) {
        for (SitFile.SitBox from : sit.boxes()) {
            if (from.type() != TrackBoxObjectType.TYPE_CRUSH) {
                document.getBoxes().add(box(from, modelHeight));
            }
        }
        for (SitFile.SitTopCrush car : sit.topCrush()) {
            document.getBoxes().add(topCrush(car, modelHeight));
        }
    }

    private static TrackBox box(SitFile.SitBox from, int modelHeight) {
        TrackBox box = new TrackBox();
        place(box, from.positionFt());
        box.setTheta((float) from.theta());
        box.setPhi((float) from.phi());
        box.setPsi((float) from.psi());
        boolean ramp = from.type() == TrackBoxObjectType.TYPE_RAMP;
        size(box, from.sizeFt(), modelHeight);
        // Traxx discards a ramp's model.
        box.setModelName(ramp ? "" : from.modelName());
        box.setMass((float) from.mass());
        motion(box, from.bvel(), from.rates());
        box.setType((int) from.type());
        box.setFlags((int) from.flags());
        if (from.checkpointSequence() >= 0) {
            box.setCheckpointSequence(from.checkpointSequence());
        }
        box.setPriority(from.priority() == null ? 0 : from.priority().intValue());
        if (from.hitSound() != null) {
            box.setSoundImpact(from.hitSound());
        }
        if (from.loopSound() != null) {
            box.setSoundContinuous(from.loopSound());
        }
        return box;
    }

    /** The inverse of what WriteSITFile makes of a top-crush object: its cab lies {@code crush} feet from its body. */
    private static TrackBox topCrush(SitFile.SitTopCrush car, int modelHeight) {
        TrackBox box = new TrackBox();
        place(box, car.positionFt());
        box.setTheta((float) car.theta());
        box.setPhi((float) car.phi());
        box.setPsi((float) car.psi());
        size(box, car.sizeFt(), modelHeight);
        box.setModelName(car.modelName());
        box.setCrushName(car.cabModelName());
        box.setCrushX((float) (car.position2Ft()[0] - car.positionFt()[0]));
        box.setCrushY((float) (car.position2Ft()[2] - car.positionFt()[2]));
        box.setCrushZ((float) (car.position2Ft()[1] - car.positionFt()[1]));
        box.setMass((float) car.mass());
        motion(box, car.bvel(), car.rates());
        box.setType(TrackBoxObjectType.TYPE_CRUSH);
        return box;
    }

    private static void size(TrackBox box, double[] sizeFt, int modelHeight) {
        box.setLength(sizeFt == null ? 64 : (int) sizeFt[0]);
        box.setWidth(sizeFt == null ? 64 : (int) sizeFt[1]);
        box.setHeight(sizeFt == null ? modelHeight : (int) sizeFt[2]);
    }

    private static void motion(TrackBox box, double[] bvel, double[] rates) {
        if (bvel != null) {
            box.setBvel(new float[] {(float) bvel[0], (float) bvel[2], (float) bvel[1]});
        }
        if (rates != null) {
            box.setP((float) rates[0]);
            box.setQ((float) rates[1]);
            box.setR((float) rates[2]);
        }
    }

    private static void place(TrackBox box, double[] feet) {
        int[] position = position(feet);
        // The file has two decimals of a height kept in 256ths: the nearest one gives the same text back.
        long height = feet == null ? 0 : Math.round(feet[1] * 128);
        position[2] = (int) (height / 256);
        box.setPosition(position);
        box.setzFraction((short) (height % 256));
    }

    /** Feet to half feet across and two-foot steps up. Traxx drops the half feet its own files have. */
    static int[] position(double[] feet) {
        return feet == null ? new int[3] : new int[] {(int) (2 * feet[0]), (int) (2 * feet[2]), (int) (feet[1] / 2)};
    }

    static void courses(TrackDocument document, SitFile.MtmSit sit) {
        if (sit.primaryCourse() != null) {
            segments(document.getPrimaryCourse(), sit.primaryCourse());
        }
        for (SitFile.SitCourse from : sit.extendedCourses()) {
            // Trucks name their course by its slot, so an empty one before it stays.
            while (document.getExtendedCourses().size() <= from.slot()) {
                document.getExtendedCourses().add(new TrackCourse());
            }
            segments(document.getExtendedCourses().get(from.slot()), from);
        }
    }

    private static void segments(TrackCourse course, SitFile.SitCourse from) {
        for (SitFile.SitCourseSegment part : from.segments()) {
            TrackCourseSegment segment = new TrackCourseSegment();
            segment.setStart(position(part.startFt()));
            segment.setEnd(position(part.endFt()));
            segment.setSpeedLimit((int) part.speedLimit());
            segment.setTrackWidth((int) part.trackWidthFt());
            course.getSegments().add(segment);
        }
    }

    /** Every object's height over the ground, as Traxx sets it after a load; never negative. */
    static void groundHeights(TrackDocument document) {
        for (TrackBox box : document.getBoxes()) {
            int[] at = box.getPosition();
            box.setHeightAboveGround(Math.max(0, at[2] - document.getTerrain().interpolateHeightAt(at[0], at[1])));
        }
    }

    /** Up to {@code length} characters of the level's file name, which Traxx names a track's files by. */
    static String prefix(String lvlName, int length) {
        String title = TrackDocument.modelBasenameKey(lvlName);
        int dot = title.indexOf('.');
        String stem = dot >= 0 ? title.substring(0, dot) : title;
        return stem.substring(0, Math.min(length, stem.length()));
    }
}
