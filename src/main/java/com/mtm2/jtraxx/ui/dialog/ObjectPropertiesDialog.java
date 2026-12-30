package com.mtm2.jtraxx.ui.dialog;

import static com.mtm2.jtraxx.domain.track.TrackBoxObjectType.TYPE_CHECKPOINT;
import static com.mtm2.jtraxx.domain.track.TrackBoxObjectType.TYPE_CRUSH;
import static com.mtm2.jtraxx.domain.track.TrackBoxObjectType.TYPE_RAMP;

import com.mtm2.jtraxx.domain.track.TrackBox;
import com.mtm2.jtraxx.domain.track.TrackBoxObjectType;
import com.mtm2.jtraxx.domain.track.TrackDocument;
import com.mtm2.jtraxx.domain.track.TrackModel;
import com.mtm2.jtraxx.editor.ObjectEditService;
import com.mtm2.jtraxx.editor.SoundService;
import com.mtm2.jtraxx.io.stock.StockAssets;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Frame;
import java.awt.GridLayout;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import javax.swing.BorderFactory;
import javax.swing.ButtonGroup;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JPanel;
import javax.swing.JRadioButton;
import javax.swing.JSpinner;
import javax.swing.JTextField;
import javax.swing.SpinnerNumberModel;

/**
 * Everything about one object. Size, height and angles show in the view while they change; the rest is applied by OK.
 */
public final class ObjectPropertiesDialog extends JDialog {
    private static final int TYPE_MOVING = 10;
    private static final double WHOLE_STEP = 256;

    private final TrackDocument document;
    private final TrackBox box;
    private final ObjectEditService service;
    private final Path soundFolder;
    private final Runnable preview;

    private final JComboBox<String> type = new JComboBox<>(TrackBoxObjectType.comboLabels());
    private final JSpinner sequence;
    private final JSpinner speedX;
    private final JSpinner speedY;
    private final JSpinner width;
    private final JSpinner length;
    private final JSpinner height;
    private final JSpinner mass;
    private final JSpinner aboveGround;
    private final JSpinner heading;
    private final JSpinner elevation;
    private final JSpinner tilt;
    private final JSpinner[] crushOffset = new JSpinner[3];
    private final JTextField crushName;
    private final JRadioButton[] levels = {
        new JRadioButton("Sparse"), new JRadioButton("Normal"), new JRadioButton("Complex"),
    };
    private final SoundField continuous = new SoundField(true);
    private final SoundField impact = new SoundField(false);
    /** Changes to the object that Cancel takes back. */
    private final Runnable restore;
    private boolean accepted;

    /** @param preview redraws the view */
    public ObjectPropertiesDialog(Frame owner, TrackDocument document, TrackBox box, ObjectEditService service,
            Path soundFolder, Runnable preview) {
        super(owner, "Object Properties", true);
        this.document = document;
        this.box = box;
        this.service = service;
        this.soundFolder = soundFolder;
        this.preview = preview;
        this.restore = restorer(box);

        type.setSelectedIndex(TrackBoxObjectType.storedTypeToComboIndex(box.getType()));
        type.setMaximumRowCount(type.getItemCount());
        sequence = whole(Math.max(0, box.getCheckpointSequence()), 0, 999);
        speedX = whole((int) box.getBvel()[0], -99999, 99999);
        speedY = whole((int) box.getBvel()[1], -99999, 99999);
        width = whole(box.getWidth(), 0, 99999);
        length = whole(box.getLength(), 0, 99999);
        height = whole(box.getHeight(), 0, 99999);
        mass = number((int) box.getMass(), -9_999_999, 9_999_999, 10, "0");
        aboveGround = number((256 * box.getHeightAboveGround() + box.getzFraction()) / WHOLE_STEP, -9999, 500, 0.1,
                "0.0#####");
        heading = angle(box.getPsi());
        elevation = angle(box.getPhi());
        tilt = angle(box.getTheta());
        float[] crush = {box.getCrushX(), box.getCrushY(), box.getCrushZ()};
        for (int i = 0; i < 3; i++) {
            crushOffset[i] = number(crush[i], -99999, 99999, 1, "0.0#####");
        }
        crushName = readOnly(box.getCrushName() == null ? "none" : box.getCrushName());
        ButtonGroup group = new ButtonGroup();
        for (JRadioButton level : levels) {
            group.add(level);
        }
        levels[Math.max(0, Math.min(2, box.getPriority()))].setSelected(true);
        continuous.show(box.getSoundContinuous());
        impact.show(box.getSoundImpact());

        JButton reset = DialogParts.button("Reset", "No mass or turn, standing on the ground", this::reset);
        DialogParts.finish(this, content(), this::accept, true, reset);
        type.addActionListener(event -> enableForType());
        enableForType();
        for (JSpinner spinner : List.of(width, length, height)) {
            spinner.addChangeListener(event -> {
                box.setWidth(whole(width));
                box.setLength(whole(length));
                box.setHeight(whole(height));
                preview.run();
            });
        }
        aboveGround.addChangeListener(event -> {
            service.setHeightAboveGround(document.getTerrain(), box, (int) (value(aboveGround) * WHOLE_STEP));
            preview.run();
        });
        heading.addChangeListener(event -> {
            box.setPsi(radians(heading));
            preview.run();
        });
        elevation.addChangeListener(event -> {
            box.setPhi(radians(elevation));
            preview.run();
        });
        tilt.addChangeListener(event -> {
            box.setTheta(radians(tilt));
            preview.run();
        });
    }

