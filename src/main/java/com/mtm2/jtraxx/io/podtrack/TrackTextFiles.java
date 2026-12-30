package com.mtm2.jtraxx.io.podtrack;

import com.mtm2.jtraxx.domain.track.AnimatedTexture;
import com.mtm2.jtraxx.domain.track.ArenaParameters;
import com.mtm2.jtraxx.domain.track.TrackBox;
import com.mtm2.jtraxx.domain.track.TrackCourse;
import com.mtm2.jtraxx.domain.track.TrackCourseSegment;
import com.mtm2.jtraxx.domain.track.TrackDocument;
import com.mtm2.jtraxx.domain.track.TrackTexture;
import com.mtm2.jtraxx.domain.track.TrackTruck;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;
import java.util.function.Predicate;

/**
 * The text files of a track, line for line as Traxx 1.5.12 writes them ({@code WriteSITFile}, {@code WriteLVLFile},
 * {@code WriteTEXFile}, {@code WriteTTYFile} and {@code WriteANIFile} in TrackPODFile.cpp).
 */
final class TrackTextFiles {
    private static final int TYPE_RAMP = 99;
    private static final int TYPE_TOP_CRUSH = 98;
    private static final int COURSES = 4;
    private static final int TRUCKS = 9;
    private static final int LAP_TIMES = 20;
    /** The length every track gets: Traxx never measures its course. */
    private static final double TRACK_LENGTH = 5000;
    private static final int ANIMATION_TICKS = 65;
    private static final String STARS = "*********************************************";

    private final StringBuilder out = new StringBuilder();
    private final TrackDocument track;

    private TrackTextFiles(TrackDocument track) {
        this.track = track;
    }

    // ---- WORLD\<prefix>.SIT

    static byte[] sit(TrackDocument track) {
        TrackTextFiles file = new TrackTextFiles(track);
        file.sit();
        return file.bytes();
    }

