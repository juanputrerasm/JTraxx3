package com.mtm2.jtraxx.ui.dialog;

import com.mtm2.jtraxx.domain.track.TrackBox;
import com.mtm2.jtraxx.domain.track.TrackDocument;
import com.mtm2.jtraxx.domain.track.TrackModel;
import com.mtm2.jtraxx.domain.track.TrackModelPolygon;
import com.mtm2.jtraxx.domain.track.TrackTexture;
import com.mtm2.jtraxx.editor.ModelEditService;
import com.mtm2.jtraxx.editor.ObjectEditService;
import com.mtm2.jtraxx.io.tex.FolderAssets;
import com.mtm2.jtraxx.render.api.ModelPreview;
import com.mtm2.jtraxx.ui.panel.ModelPreviewPanel;
import com.mtm2.jtraxx.ui.viewport.EditorHost;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Frame;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.io.File;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import javax.swing.DefaultListCellRenderer;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSlider;
import javax.swing.ListSelectionModel;

/** The models a track carries. Apply gives the chosen one to the selected object. */
public final class ModelsWindow extends TrackWindow {
    private static final int PREVIEW_WIDTH = 360;
    private static final int PREVIEW_HEIGHT = 270;

    private final EditorHost host;
    private final ModelEditService models = new ModelEditService();
    private final ObjectEditService objects = new ObjectEditService();
    private final DefaultListModel<TrackModel> names = new DefaultListModel<>();
    private final JList<TrackModel> list = new JList<>(names);
    private final ModelPreviewPanel preview;
    private final JSlider yaw = new JSlider(-180, 180);
    private final JSlider elevation = new JSlider(JSlider.VERTICAL, -90, 90, 0);
    private final JLabel facts = new JLabel(" ");
    private final JButton load = DialogParts.button("Load...", "Load models from BIN files", this::chooseFiles);
    private final JButton cut =
            DialogParts.button("Cut", "Remove the model; its objects stay as boxes", () -> delete(false));
    private final JButton cutAll =
            DialogParts.button("Cut with Objects", "Remove the model and every object that shows it", () -> delete(true));
    private final JButton purge = DialogParts.button("Purge", "Remove the models that nothing uses", this::purge);
    private final JButton apply = DialogParts.button("Apply", "Give the model to the selected object", this::apply);
    private Set<String> pictures = Set.of();
    private TrackModel shown;
    private List<?> shownWith = List.of();
    private boolean refreshing;

