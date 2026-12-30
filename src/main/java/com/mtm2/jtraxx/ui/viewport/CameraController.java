package com.mtm2.jtraxx.ui.viewport;

import com.mtm2.jtraxx.app.TrackViewSupport;
import com.mtm2.jtraxx.domain.track.TrackDocument;
import com.mtm2.jtraxx.render.api.ViewportDefinition;
import com.mtm2.jtraxx.render.pick.ViewportPicker;
import java.awt.GridLayout;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.function.IntConsumer;
import java.util.function.Supplier;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JSpinner;
import javax.swing.SpinnerNumberModel;
import javax.swing.Timer;

/** Where the eye is, in the 3D view and over the map, and the keys that move it. */
public final class CameraController {
    public static final int MAX_ALTITUDE = 8192;
    public static final double MAX_PITCH = 89;
    private static final int TICK_MILLIS = 33;
    /** The map moves by an eighth of what it shows. */
    private static final int MAP_STEP = ViewportDefinition.GRID_CELL_SIZE / 8;
    private static final int FORWARD = 0;
    private static final int STRAFE = 1;
    private static final int RISE = 2;
    private static final int TURN = 3;
    private static final int PITCH = 4;
    /** Key, axis and direction. */
    private static final Map<Integer, int[]> KEYS = Map.ofEntries(
            Map.entry(KeyEvent.VK_UP, new int[] {FORWARD, 1}),
            Map.entry(KeyEvent.VK_NUMPAD8, new int[] {FORWARD, 1}),
            Map.entry(KeyEvent.VK_DOWN, new int[] {FORWARD, -1}),
            Map.entry(KeyEvent.VK_NUMPAD2, new int[] {FORWARD, -1}),
            Map.entry(KeyEvent.VK_COMMA, new int[] {STRAFE, -1}),
            Map.entry(KeyEvent.VK_PERIOD, new int[] {STRAFE, 1}),
            Map.entry(KeyEvent.VK_A, new int[] {RISE, 1}),
            Map.entry(KeyEvent.VK_Z, new int[] {RISE, -1}),
            Map.entry(KeyEvent.VK_LEFT, new int[] {TURN, -1}),
            Map.entry(KeyEvent.VK_NUMPAD4, new int[] {TURN, -1}),
            Map.entry(KeyEvent.VK_RIGHT, new int[] {TURN, 1}),
            Map.entry(KeyEvent.VK_NUMPAD6, new int[] {TURN, 1}),
            Map.entry(KeyEvent.VK_PAGE_UP, new int[] {PITCH, 1}),
            Map.entry(KeyEvent.VK_NUMPAD9, new int[] {PITCH, 1}),
            Map.entry(KeyEvent.VK_PAGE_DOWN, new int[] {PITCH, -1}),
            Map.entry(KeyEvent.VK_NUMPAD3, new int[] {PITCH, -1}));

    /** A place to look from. */
    public record Place(int x, int y, int z, double yaw, double pitch) {
    }

    private record Saved(Place eye, int mapX, int mapY) {
    }

    private final Supplier<TrackDocument> document;
    private final Runnable moved;
    private final IntConsumer mapZoom;
    private final JSpinner x = spinner(8192, 0, ViewportDefinition.TRACK_WORLD_SIZE, 32);
    private final JSpinner y = spinner(8192, 0, ViewportDefinition.TRACK_WORLD_SIZE, 32);
    private final JSpinner z = spinner(1800, 0, MAX_ALTITUDE, 32);
    private final JSpinner yaw = spinner(35, -360, 360, 1);
    private final JSpinner pitch = spinner(-24, -MAX_PITCH, MAX_PITCH, 1);
    private final JCheckBox lock = new JCheckBox("Lock altitude");
    private final JPanel panel = new JPanel(new GridLayout(0, 2, 6, 6));
    private final Set<Integer> held = new HashSet<>();
    private final Timer timer = new Timer(TICK_MILLIS, event -> tick());

    private boolean settingControls;
    private boolean mapMode;
    private int mapX = 8192;
    private int mapY = 8192;
    private int mapCells = 128;
    private int moveStep = 10;
    private double turnStep = 3;
    private double acceleration = 4;
    private boolean fast;
    private double forwardSpeed;
    private double strafeSpeed;
    private Saved saved;