    /** @return whether the object was changed; when not, it is as it was before */
    public boolean showDialog() {
        setVisible(true);
        if (!accepted) {
            restore.run();
            preview.run();
        }
        return accepted;
    }

    private Component content() {
        DialogParts.Form top = new DialogParts.Form(null);
        top.row("Type", type, "vx", speedX, "vy", speedY);
        Component what = box.getModelName() == null || box.getModelName().isBlank()
                ? DialogParts.line(width, new javax.swing.JLabel("x"), length, new javax.swing.JLabel("x"), height)
                : readOnly(box.getModelName());
        top.row(what instanceof JTextField ? "Model" : "Size", what,
                "X", readOnly(Integer.toString(box.getPosition()[0])), "Y",
                readOnly(Integer.toString(box.getPosition()[1])));

        DialogParts.Form settings = new DialogParts.Form("Settings");
        settings.row("Mass (Lbs)", mass, "Above ground", aboveGround);
        settings.row("Orientation°", heading, "Elevation°", elevation, "Tilt°", tilt);

        DialogParts.Form sounds = new DialogParts.Form("Sounds");
        sounds.row("Cont.", continuous.panel());
        sounds.row("Impact", impact.panel());
        JPanel level = new JPanel(new GridLayout(0, 1));
        level.setBorder(BorderFactory.createTitledBorder("Level"));
        for (JRadioButton button : levels) {
            level.add(button);
        }
        JPanel middle = new JPanel(new BorderLayout(6, 0));
        middle.add(sounds, BorderLayout.CENTER);
        middle.add(level, BorderLayout.EAST);

        DialogParts.Form special = new DialogParts.Form("Checkpoint and top-crush");
        special.row("Sequence", sequence, "Cab offset", crushOffset[0], crushOffset[1], crushOffset[2], crushName);

        JPanel all = new JPanel();
        all.setLayout(new javax.swing.BoxLayout(all, javax.swing.BoxLayout.Y_AXIS));
        for (JComponent part : List.of(top, settings, middle, special)) {
            all.add(part);
        }
        return all;
    }

    private int chosenType() {
        return TrackBoxObjectType.comboIndexToStoredType(type.getSelectedIndex());
    }

    private void enableForType() {
        int now = chosenType();
        boolean plain = now != TYPE_RAMP && now != TYPE_CRUSH;
        sequence.setEnabled(now == TYPE_CHECKPOINT);
        speedX.setEnabled(now == TYPE_MOVING);
        speedY.setEnabled(now == TYPE_MOVING);
        if (!plain) {
            levels[0].setSelected(true);
        }
        for (JRadioButton level : levels) {
            level.setEnabled(plain);
        }
        continuous.setEnabled(plain);
        impact.setEnabled(plain);
        for (JSpinner offset : crushOffset) {
            offset.setEnabled(now == TYPE_CRUSH);
        }
        crushName.setEnabled(now == TYPE_CRUSH);
    }

    private void reset() {
        mass.setValue(0.0);
        heading.setValue(0.0);
        elevation.setValue(0.0);
        tilt.setValue(0.0);
        TrackModel model = document.getModels().stream()
                .filter(candidate -> TrackDocument.modelBasenameKey(candidate.getName())
                        .equals(TrackDocument.modelBasenameKey(box.getModelName())))
                .findFirst().orElse(null);
        aboveGround.setValue(model == null ? 0.0 : -model.getBaseZ() / WHOLE_STEP);
    }

