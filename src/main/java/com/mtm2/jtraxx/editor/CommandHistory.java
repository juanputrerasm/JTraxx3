package com.mtm2.jtraxx.editor;

import java.util.ArrayDeque;
import java.util.Deque;

public final class CommandHistory {
    private static final int MAX_DEPTH = 50;
    private final Deque<TrackCommand> undoStack = new ArrayDeque<>();
    private final Deque<TrackCommand> redoStack = new ArrayDeque<>();
    private Object start = new Object();

    /** Records a completed edit. {@code executeAction} is called on redo; {@code undoAction} on undo. */
    public void push(String description, Runnable executeAction, Runnable undoAction) {
        undoStack.push(new SimpleCommand(description, executeAction, undoAction));
        if (undoStack.size() > MAX_DEPTH) {
            // The oldest state still reachable is the one after the dropped step.
            start = undoStack.pollLast();
        }
        redoStack.clear();
    }

    /**
     * Identifies the current place in the history: the step last done, or a marker for its start. Equal positions mean
     * equal documents, which is how the modified flag is kept.
     */
    public Object position() {
        return undoStack.isEmpty() ? start : undoStack.peek();
    }

    public boolean canUndo() { return !undoStack.isEmpty(); }
    public boolean canRedo() { return !redoStack.isEmpty(); }

    public void undo() {
        if (!undoStack.isEmpty()) {
            TrackCommand cmd = undoStack.pop();
            cmd.undo();
            redoStack.push(cmd);
        }
    }

    public void redo() {
        if (!redoStack.isEmpty()) {
            TrackCommand cmd = redoStack.pop();
            cmd.execute();
            undoStack.push(cmd);
        }
    }

    public String undoDescription() {
        return undoStack.isEmpty() ? null : undoStack.peek().description();
    }

    public String redoDescription() {
        return redoStack.isEmpty() ? null : redoStack.peek().description();
    }

    public void clear() {
        start = new Object();
        undoStack.clear();
        redoStack.clear();
    }

    private record SimpleCommand(String description, Runnable executeAction, Runnable undoAction)
            implements TrackCommand {
        @Override public void execute() { executeAction.run(); }
        @Override public void undo() { undoAction.run(); }
    }
}