    /**
     * @param moved called whenever the view has changed
     * @param mapZoom asked to show this many more cells of the map
     */
    public CameraController(
            JComponent view, Supplier<TrackDocument> document, Runnable moved, IntConsumer mapZoom) {
        this.document = document;
        this.moved = moved;
        this.mapZoom = mapZoom;
        row("Camera X", x);
        row("Camera Y", y);
        row("Camera Z", z);
        row("Yaw", yaw);
        row("Pitch", pitch);
        JButton reset = new JButton("Reset");
        reset.addActionListener(event -> resetToTrack());
        panel.add(reset);
        panel.add(lock);
        for (JSpinner spinner : new JSpinner[] {x, y, z, yaw, pitch}) {
            spinner.addChangeListener(event -> {
                if (!settingControls) {
                    moved.run();
                }
            });
        }
        view.addKeyListener(new KeyAdapter() {
            @Override
            public void keyPressed(KeyEvent event) {
                fast = event.isShiftDown();
                if (!event.isConsumed() && !event.isControlDown() && !event.isMetaDown() && !event.isAltDown()) {
                    pressed(event);
                }
            }

            @Override
            public void keyReleased(KeyEvent event) {
                fast = event.isShiftDown();
                held.remove(event.getKeyCode());
            }
        });
        view.addFocusListener(new FocusAdapter() {
            @Override
            public void focusLost(FocusEvent event) {
                held.clear();
                fast = false;
            }
        });
    }

    private static JSpinner spinner(double value, double low, double high, double step) {
        JSpinner spinner = new JSpinner(new SpinnerNumberModel(value, low, high, step));
        spinner.setEditor(new JSpinner.NumberEditor(spinner, "0.#"));
        return spinner;
    }

    private void row(String label, JSpinner spinner) {
        panel.add(new JLabel(label));
        panel.add(spinner);
    }

    public JPanel panel() {
        return panel;
    }

    public Place place() {
        return new Place((int) value(x), (int) value(y), (int) value(z), value(yaw), value(pitch));
    }

    private static double value(JSpinner spinner) {
        return ((Number) spinner.getValue()).doubleValue();
    }

    public void moveTo(Place place) {
        settingControls = true;
        x.setValue(clamp(place.x(), 0, extent()));
        y.setValue(clamp(place.y(), 0, extent()));
        z.setValue(clamp(place.z(), 0, MAX_ALTITUDE));
        yaw.setValue(Math.IEEEremainder(place.yaw(), 360));
        pitch.setValue(clamp(place.pitch(), -MAX_PITCH, MAX_PITCH));
        settingControls = false;
        moved.run();
    }

    private double extent() {
        TrackDocument track = document.get();
        return track == null ? ViewportDefinition.TRACK_WORLD_SIZE : track.trackWorldExtent();
    }

    public boolean isLocked() {
        return lock.isSelected();
    }

    public void setLocked(boolean locked) {
        lock.setSelected(locked);
    }

    /** Lets the menu follow the lock. */
    public void onLockChanged(Runnable listener) {
        lock.addItemListener(event -> listener.run());
    }

    public int moveStep() {
        return moveStep;
    }

    public double turnStep() {
        return turnStep;
    }

    public double acceleration() {
        return acceleration;
    }

    public void setSpeeds(int newMoveStep, double newTurnStep, double newAcceleration) {
        moveStep = (int) clamp(newMoveStep, 8, 256);
        turnStep = clamp(newTurnStep, 0.25, 10);
        acceleration = clamp(newAcceleration, 1, 4);
    }

    /** Whether the keys move the map instead of the eye. */
    public void setMapMode(boolean mapMode) {
        this.mapMode = mapMode;
    }

    /** How many cells the map shows across. */
    public void setMapCells(int cells) {
        mapCells = cells;
    }

    public int mapX() {
        return mapX;
    }

    public int mapY() {
        return mapY;
    }

    public void centreMap(int newX, int newY) {
        mapX = (int) clamp(newX, 0, extent());
        mapY = (int) clamp(newY, 0, extent());
    }

    /** Looks at the track from its usual place. */
    public void resetToTrack() {
        TrackDocument track = document.get();
        if (track == null) {
            return;
        }
        double size = Math.max(ViewportDefinition.TRACK_WORLD_SIZE, extent());
        ((SpinnerNumberModel) x.getModel()).setMaximum(size);
        ((SpinnerNumberModel) y.getModel()).setMaximum(size);
        int[] centre = TrackViewSupport.computeSuggestedCenter(track);
        centreMap(centre[0], centre[1]);
        TrackViewSupport.PerspectiveDefaults defaults = TrackViewSupport.computePerspectiveDefaults(track);
        moveTo(new Place(defaults.cameraX(), defaults.cameraY(), defaults.cameraZ(),
                defaults.yawDegrees(), defaults.pitchDegrees()));
    }

