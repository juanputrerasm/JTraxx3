package com.mtm2.jtraxx.ui.viewport;

import com.mtm2.jtraxx.domain.track.TrackCourse;
import com.mtm2.jtraxx.domain.track.TrackCourseSegment;
import com.mtm2.jtraxx.domain.track.TrackTruck;
import com.mtm2.jtraxx.editor.CourseEditService;
import com.mtm2.jtraxx.render.pick.ViewportPicker;
import com.mtm2.jtraxx.ui.panel.Pointer;
import com.mtm2.jtraxx.ui.panel.ViewportOverlay;
import java.awt.Color;
import java.awt.GridLayout;
import java.util.List;
import javax.swing.ButtonGroup;
import javax.swing.JCheckBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JRadioButton;
import javax.swing.JSpinner;
import javax.swing.SpinnerNumberModel;

/** Lays out the course the computer trucks follow, and the trucks at its start. */
public final class CourseTool extends EditorTool {
    private static final int COURSES = 5;
    private static final int TRUCK_CLEARANCE = 4;

    private final CourseEditService service = new CourseEditService();
    private final JCheckBox alwaysShowMain = new JCheckBox("Always show main", true);
    private final JRadioButton[] courseButtons = new JRadioButton[COURSES];
    private final JPanel panel = new JPanel(new GridLayout(0, 1, 2, 2));

    private int course;
    /** The course point under the mouse, as {@link ViewportPicker#coursePoint} counts them, or -1. */
    private int point = -1;
    /** The truck under the mouse when no course point is, or -1. */
    private int truck = -1;
    private boolean moving;

    public CourseTool(EditorHost host) {
        super(host);
        ButtonGroup group = new ButtonGroup();
        for (int i = 0; i < COURSES; i++) {
            int which = i;
            courseButtons[i] = new JRadioButton(i == 0 ? "Main (0)" : "Extended " + i, i == 0);
            courseButtons[i].addActionListener(event -> {
                course = which;
                point = -1;
                host.redraw();
            });
            group.add(courseButtons[i]);
            panel.add(courseButtons[i]);
        }
        alwaysShowMain.addActionListener(event -> host.redraw());
        panel.add(alwaysShowMain);
    }

    @Override
    JComponent panel() {
        return panel;
    }

    /** The course being edited: 0 for the main one, 1 to 4 for the extended ones. */
    public int selectedCourse() {
        return course;
    }

    public boolean alwaysShowsMain() {
        return alwaysShowMain.isSelected();
    }

    private TrackCourse current() {
        return service.course(document(), course);
    }

    private List<TrackCourseSegment> segments() {
        TrackCourse current = current();
        return current == null ? List.of() : current.getSegments();
    }

    @Override
    void hover(Pointer pointer) {
        super.hover(pointer);
        point = -1;
        truck = -1;
        if (pointer != null) {
            ViewportPicker picker = host.picker();
            point = current() == null ? -1 : picker.coursePoint(current(), pointer.x(), pointer.y());
            truck = point >= 0 ? -1 : picker.truck(pointer.x(), pointer.y());
        }
    }

    @Override
    void press(Pointer pointer) {
        host.select(truck >= 0 ? document().getTrucks().get(truck) : null);
    }

    @Override
    void drag(Pointer pointer, int dx, int dy) {
        ViewportPicker.Ground target = host.picker().ground(pointer.x(), pointer.y());
        if (target == null || point < 0 && truck < 0) {
            return;
        }
        if (!moving) {
            moving = host.begin(point >= 0 ? "Move Course Point" : "Move Truck");
            if (!moving) {
                return;
            }
        }
        int[] position = target.position();
        if (point < 0) {
            position[2] += TRUCK_CLEARANCE;
            document().getTrucks().get(truck).setPosition(position);
        } else if ((point & 1) == 0) {
            segments().get(point >> 1).setStart(position);
        } else {
            segments().get(point >> 1).setEnd(position);
        }
        ground = target;
        host.redraw();
    }

    @Override
    void release() {
        if (moving) {
            moving = false;
            host.commit();
            if (point < 0) {
                host.sceneChanged();
            }
        }
    }