    private void sit() {
        String prefix = track.getPrefix();
        String picture = prefix.substring(0, Math.min(7, prefix.length()));
        line(prefix + ".lvl");
        line("!Race Track Name", track.getTrackName());
        line("Race Track Locale", track.getLocaleName());
        line("Track Longtitude, Latitude", "7947984,7947988");
        line("Track Logo .BMP file", picture + "S.BMP");
        line("Track Map .BMP file", isBitmap(track.getLargeBitmap()) ? picture + "L.BMP" : cString(track.getLargeBitmap(), 0));
        line("Track Fly-By .AVI file", "Sonic");
        line("Track Announcer .WAV file", "Track");
        line("Track Description .TXT file", "0,0");
        line("Track Race Type", String.valueOf(track.getTrackType().legacyValue()));
        line("@Redbook Audio Track", "2");
        if (track.isMtm2()) {
            line("!ambient sound,track length,weather mask",
                    track.getAmbientSound() + "," + fixed(TRACK_LENGTH, 6) + "," + track.getWeatherMask());
        }
        line("viewmode,spotd,spotp,spoth,zoom", "0,16384,-16383,24832,98304");
        line("$racetime, raceStartTime, dragDebugTimer", "0.000000,0.000000,0.000000");
        line("controlflag, autoShift, autoStage, bothStaged, bothStagedPrev", "0,1,0,0,0");
        line("stageComFlag, bonusLapFlag", "0,0");

        line("*** Your Truck (Not used anymore) ***");
        truck(0);
        line("*** Vehicles ***", String.valueOf(TRUCKS - 1));
        for (int i = 1; i < TRUCKS; i++) {
            truck(i);
        }

        List<TrackBox> ramps = boxes(box -> box.getType() == TYPE_RAMP);
        line("*** Ramps ***", String.valueOf(ramps.size()));
        for (TrackBox ramp : ramps) {
            line(STARS, "ipos", triple(half(ramp.getPosition()[0]), height(ramp), half(ramp.getPosition()[1])));
            line("theta,phi,psi", triple(ramp.getTheta(), ramp.getPhi(), ramp.getPsi()));
            line("length,width,height", triple(ramp.getLength(), ramp.getWidth(), ramp.getHeight()));
            motion(ramp);
        }

        List<TrackBox> boxes = boxes(box -> box.getType() != TYPE_RAMP && box.getType() != TYPE_TOP_CRUSH);
        line("*** Boxes ***", String.valueOf(boxes.size()));
        for (TrackBox box : boxes) {
            line(STARS, "ipos", triple(half(box.getPosition()[0]), height(box), half(box.getPosition()[1])));
            line("theta,phi,psi", triple(box.getTheta(), box.getPhi(), box.getPsi()));
            if (isEmpty(box.getModelName())) {
                line("length,width,height", triple(box.getLength(), box.getWidth(), box.getHeight()));
            } else {
                line("model", bareName(box.getModelName()));
            }
            motion(box);
            line("!type,flags", box.getType() + "," + box.getFlags());
            line("priority", String.valueOf(box.getPriority()));
            line("@sound effect entries", soundName(box.getSoundImpact()), soundName(box.getSoundContinuous()), "0,0");
        }
        line("*** Cylinders ***", "0");

        List<TrackBox> crushes = boxes(box -> box.getType() == TYPE_TOP_CRUSH);
        line("*** Top Crush ***", String.valueOf(crushes.size()));
        for (TrackBox crush : crushes) {
            float x = half(crush.getPosition()[0]);
            float y = half(crush.getPosition()[1]);
            float z = height(crush);
            line(STARS, "ipos", triple(x, z, y));
            line("ipos2", triple(x + crush.getCrushX(), z + crush.getCrushZ(), y + crush.getCrushY()));
            line("theta,phi,psi", triple(crush.getTheta(), crush.getPhi(), crush.getPsi()));
            line("modelName", isEmpty(crush.getModelName()) ? "NULL" : bareName(crush.getModelName()));
            line("cabModelName", isEmpty(crush.getCrushName()) ? "NULL" : bareName(crush.getCrushName()));
            motion(crush);
        }

        line("*** Course ***", "c1Count,course_direction");
        course(track.getPrimaryCourse());
        line("@*********** Extended Course Definitions *************", String.valueOf(COURSES));
        for (int i = 0; i < COURSES; i++) {
            line("[Course " + (i + 1) + "] c1Count,course_direction");
            course(i < track.getExtendedCourses().size() ? track.getExtendedCourses().get(i) : new TrackCourse());
        }
        backdrop();
    }

    private void truck(int index) {
        TrackTruck truck = index < track.getTrucks().size() ? track.getTrucks().get(index) : new TrackTruck();
        int[] position = truck.getPosition();
        line(STARS);
        line("truckFile", truck.getName() == null ? "" : truck.getName());
        line("ipos", triple(half(position[0]), 2f * position[2], half(position[1])));
        line("bvel", "0,0,0");
        line("theta,phi,psi", triple(truck.getTheta(), truck.getPhi(), truck.getPsi()));
        line("p,q,r", "0,0,0");
        line("faxle.angle,faxle.steering_angle", "0,0");
        line("faxle.rtire.on_gnd,faxle.ltire.on_gnd", "-1,1");
        line("raxle.angle,raxle.steering_angle", "0,0");
        line("raxle.rtire.on_gnd,raxle.ltire.on_gnd", "-1,1");
        line("xm.gear", "4");
        line("ap.autopilot,ap.cnumber", "0,1");
        line("ap.speed_control,ap.course_control,ap.lasterror", "0,0,0");
        line("!ap.courseToFollow", String.valueOf(index == 0 ? 0 : truck.getCourse()));
        line("$heliTimer,heliTheta,heliPhi,heliPsi", "0,0,0,0");
        line("heliPos", "0,0,0");
        line("^segments,laps,staged,bonusLaps,finishedRace,nextcheckpoint", "0,0,0,0,0,0");
        line("totalracetime,fastestLap,dragTimer", "0,0,0");
        for (int lap = 0; lap < LAP_TIMES; lap++) {
            line("***Lap time***", "0", "*****Checkpoint times*****");
            for (int i = 0; i < 20; i++) {
                line("0");
            }
        }
    }