    private void accept() {
        accepted = true;
        List<String> refusals = new ArrayList<>();
        int before = box.getType();
        int numberBefore = box.getCheckpointSequence();
        refusals.add(service.setType(document, box, chosenType()));
        box.setBvel(new float[] {whole(speedX), whole(speedY), box.getBvel().length > 2 ? box.getBvel()[2] : 0});
        if (whole(mass) != (int) box.getMass()) {
            box.setMass(whole(mass));
        }
        for (int i = 0; i < levels.length; i++) {
            if (levels[i].isSelected()) {
                box.setPriority(i);
            }
        }
        box.setCrushX((float) value(crushOffset[0]));
        box.setCrushY((float) value(crushOffset[1]));
        box.setCrushZ((float) value(crushOffset[2]));
        refusals.add(continuous.apply());
        refusals.add(impact.apply());
        if (box.getType() == TYPE_CHECKPOINT && (before != TYPE_CHECKPOINT || whole(sequence) != numberBefore)) {
            service.setCheckpointNumber(document, box, whole(sequence));
        }
        refusals.removeIf(java.util.Objects::isNull);
        if (!refusals.isEmpty()) {
            DialogParts.complain(this, getTitle(), String.join("\n\n", refusals));
        }
        dispose();
    }

    private static Runnable restorer(TrackBox box) {
        int[] position = box.getPosition().clone();
        int above = box.getHeightAboveGround();
        short fraction = box.getzFraction();
        float psi = box.getPsi();
        float phi = box.getPhi();
        float theta = box.getTheta();
        int width = box.getWidth();
        int length = box.getLength();
        int height = box.getHeight();
        return () -> {
            box.setPosition(position);
            box.setHeightAboveGround(above);
            box.setzFraction(fraction);
            box.setPsi(psi);
            box.setPhi(phi);
            box.setTheta(theta);
            box.setWidth(width);
            box.setLength(length);
            box.setHeight(height);
        };
    }

    private static JTextField readOnly(String text) {
        JTextField field = new JTextField(text, 7);
        field.setEditable(false);
        return field;
    }

    private static JSpinner angle(float radians) {
        double degrees = Math.toDegrees(radians) % 360;
        return number(Math.round((degrees < 0 ? degrees + 360 : degrees) * 1e5) / 1e5, 0, 360, 0.01, "0.0#####");
    }

    private static JSpinner whole(int value, int least, int most) {
        return number(value, least, most, 1, "0");
    }

    private static JSpinner number(double value, double least, double most, double step, String format) {
        JSpinner spinner = new JSpinner(new SpinnerNumberModel(
                value, Math.min(least, value), Math.max(most, value), step));
        JSpinner.NumberEditor editor = new JSpinner.NumberEditor(spinner, format);
        editor.getTextField().setColumns(5);
        spinner.setEditor(editor);
        spinner.setMinimumSize(new Dimension(60, spinner.getPreferredSize().height));
        return spinner;
    }

    private static double value(JSpinner spinner) {
        return ((Number) spinner.getValue()).doubleValue();
    }

    private static int whole(JSpinner spinner) {
        return ((Number) spinner.getValue()).intValue();
    }

    private static float radians(JSpinner spinner) {
        return (float) Math.toRadians(value(spinner));
    }

    /** A sound's name with a button for the game's sounds and one for a file. */
    private final class SoundField {
        private final boolean loops;
        private final JTextField name = readOnly("");
        private final JButton stock;
        private final JButton file;
        private byte[] wave;
        private boolean changed;

        SoundField(boolean loops) {
            this.loops = loops;
            stock = DialogParts.button("#", "Choose a sound of the game", this::chooseStock);
            file = DialogParts.button("...", "Load a WAV file", this::chooseFile);
        }

        JPanel panel() {
            return DialogParts.line(name, stock, file);
        }

        void setEnabled(boolean enabled) {
            stock.setEnabled(enabled);
            file.setEnabled(enabled);
        }

        void show(String sound) {
            name.setText(SoundService.title(sound));
        }

        private void chooseStock() {
            List<String[]> rows = (loops ? StockAssets.continuousSounds() : StockAssets.impactSounds()).stream()
                    .map(sound -> new String[] {sound.name(), sound.description()}).toList();
            String chosen =
                    new StockListDialog(ObjectPropertiesDialog.this, "Stock Sounds", rows, name.getText()).choose();
            if (chosen != null) {
                show(chosen);
                wave = null;
                changed = true;
            }
        }

        private void chooseFile() {
            Path path = DialogParts.open(ObjectPropertiesDialog.this, soundFolder,
                    loops ? "Select Continuous Sound WAV" : "Select Impact Sound WAV", "WAV files (*.wav)", "wav");
            if (path == null) {
                return;
            }
            try {
                wave = Files.readAllBytes(path);
                show(path.getFileName().toString());
                changed = true;
            } catch (IOException e) {
                DialogParts.complain(ObjectPropertiesDialog.this, "Sound", "Cannot read " + path + ":\n" + e.getMessage());
            }
        }

        String apply() {
            return changed ? SoundService.assign(document, box, loops, name.getText(), wave) : null;
        }
    }
}
