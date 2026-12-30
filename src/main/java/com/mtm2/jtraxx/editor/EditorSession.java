package com.mtm2.jtraxx.editor;

import com.mtm2.jtraxx.app.TrackLoadPolicy;
import com.mtm2.jtraxx.domain.track.TrackDocument;
import java.nio.file.Path;
import java.util.Locale;
import java.util.function.BooleanSupplier;

/**
 * The open track and the only way to change it.
 *
 * <p>Every change goes through {@link #edit}, which refuses view-only tracks, records the change for undo and keeps
 * the modified flag. Edits may nest: the outermost one becomes the single undo step. A gesture that spans several
 * events, such as a drag, uses {@link #begin} and {@link #commit}.
 */
public final class EditorSession {
    /** Told when the document, its history or its modified flag changes. */
    public interface Listener {
        /** An undo or redo has replaced document content. */
        void documentRestored();

        /** The undo state, the redo state or the modified flag may have changed. */
        void stateChanged();
    }

    private final CommandHistory history = new CommandHistory();
    private final Listener listener;
    private TrackDocument document;
    private TrackLoadPolicy policy = TrackLoadPolicy.editable(TrackLoadPolicy.SourceKind.TXX);
    private Path source;
    private Object savedAt;
    private int depth;
    private String openDescription;
    private DocumentMemento openState;

    public EditorSession(Listener listener) {
        this.listener = listener;
    }

    /** Replaces the open track; {@code source} is null for a new one. The history starts empty. */
    public void open(TrackDocument newDocument, TrackLoadPolicy newPolicy, Path newSource) {
        document = newDocument;
        policy = newPolicy != null ? newPolicy : TrackLoadPolicy.editable(TrackLoadPolicy.SourceKind.TXX);
        source = newSource;
        depth = 0;
        openState = null;
        history.clear();
        savedAt = history.position();
        listener.stateChanged();
    }

    public TrackDocument document() {
        return document;
    }

    public TrackLoadPolicy policy() {
        return policy;
    }

    /** The file the track came from or was last saved to; null for a track never saved. */
    public Path source() {
        return source;
    }

    public boolean isEditable() {
        return document != null && policy.isEditable();
    }

    public boolean isModified() {
        return document != null && history.position() != savedAt;
    }

    /** The {@code .txx} that Save writes, or null when Save has to ask for a name. */
    public Path saveTarget() {
        return source != null && isTxx(source) && policy.canSaveTxx() ? source : null;
    }

    public void markSaved(Path path) {
        source = path;
        policy = TrackLoadPolicy.editable(TrackLoadPolicy.SourceKind.TXX);
        savedAt = history.position();
        listener.stateChanged();
    }

    /**
     * Where autosave may write, or null when it must not. It never writes over anything but the user's own
     * {@code .txx}, and only when {@code separateFile} is off.
     */
    public Path autosaveTarget(boolean separateFile, Path recoveryFolder) {
        if (!isModified() || !policy.canSaveTxx() || depth > 0) {
            return null;
        }
        Path target = saveTarget();
        if (target != null) {
            return separateFile ? target.resolveSibling(baseName(target) + "_autosave.txx") : target;
        }
        String name = source != null ? baseName(source) : safeName(document.getPrefix());
        return recoveryFolder.resolve(name + "_autosave.txx");
    }

    /** Runs {@code change} as one undoable edit. Returns false, without running it, on a view-only track. */
    public boolean edit(String description, Runnable change) {
        return edit(description, () -> {
            change.run();
            return true;
        });
    }

    /** As {@link #edit(String, Runnable)}, returning what {@code change} returns. */
    public boolean edit(String description, BooleanSupplier change) {
        if (!begin(description)) {
            return false;
        }
        boolean finished = false;
        try {
            boolean result = change.getAsBoolean();
            finished = true;
            return result;
        } finally {
            if (finished) {
                commit();
            } else {
                rollBack();
            }
        }
    }

    /** Opens an edit that a later {@link #commit} closes. Returns false on a view-only track. */
    public boolean begin(String description) {
        if (!isEditable()) {
            return false;
        }
        if (depth++ == 0) {
            openDescription = description;
            openState = DocumentMemento.capture(document);
        }
        return true;
    }

    /** Closes the edit opened by {@link #begin}. An edit that changed nothing leaves no undo step. */
    public void commit() {
        if (depth == 0 || --depth > 0) {
            return;
        }
        DocumentMemento.Change change =
                DocumentMemento.difference(openState, DocumentMemento.capture(document));
        openState = null;
        if (change != null) {
            history.push(openDescription, change::redo, change::undo);
            listener.stateChanged();
        }
    }

    /** Abandons the open edit and puts the document back as it was. */
    public void rollBack() {
        if (depth == 0) {
            return;
        }
        depth = 0;
        DocumentMemento.Change change =
                DocumentMemento.difference(openState, DocumentMemento.capture(document));
        openState = null;
        if (change != null) {
            change.undo();
            listener.documentRestored();
        }
    }

    /**
     * Runs a window that shows the track and may also change it. On an editable track the changes are one edit; on a
     * view-only one they are undone, so the window can still be used to look.
     */
    public void browse(String description, Runnable window) {
        if (document == null) {
            return;
        }
        if (isEditable()) {
            edit(description, window);
            return;
        }
        DocumentMemento before = DocumentMemento.capture(document);
        window.run();
        DocumentMemento.Change change = DocumentMemento.difference(before, DocumentMemento.capture(document));
        if (change != null) {
            change.undo();
            listener.documentRestored();
        }
    }

    public boolean canUndo() {
        return depth == 0 && history.canUndo();
    }

    public boolean canRedo() {
        return depth == 0 && history.canRedo();
    }

    public String undoDescription() {
        return history.undoDescription();
    }

    public String redoDescription() {
        return history.redoDescription();
    }

    public void undo() {
        if (canUndo()) {
            history.undo();
            listener.documentRestored();
            listener.stateChanged();
        }
    }

    public void redo() {
        if (canRedo()) {
            history.redo();
            listener.documentRestored();
            listener.stateChanged();
        }
    }

    /** {@code path} with the {@code .txx} extension Traxx forces on save. */
    public static Path withTxxExtension(Path path) {
        return isTxx(path) ? path : path.resolveSibling(path.getFileName() + ".txx");
    }

    private static boolean isTxx(Path path) {
        return path.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".txx");
    }

    private static String baseName(Path path) {
        String name = path.getFileName().toString();
        int dot = name.lastIndexOf('.');
        return dot > 0 ? name.substring(0, dot) : name;
    }

    private static String safeName(String name) {
        String safe = name == null ? "" : name.replaceAll("[^A-Za-z0-9_-]", "");
        return safe.isEmpty() ? "untitled" : safe;
    }
}