    public ModelsWindow(Frame owner, EditorHost host, ModelPreview renderer) {
        super(owner, "Models");
        this.host = host;
        preview = new ModelPreviewPanel(renderer, PREVIEW_WIDTH, PREVIEW_HEIGHT);
        list.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        list.setCellRenderer(new Names());
        list.addListSelectionListener(event -> {
            if (!refreshing && !event.getValueIsAdjusting()) {
                showModel();
            }
        });
        list.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent event) {
                if (event.getClickCount() == 2) {
                    apply.doClick();
                }
            }
        });
        yaw.addChangeListener(event -> turn());
        elevation.addChangeListener(event -> turn());
        elevation.setPreferredSize(new Dimension(elevation.getPreferredSize().width, PREVIEW_HEIGHT));
        preview.onTurned(this::showTurn);
        showTurn();

        JPanel picture = new JPanel(new BorderLayout());
        picture.add(preview, BorderLayout.CENTER);
        picture.add(yaw, BorderLayout.SOUTH);
        picture.add(elevation, BorderLayout.EAST);
        JPanel bottom = new JPanel(new BorderLayout());
        bottom.add(facts, BorderLayout.CENTER);
        bottom.add(apply, BorderLayout.EAST);
        JPanel right = new JPanel(new BorderLayout(4, 6));
        right.add(picture, BorderLayout.CENTER);
        right.add(bottom, BorderLayout.SOUTH);
        JScrollPane scroll = new JScrollPane(list);
        scroll.setPreferredSize(new Dimension(190, PREVIEW_HEIGHT));
        JPanel content = new JPanel(new BorderLayout(8, 6));
        content.add(DialogParts.line(load, cut, cutAll, purge), BorderLayout.NORTH);
        content.add(scroll, BorderLayout.WEST);
        content.add(right, BorderLayout.CENTER);
        setContent(content);
        getRootPane().setDefaultButton(apply);
    }

    /** Marks the models that lack their file or a texture. */
    private final class Names extends DefaultListCellRenderer {
        @Override
        public Component getListCellRendererComponent(JList<?> of, Object value, int index, boolean chosen, boolean focus) {
            TrackModel model = (TrackModel) value;
            String text = TrackDocument.modelBasenameKey(model.getName());
            if (model.isMissingPodAsset() || model.getData() == null) {
                text += "  (no file)";
            } else if (lacksTexture(model)) {
                text += "  (no texture)";
            }
            return super.getListCellRendererComponent(of, text, index, chosen, focus);
        }
    }

    private boolean lacksTexture(TrackModel model) {
        for (TrackModelPolygon face : model.getPolygons()) {
            String texture = TrackDocument.modelBasenameKey(face.textureName());
            if (!texture.isEmpty() && !pictures.contains(texture)) {
                return true;
            }
        }
        return false;
    }

    @Override
    public void refresh() {
        TrackDocument document = host.document();
        List<TrackModel> sorted = document == null ? List.of() : document.getModels().stream()
                .sorted(Comparator.comparing(model -> TrackDocument.modelBasenameKey(model.getName()))).toList();
        Set<String> loaded = new HashSet<>();
        if (document != null) {
            for (TrackTexture texture : document.getModelTextures()) {
                if (texture.getData() != null && texture.getData().length > 0) {
                    loaded.add(TrackDocument.modelBasenameKey(texture.getName()));
                }
            }
        }
        pictures = loaded;
        List<TrackModel> old = new ArrayList<>();
        names.elements().asIterator().forEachRemaining(old::add);
        if (!old.equals(sorted)) {
            int place = list.getSelectedIndex();
            TrackModel chosen = list.getSelectedValue();
            refreshing = true;
            names.clear();
            sorted.forEach(names::addElement);
            int now = sorted.indexOf(chosen);
            select(now >= 0 ? now : Math.max(0, Math.min(place, sorted.size() - 1)));
            refreshing = false;
        }
        list.repaint();
        showModel();
    }

    private void select(int index) {
        if (index < names.size()) {
            list.setSelectedIndex(index);
            list.ensureIndexIsVisible(index);
        }
    }

    private void showModel() {
        TrackDocument document = host.document();
        TrackModel model = list.getSelectedValue();
        // What the picture was made of: it is drawn again only when one of these is another.
        List<Object> with = new ArrayList<>();
        if (model != null) {
            with.add(document.getPalette().getActData());
            with.add(model.getData());
            document.getModelTextures().forEach(texture -> with.add(texture.getData()));
        }
        if (model != shown || !sameThings(with, shownWith)) {
            shown = model;
            shownWith = with;
            preview.show(document, model);
        }
        facts.setText(model == null ? " " : model.getVertices().size() + " vertices, " + model.getPolygons().size()
                + " polygons, used by " + models.uses(document, model));
        boolean editable = host.isEditable();
        enable(editable, load, purge);
        enable(editable && model != null, cut, cutAll, apply);
    }

    private static boolean sameThings(List<?> a, List<?> b) {
        boolean same = a.size() == b.size();
        for (int i = 0; same && i < a.size(); i++) {
            same = a.get(i) == b.get(i);
        }
        return same;
    }

    private void turn() {
        if (!refreshing) {
            preview.turnTo(yaw.getValue(), elevation.getValue());
        }
    }

    private void showTurn() {
        boolean before = refreshing;
        refreshing = true;
        yaw.setValue(preview.yaw());
        elevation.setValue(preview.elevation());
        refreshing = before;
    }

    private void apply() {
        TrackModel model = list.getSelectedValue();
        if (!(host.selected() instanceof TrackBox box)) {
            DialogParts.complain(this, getTitle(), "Select an object in the view first.");
            return;
        }
        boolean[] done = new boolean[1];
        host.edit("Object Model", () -> done[0] = objects.setModel(host.document().getTerrain(), box, model));
        if (done[0]) {
            host.sceneChanged();
        } else {
            DialogParts.complain(this, getTitle(), "A ramp has no model.");
        }
    }

    private void delete(boolean withObjects) {
        TrackModel model = list.getSelectedValue();
        host.edit(withObjects ? "Cut Model with Objects" : "Cut Model", () -> {
            models.delete(host.document(), List.of(model), withObjects);
            return true;
        });
        host.sceneChanged();
    }

    private void purge() {
        List<TrackModel> unused = models.unused(host.document());
        if (unused.isEmpty()) {
            DialogParts.complain(this, "Purge Models", "There are no unused models.");
        } else if (JOptionPane.showConfirmDialog(this,
                "There are " + unused.size() + " unused models.\nGo ahead and remove them?", "Purge Models",
                JOptionPane.YES_NO_OPTION) == JOptionPane.YES_OPTION) {
            host.edit("Purge Models", () -> {
                models.delete(host.document(), unused, false);
                return true;
            });
            host.sceneChanged();
        }
    }

    private void chooseFiles() {
        JFileChooser chooser = DialogParts.chooser(host.modelsFolder(), "Load Models", "BIN files (*.bin)", "bin");
        chooser.setMultiSelectionEnabled(true);
        if (chooser.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
            load(Arrays.stream(chooser.getSelectedFiles()).map(File::toPath).toList());
        }
    }

    private void load(List<Path> files) {
        TrackDocument document = host.document();
        List<String> problems = new ArrayList<>();
        TrackModel[] last = new TrackModel[1];
        host.edit(files.size() == 1 ? "Load Model" : "Load Models", () -> {
            for (Path file : files) {
                String title = TrackDocument.modelBasenameKey(file.getFileName().toString());
                if (models.find(document, title) != null) {
                    problems.add("Model \"" + title + "\" already loaded.");
                    continue;
                }
                if (document.getModels().size() >= ModelEditService.MAX_MODELS) {
                    problems.add("The track is full: it holds " + ModelEditService.MAX_MODELS + " models.");
                    break;
                }
                List<TrackTexture> texturesBefore = List.copyOf(document.getModelTextures());
                List<String> missing = new ArrayList<>();
                TrackModel model = FolderAssets.readModel(document, file, host.artFolder(), missing);
                if (!model.isGeometryDecoded()) {
                    document.getModelTextures().retainAll(texturesBefore);
                    problems.add("\"" + title + "\" is not a model that can be read.");
                    continue;
                }
                document.getModels().add(model);
                last[0] = model;
                if (!missing.isEmpty()) {
                    problems.add(title + " lacks " + String.join(", ", missing));
                }
            }
            return true;
        });
        host.texturesChanged();
        if (last[0] != null) {
            select(names.indexOf(last[0]));
        }
        if (!problems.isEmpty()) {
            DialogParts.complain(this, getTitle(), String.join("\n", problems.subList(0, Math.min(12, problems.size()))));
        }
    }
}