    private void motion(TrackBox box) {
        float[] velocity = box.getBvel();
        line("mass", fixed(box.getMass(), 6));
        line("bvel", triple(velocity[0], velocity[2], velocity[1]));
        line("p,q,r", triple(box.getP(), box.getQ(), box.getR()));
    }

    private void course(TrackCourse course) {
        List<TrackCourseSegment> segments = course.getSegments();
        line(segments.size() + ",0");
        for (int i = 0; i < segments.size(); i++) {
            TrackCourseSegment segment = segments.get(i);
            int[] start = segment.getStart();
            int[] end = segment.getEnd();
            line(STARS + " " + (2 * i + 1));
            line("ctype,cspeed_type", "1,0");
            line("cstart", triple(half(start[0]), 2f * start[2], half(start[1])));
            line("cend", triple(half(end[0]), 2f * end[2], half(end[1])));
            line("cdec_point,cspeed,lastentry", "30.000000,0.000000,0");
            line("&cSpeedLimit,cTrackWidth", fixed(segment.getSpeedLimit(), 6) + "," + fixed(segment.getTrackWidth(), 6));
        }
    }

    private void backdrop() {
        ArenaParameters arena = track.getArena();
        String model = track.getBackdrop() == null ? "" : bareName(track.getBackdrop().getName());
        line("*** Stadium ***");
        if (arena.isArena() && track.isMtm2()) {
            line("!stadiumFlag,x,z,sx,sz,stadiumModelName",
                    "1," + arena.getX() + "," + arena.getY() + "," + arena.getSx() + "," + arena.getSy() + "," + model);
        } else {
            line("stadiumFlag,stadiumModelName", arena.isArena() ? "1," + model : "0,none");
        }
        boolean isBackdrop = !arena.isArena() && !model.isEmpty();
        line("*** Backdrop ***", "backdropType,backdropCount", isBackdrop ? "0,1" : "0,0");
        line("backdropModelName", isBackdrop ? model : "");
    }

    private List<TrackBox> boxes(Predicate<TrackBox> wanted) {
        return track.getBoxes().stream().filter(wanted).toList();
    }

    private static float half(int position) {
        return position / 2f;
    }

    private static float height(TrackBox box) {
        return 2f * box.getPosition()[2] + box.getzFraction() / 128f;
    }

    // ---- LEVELS\<prefix>.LVL

    static byte[] lvl(TrackDocument track) {
        TrackTextFiles file = new TrackTextFiles(track);
        boolean mtm2 = track.isMtm2();
        String prefix = track.getPrefix().toLowerCase(Locale.ROOT);
        file.line(mtm2 ? "0" : "4");
        file.line(prefix + ".txt", prefix + ".raw", prefix + ".clr", prefix + ".act", prefix + ".tex", "zero.raw");
        file.line(prefix + ".pup", prefix + ".ani", prefix + ".tdf");
        file.line(mtm2 ? "cloudy2.raw" : "aliensky.raw", mtm2 ? "cloudy2.act" : "earthsky.act");
        file.line(prefix + ".def", prefix + ".nav");
        file.line(musicName(track, prefix).toLowerCase(Locale.ROOT));
        file.line(prefix + ".fog", prefix + ".lte");
        file.line(ints(track.getSunVector()), String.valueOf(track.getShadowIntensity()));
        file.line(ints(track.getSunPosition()), String.valueOf(track.getSunIntensity()));
        file.line(String.valueOf(track.getLevelValue()));
        if (mtm2 && track.getWaterLevel() > 0) {
            file.line("!waterHeight", String.valueOf(4 * track.getWaterLevel()));
        }
        return file.bytes();
    }