    @Override
    void doubleClick(Pointer pointer) {
        if (truck >= 0) {
            host.showProperties();
        }
    }

    @Override
    void fillMenu(JPopupMenu menu) {
        boolean editable = host.isEditable();
        if (truck >= 0) {
            TrackTruck chosen = document().getTrucks().get(truck);
            host.select(chosen);
            item(menu, "Properties", editable, host::showProperties);
            item(menu, "Reverse", editable, () -> changeScene("Reverse Truck",
                    () -> chosen.setPsi((float) ((chosen.getPsi() + Math.PI) % (2 * Math.PI)))));
            return;
        }
        int hovered = point;
        boolean onSegment = editable && hovered >= 0;
        item(menu, "Insert Segment", onSegment || editable && ground != null && segments().isEmpty(),
                () -> insert(hovered));
        item(menu, "Delete Segment", onSegment, () -> {
            change("Delete Segment", () -> current().getSegments().remove(hovered >> 1));
            point = -1;
        });
        item(menu, "Reverse", onSegment,
                () -> change("Reverse Segment", () -> service.reverse(segments().get(hovered >> 1))));
        item(menu, "Speed Limit...", onSegment, () -> askSpeed(hovered >> 1));
        menu.addSeparator();
        item(menu, "Generate from Main",
                editable && course > 0 && !document().getPrimaryCourse().getSegments().isEmpty(),
                () -> change("Generate Course", () -> service.generate(document(), course)));
        item(menu, "Delete All Segments", editable && !segments().isEmpty(), () -> {
            change("Delete All Segments", () -> current().getSegments().clear());
            point = -1;
        });
    }

    private void insert(int beside) {
        if (beside >= 0) {
            change("Insert Segment", () -> service.insert(current(), beside >> 1, (beside & 1) == 1));
        } else {
            // The first segment of the main course takes the trucks along.
            changeScene("Start Course", () -> service.start(document(), course, ground.position()));
        }
        point = -1;
    }

    private void askSpeed(int segment) {
        JSpinner speed = new JSpinner(
                new SpinnerNumberModel(Math.min(127, service.speed(segments().get(segment))), 0, 127, 1));
        JCheckBox all = new JCheckBox("Set for all courses");
        JPanel form = new JPanel(new GridLayout(0, 1, 4, 4));
        form.add(new JLabel("Speed limit of segment " + (segment + 1)));
        form.add(speed);
        form.add(all);
        if (JOptionPane.showConfirmDialog(host.view(), form, "Speed Limit",
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) == JOptionPane.OK_OPTION) {
            change("Speed Limit", () -> service.setSpeed(
                    document(), course, segment, (Integer) speed.getValue(), all.isSelected()));
        }
    }

    @Override
    void draw(ViewportOverlay overlay, ViewportPicker picker) {
        if (point >= 0 && point >> 1 < segments().size()) {
            TrackCourseSegment segment = segments().get(point >> 1);
            boolean end = (point & 1) == 1;
            String name = Integer.toString(point >> 1);
            overlay.line(picker.project(segment.getStart()), picker.project(segment.getEnd()), Color.RED, 1.5f);
            overlay.knob(picker.project(segment.getStart()), name, end ? Color.DARK_GRAY : Color.GREEN,
                    end ? Color.WHITE : Color.RED);
            overlay.knob(picker.project(segment.getEnd()), name, end ? Color.RED : Color.DARK_GRAY,
                    end ? Color.GREEN : Color.WHITE);
            overlay.label(below(picker.project(end ? segment.getEnd() : segment.getStart())),
                    "speed " + service.speed(segment), Color.WHITE);
        } else if (truck >= 0) {
            overlay.label(below(picker.project(document().getTrucks().get(truck).getPosition())),
                    "Truck " + truck, Color.YELLOW);
        }
        drawCoordinates(overlay, picker);
    }

    private static int[] below(int[] at) {
        return at == null ? null : new int[] {at[0] + 12, at[1] + 22};
    }

    @Override
    void reset() {
        super.reset();
        release();
        point = -1;
        truck = -1;
    }

    /** Another track opens: back to the main course. */
    public void selectMain() {
        course = 0;
        courseButtons[0].setSelected(true);
    }
}