    public void saveLocation() {
        saved = new Saved(place(), mapX, mapY);
    }

    /** @return false when no location was saved */
    public boolean returnToSavedLocation() {
        if (saved == null) {
            return false;
        }
        centreMap(saved.mapX(), saved.mapY());
        moveTo(saved.eye());
        return true;
    }

    /** Another track is open. */
    public void forgetSavedLocation() {
        saved = null;
    }

    public void lookNorth() {
        Place now = place();
        moveTo(new Place(now.x(), now.y(), now.z(), 0, now.pitch()));
    }

    public void lookLevel() {
        Place now = place();
        moveTo(new Place(now.x(), now.y(), now.z(), now.yaw(), 0));
    }

    private void pressed(KeyEvent event) {
        if (document.get() == null) {
            return;
        }
        int code = event.getKeyCode();
        if (KEYS.containsKey(code)) {
            held.add(code);
            timer.start();
            event.consume();
        } else if (code == KeyEvent.VK_HOME || code == KeyEvent.VK_NUMPAD7) {
            lookNorth();
        } else if (code == KeyEvent.VK_NUMPAD5 || code == KeyEvent.VK_CLEAR || code == KeyEvent.VK_BEGIN) {
            lookLevel();
        }
    }

    private void tick() {
        int[] axes = new int[5];
        for (int code : held) {
            int[] key = KEYS.get(code);
            axes[key[0]] = key[1];
        }
        if (held.isEmpty() || document.get() == null) {
            timer.stop();
            forwardSpeed = 0;
            strafeSpeed = 0;
        } else if (mapMode) {
            moveMap(axes);
        } else {
            moveEye(axes);
        }
    }

    private void moveMap(int[] axes) {
        int step = Math.max(ViewportDefinition.GRID_CELL_SIZE, mapCells * MAP_STEP) * (fast ? 2 : 1);
        int across = axes[STRAFE] + axes[TURN];
        if (across != 0 || axes[FORWARD] != 0) {
            centreMap(mapX + across * step, mapY + axes[FORWARD] * step);
            moved.run();
        }
        if (axes[RISE] != 0) {
            mapZoom.accept(2 * axes[RISE]);
        }
    }

    private void moveEye(int[] axes) {
        double target = fast ? acceleration : 1;
        double boost = fast ? Math.max(2.25, acceleration) : 1;
        forwardSpeed = axes[FORWARD] == 0 ? 0 : approach(forwardSpeed, axes[FORWARD] * target);
        strafeSpeed = axes[STRAFE] == 0 ? 0 : approach(strafeSpeed, axes[STRAFE] * target);
        Place now = place();
        double heading = Math.toRadians(now.yaw());
        double step = moveStep * boost;
        int newX = (int) clamp(now.x() + Math.round(
                (Math.sin(heading) * forwardSpeed + Math.cos(heading) * strafeSpeed) * step), 0, extent());
        int newY = (int) clamp(now.y() + Math.round(
                (Math.cos(heading) * forwardSpeed - Math.sin(heading) * strafeSpeed) * step), 0, extent());
        int newZ = now.z() + axes[RISE] * (int) Math.max(16, Math.round(step * 2 / 3));
        if (isLocked()) {
            newZ += ground(newX, newY) - ground(now.x(), now.y());
        }
        moveTo(new Place(newX, newY, newZ,
                now.yaw() + axes[TURN] * turnStep * target, now.pitch() + axes[PITCH] * turnStep * target));
    }

    private int ground(int atX, int atY) {
        int last = (int) extent() - 1;
        return ViewportPicker.ALTITUDE_SCALE * document.get().getTerrain()
                .interpolateHeightAt(Math.min(last, atX), Math.min(last, atY));
    }

    private double approach(double speed, double target) {
        double step = 0.18 * acceleration;
        return speed < target ? Math.min(target, speed + step) : Math.max(target, speed - step);
    }

    private static double clamp(double value, double low, double high) {
        return Math.max(low, Math.min(high, value));
    }
}
