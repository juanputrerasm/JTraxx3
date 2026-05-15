package com.mtm2.jtraxx.app;

/**
 * Immutable source/editability policy attached to a loaded track.
 */
public record TrackLoadPolicy(
        SourceKind sourceKind,
        EditMode editMode,
        SaveCapability saveTxxCapability,
        WriteCapability writePodCapability) {

    public static TrackLoadPolicy editable(SourceKind sourceKind) {
        return new TrackLoadPolicy(
                sourceKind,
                EditMode.FULL_EDIT,
                SaveCapability.SAVE_TXX_ALLOWED,
                WriteCapability.WRITE_POD_ALLOWED);
    }

    public static TrackLoadPolicy viewOnly(SourceKind sourceKind) {
        return new TrackLoadPolicy(
                sourceKind,
                EditMode.VIEW_ONLY,
                SaveCapability.SAVE_TXX_DISALLOWED,
                WriteCapability.WRITE_POD_DISALLOWED);
    }

    public boolean isEditable() {
        return editMode == EditMode.FULL_EDIT;
    }

    public boolean canSaveTxx() {
        return saveTxxCapability == SaveCapability.SAVE_TXX_ALLOWED;
    }

    public boolean canWritePod() {
        return writePodCapability == WriteCapability.WRITE_POD_ALLOWED;
    }

    public enum SourceKind {
        TXX,
        SIT,
        POD
    }

    public enum EditMode {
        FULL_EDIT,
        VIEW_ONLY
    }

    public enum SaveCapability {
        SAVE_TXX_ALLOWED,
        SAVE_TXX_DISALLOWED
    }

    public enum WriteCapability {
        WRITE_POD_ALLOWED,
        WRITE_POD_DISALLOWED
    }
}