    private static String musicName(TrackDocument track, String prefix) {
        byte[] music = track.getMusicData();
        if (isWave(music)) {
            return prefix + ".wav";
        }
        return isStockMusic(music) ? cString(music, 6) : prefix + ".mod";
    }

    /** Music kept as a name, {@code MUSIC\name.wav}, instead of a file. */
    static boolean isStockMusic(byte[] music) {
        return startsWith(music, "MUSIC");
    }

    static boolean isWave(byte[] music) {
        return startsWith(music, "RIFF");
    }

    // ---- DATA\<prefix>.TEX, .TTY and .ANI

    static byte[] tex(TrackDocument track) {
        TrackTextFiles file = new TrackTextFiles(track);
        file.line(String.valueOf(track.getTextures().size()));
        for (TrackTexture texture : track.getTextures()) {
            file.line(bareName(texture.getName()));
        }
        return file.bytes();
    }

    static byte[] tty(TrackDocument track) {
        TrackTextFiles file = new TrackTextFiles(track);
        List<TrackTexture> typed = track.getTextures().stream().filter(texture -> texture.getType() != 0).toList();
        file.line(String.valueOf(typed.size()));
        for (TrackTexture texture : typed) {
            file.line(bareName(texture.getName()) + "," + (100 * texture.getType() + texture.getDepth()));
        }
        return file.bytes();
    }

    static byte[] ani(TrackDocument track) {
        TrackTextFiles file = new TrackTextFiles(track);
        file.line(String.valueOf(track.getAnimatedTextures().size()));
        for (AnimatedTexture animation : track.getAnimatedTextures()) {
            List<String> frames = animation.getFrameTextureNames().stream().map(TrackTextFiles::bareName).toList();
            file.line(frames.isEmpty() ? "NULL.RAW" : frames.get(0), frames.size() + "," + ANIMATION_TICKS * animation.getPeriod());
            frames.forEach(file::line);
        }
        return file.bytes();
    }

    // ---- helpers

    private void line(String... lines) {
        for (String line : lines) {
            out.append(line).append("\r\n");
        }
    }

    private byte[] bytes() {
        return out.toString().getBytes(StandardCharsets.ISO_8859_1);
    }

    /** A name without its folder: what follows the first backslash. */
    static String bareName(String name) {
        return name == null ? "" : name.substring(name.indexOf('\\') + 1);
    }

    /** Traxx's icon slot holds either a picture or the name of a stock one. Nothing means the track's own. */
    static boolean isBitmap(byte[] data) {
        return data == null || data.length == 0 || data[0] == 'B';
    }

    private static String soundName(String name) {
        return isEmpty(name) ? "NULL.WAV" : name;
    }

    private static boolean isEmpty(String text) {
        return text == null || text.isEmpty();
    }

    private static boolean startsWith(byte[] data, String text) {
        return data != null && data.length >= text.length()
                && new String(data, 0, text.length(), StandardCharsets.ISO_8859_1).equals(text);
    }

    private static String cString(byte[] data, int from) {
        int end = from;
        while (end < data.length && data[end] != 0 && data[end] != '\r' && data[end] != '\n') {
            end++;
        }
        return new String(data, from, end - from, StandardCharsets.ISO_8859_1);
    }

    private static String ints(int[] values) {
        return values[0] + "," + values[1] + "," + values[2];
    }

    private static String triple(float x, float y, float z) {
        return fixed(x, 2) + "," + fixed(y, 2) + "," + fixed(z, 2);
    }

    /**
     * C's {@code %.<places>f} as the Visual C++ of Traxx's time did it: the exact value, halves away from zero, and a
     * minus sign kept on a negative that rounds to nothing.
     */
    static String fixed(double value, int places) {
        if (Double.isNaN(value) || Double.isInfinite(value)) {
            value = 0;
        }
        String digits = new BigDecimal(Math.abs(value)).setScale(places, RoundingMode.HALF_UP).toPlainString();
        return value < 0 || (value == 0 && 1 / value < 0) ? "-" + digits : digits;
    }
}
