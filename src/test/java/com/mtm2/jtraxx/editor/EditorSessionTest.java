package com.mtm2.jtraxx.editor;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mtm2.jtraxx.app.TrackFileService;
import com.mtm2.jtraxx.app.TrackLoadPolicy;
import com.mtm2.jtraxx.domain.track.TrackBox;
import com.mtm2.jtraxx.domain.track.TrackDocument;
import com.mtm2.jtraxx.domain.track.TrackTextureTransition;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

class EditorSessionTest {
    private static final Path RECOVERY = Path.of("/recovery");
    private int restored;
    private final EditorSession session = new EditorSession(new EditorSession.Listener() {
        @Override
        public void documentRestored() {
            restored++;
        }

        @Override
        public void stateChanged() {
        }
    });

    private TrackDocument open(String source, boolean editable) {
        TrackDocument document = new TrackFileService().createNewTrack(true);
        TrackLoadPolicy policy = editable
                ? TrackLoadPolicy.editable(TrackLoadPolicy.SourceKind.TXX)
                : TrackLoadPolicy.viewOnly(TrackLoadPolicy.SourceKind.POD);
        session.open(document, policy, source == null ? null : Path.of(source));
        return document;
    }

    @Test
    void undoAndRedoRestoreEveryKindOfState() {
        TrackDocument document = open(null, true);
        TrackBox box = new TrackBox();
        document.getBoxes().add(box);
        TrackTextureTransition transition = new TrackTextureTransition();
        document.getTextureTransitions().add(transition);
        TrackBox added = new TrackBox();

        session.edit("Everything", () -> {
            document.getTerrain().getRawData()[5] = 99;
            box.getPosition()[0] = 640;
            box.setPsi(1.5f);
            transition.getGrid()[4] = 7;
            document.getBoxes().add(added);
            document.setTrackName("Changed");
            document.getArena().setX(3);
        });
        byte[] edited = document.getTerrain().getRawData().clone();
        byte before = (byte) (document.getTerrain().getRawData()[6]);

        session.undo();
        assertEquals(before, document.getTerrain().getRawData()[5]);
        assertEquals(0, box.getPosition()[0]);
        assertEquals(0f, box.getPsi());
        assertEquals(-1, transition.getGrid()[4]);
        assertEquals(1, document.getBoxes().size());
        assertSame(box, document.getBoxes().get(0));
        assertEquals("new track", document.getTrackName());
        assertEquals(127, document.getArena().getX());

        session.redo();
        assertArrayEquals(edited, document.getTerrain().getRawData());
        assertEquals(640, box.getPosition()[0]);
        assertEquals(7, transition.getGrid()[4]);
        assertSame(added, document.getBoxes().get(1));
        assertEquals(2, restored);
    }

    @Test
    void editingAfterUndoDoesNotReachIntoStoredStates() {
        TrackDocument document = open(null, true);
        byte[] raw = document.getTerrain().getRawData();
        byte original = raw[0];
        session.edit("One", () -> document.getTerrain().getRawData()[0] = 1);
        session.edit("Two", () -> document.getTerrain().getRawData()[0] = 2);
        session.undo();
        session.edit("Three", () -> document.getTerrain().getRawData()[0] = 3);
        session.undo();
        assertEquals(1, document.getTerrain().getRawData()[0]);
        session.undo();
        assertEquals(original, document.getTerrain().getRawData()[0]);
        assertFalse(session.canUndo());
    }

    @Test
    void modifiedFollowsTheSavePoint() {
        TrackDocument document = open("/t/A.TXX", true);
        assertFalse(session.isModified());
        session.edit("Nothing", () -> document.setTrackName(document.getTrackName()));
        assertFalse(session.isModified());
        assertFalse(session.canUndo());
        session.edit("Name", () -> document.setTrackName("B"));
        assertTrue(session.isModified());
        session.undo();
        assertFalse(session.isModified());
        session.redo();
        session.markSaved(Path.of("/t/B.txx"));
        assertFalse(session.isModified());
        session.undo();
        assertTrue(session.isModified());
    }

    @Test
    void theModifiedFlagSurvivesDroppingOldSteps() {
        TrackDocument document = open(null, true);
        for (int i = 0; i < 60; i++) {
            String name = "N" + i;
            session.edit("Name", () -> document.setTrackName(name));
        }
        while (session.canUndo()) {
            session.undo();
        }
        assertEquals("N9", document.getTrackName());
        assertTrue(session.isModified());
    }

    @Test
    void nestedEditsAndGesturesAreOneStep() {
        TrackDocument document = open(null, true);
        assertTrue(session.begin("Drag"));
        session.edit("a", () -> document.setTrackName("1"));
        session.edit("b", () -> document.setTrackName("2"));
        assertFalse(session.canUndo());
        session.commit();
        assertEquals("Drag", session.undoDescription());
        session.undo();
        assertEquals("new track", document.getTrackName());
        assertFalse(session.canUndo());
    }

    @Test
    void aFailedEditLeavesTheTrackAsItWas() {
        TrackDocument document = open(null, true);
        assertThrows(IllegalStateException.class, () -> session.edit("Bad", () -> {
            document.setTrackName("half");
            throw new IllegalStateException();
        }));
        assertEquals("new track", document.getTrackName());
        assertFalse(session.isModified());
    }

    @Test
    void viewOnlyTracksCannotChange() {
        TrackDocument document = open("/t/A.POD", false);
        assertFalse(session.edit("No", () -> document.setTrackName("x")));
        assertEquals("new track", document.getTrackName());
        session.browse("Look", () -> document.setTrackName("x"));
        assertEquals("new track", document.getTrackName());
        assertFalse(session.isModified());
        assertNull(session.saveTarget());
    }

    @Test
    void autosaveNeverWritesOverAnythingButATxx() {
        TrackDocument document = open("/t/A.SIT", true);
        assertNull(session.autosaveTarget(false, RECOVERY));
        session.edit("Name", () -> document.setTrackName("B"));
        assertEquals(RECOVERY.resolve("A_autosave.txx"), session.autosaveTarget(false, RECOVERY));
        assertNull(session.saveTarget());

        TrackDocument txx = open("/t/A.TXX", true);
        session.edit("Name", () -> txx.setTrackName("B"));
        assertEquals(Path.of("/t/A.TXX"), session.autosaveTarget(false, RECOVERY));
        assertEquals(Path.of("/t/A_autosave.txx"), session.autosaveTarget(true, RECOVERY));

        TrackDocument fresh = open(null, true);
        session.edit("Name", () -> fresh.setTrackName("B"));
        assertEquals(RECOVERY.resolve("TRAXX_autosave.txx"), session.autosaveTarget(false, RECOVERY));
    }
}
