package com.mtm2.jtraxx.editor;

public interface TrackCommand {
    void execute();
    void undo();
    String description();
}
