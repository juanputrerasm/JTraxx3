package com.mtm2.jtraxx.editor;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import com.mtm2.jtraxx.app.TrackFileService;
import com.mtm2.jtraxx.domain.track.AnimatedTexture;
import com.mtm2.jtraxx.domain.track.TrackDocument;
import com.mtm2.jtraxx.domain.track.TrackGroundBox;
import com.mtm2.jtraxx.domain.track.TrackTerrain;
import com.mtm2.jtraxx.domain.track.TrackTexture;
import com.mtm2.jtraxx.domain.track.TrackTextureTransition;
import com.mtm2.jtraxx.io.txp.TexturePattern;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;

class TextureEditServiceTest {
    private final TextureEditService service = new TextureEditService();
    private final TrackDocument document = new TrackFileService().createNewTrack(true);
    private final TrackTerrain terrain = document.getTerrain();

    private void textures(String... names) {
        for (String name : names) {
            TrackTexture texture = new TrackTexture();
            texture.setName(name);
            texture.setWidth(64);
            texture.setHeight(64);
            texture.setData(new byte[64 * 64]);
            document.getTextures().add(texture);
        }
    }

    @Test
    void rotatingAndMirroringOneCell() {
        service.setWord(terrain, 3, 4, 0x1005);
        service.rotate(terrain, CellArea.cell(3, 4));
        assertEquals(0x5005, service.word(terrain, 3, 4));
        for (int i = 0; i < 3; i++) {
            service.rotate(terrain, CellArea.cell(3, 4));
        }
        service.mirror(terrain, CellArea.cell(3, 4));
        assertEquals(0x0005, service.word(terrain, 3, 4));
    }

    @Test
    void brushStaysOnTheMap() {
        assertEquals(new CellArea(9, 9, 11, 11), CellArea.brush(10, 10, 3, 3, 256));
        assertEquals(new CellArea(0, 253, 2, 255), CellArea.brush(0, 255, 3, 3, 256));
    }

    @Test
    void anAreaTurnsAndMirrorsAsOnePicture() {
        CellArea area = new CellArea(10, 20, 11, 21);
        int[] before = {1, 2, 3, 4};
        service.pasteWords(terrain, before, 2, 2, area);
        service.rotateArea(terrain, area);
        assertArrayEquals(new int[] {0x4002, 0x4004, 0x4001, 0x4003}, service.words(terrain, 10, 20, 2, 2));
        for (int i = 0; i < 3; i++) {
            service.rotateArea(terrain, area);
        }
        assertArrayEquals(before, service.words(terrain, 10, 20, 2, 2));
        service.mirrorArea(terrain, area);
        assertArrayEquals(new int[] {0x1003, 0x1004, 0x1001, 0x1002}, service.words(terrain, 10, 20, 2, 2));
        service.mirrorArea(terrain, area);
        assertArrayEquals(before, service.words(terrain, 10, 20, 2, 2));
    }

    @Test
    void replaceTakesTheWholeMapAndFillOnlyWhatIsConnected() {
        service.paint(terrain, new CellArea(10, 10, 12, 12), 5);
        service.setWord(terrain, 100, 100, 0x4005);
        service.fill(terrain, 11, 11, 6);
        assertEquals(6, service.word(terrain, 10, 12));
        assertEquals(0x4005, service.word(terrain, 100, 100));
        service.setWord(terrain, 11, 11, 5);
        service.replaceAll(terrain, 11, 11, 7);
        assertEquals(7, service.word(terrain, 100, 100));
        assertEquals(6, service.word(terrain, 10, 12));
    }

    @Test
    void transitionPicksThePieceForTheCornersOverTheThreshold() {
        TrackTextureTransition transition = new TrackTextureTransition();
        for (int i = 0; i < 9; i++) {
            transition.getGrid()[i] = 10 + i;
        }
        transition.setBase(9);
        transition.setThreshold(150);
        transition.setMinAlt(0);
        transition.setMaxAlt(255);
        transition.setFillToMin(true);
        transition.setFillToMax(true);
        terrain.writeHeightByte(50 + 50 * 256, 200);
        service.applyTransition(terrain, new CellArea(48, 48, 52, 52), transition);
        assertEquals(12, service.word(terrain, 50, 50)); // its lower left corner: transmap 1 is {0, 2}
        assertEquals(10, service.word(terrain, 49, 50)); // lower right: {0, 0}
        assertEquals(18, service.word(terrain, 50, 49)); // upper left: {2, 2}
        assertEquals(16, service.word(terrain, 49, 49)); // upper right: {2, 0}
        assertEquals(9, service.word(terrain, 51, 51));
        assertEquals(0, service.word(terrain, 60, 60));
        transition.setInvert(true);
        service.applyTransition(terrain, new CellArea(51, 51, 51, 51), transition);
        assertEquals(14, service.word(terrain, 51, 51));
    }

    @Test
    void deletingATextureMovesEveryReference() {
        textures("A.RAW", "B.RAW", "C.RAW", "D.RAW");
        service.setWord(terrain, 1, 1, 0x4001);
        service.setWord(terrain, 2, 1, 0x5003);
        TrackGroundBox box = new TrackGroundBox();
        box.setFaceTexture(new int[] {0, 1, 0x4002, 3, 0, 0});
        document.getGroundBoxes().add(box);
        AnimatedTexture lost = new AnimatedTexture();
        lost.getFrameTextureNames().addAll(List.of("B.RAW", "A.RAW"));
        AnimatedTexture kept = new AnimatedTexture();
        kept.getFrameTextureNames().addAll(List.of("A.RAW", "B.RAW", "C.RAW"));
        document.getAnimatedTextures().addAll(List.of(lost, kept));
        TrackTextureTransition transition = new TrackTextureTransition();
        transition.getGrid()[0] = 1;
        transition.getGrid()[1] = 2;
        transition.setBase(3);
        document.getTextureTransitions().add(transition);

        service.delete(document, 1);

        assertEquals(0x4000, service.word(terrain, 1, 1));
        assertEquals(0x5002, service.word(terrain, 2, 1));
        assertArrayEquals(new int[] {0, 0, 0x4001, 2, 0, 0}, box.getFaceTexture());
        assertEquals(List.of(kept), document.getAnimatedTextures());
        assertEquals(List.of("A.RAW", "C.RAW"), kept.getFrameTextureNames());
        assertEquals(-1, transition.getGrid()[0]);
        assertEquals(1, transition.getGrid()[1]);
        assertEquals(2, transition.getBase());
        assertEquals(List.of("A.RAW", "C.RAW", "D.RAW"),
                document.getTextures().stream().map(TrackTexture::getName).toList());
    }

    @Test
    void unusedTexturesAreThoseNothingShows() {
        textures("A.RAW", "B.RAW", "C.RAW", "D.RAW");
        service.setWord(terrain, 1, 1, 0x4001);
        AnimatedTexture animation = new AnimatedTexture();
        animation.getFrameTextureNames().add("C.RAW");
        document.getAnimatedTextures().add(animation);
        assertEquals(List.of(3), service.unusedTextures(document));
    }

    @Test
    void aPatternComesBackAsItWas() {
        textures("A.RAW", "B.RAW", "C.RAW");
        Arrays.fill(document.getTextures().get(2).getData(), (byte) 9);
        PatternService patterns = new PatternService();
        CellArea area = new CellArea(4, 5, 5, 7);
        int[] words = {0x4002, 0, 0x1002, 2, 0, 0x8002};
        service.pasteWords(terrain, words, 2, 3, area);

        TexturePattern pattern = patterns.build(document, area, "Test");

        assertEquals(List.of("A.RAW", "C.RAW"), pattern.getTextureNames());
        assertArrayEquals(new int[] {0x4001, 0, 0x1001, 1, 0, 0x8001}, pattern.getEncodedCells());
        assertEquals(64, pattern.getThumbnailWidth());
        assertEquals(96, pattern.getThumbnailHeight());
        assertEquals(9, pattern.getThumbnailData()[64 * 95]); // lower left cell
        assertEquals(0, pattern.getThumbnailData()[0]);

        document.getTextures().add(0, document.getTextures().remove(2));
        assertEquals(List.of(), patterns.missingTextures(document, pattern));
        patterns.paste(document, pattern, new CellArea(30, 30, 31, 32));
        assertArrayEquals(new int[] {0x4000, 1, 0x1000, 0, 1, 0x8000}, service.words(terrain, 30, 30, 2, 3));
        document.getTextures().remove(0);
        assertEquals(List.of("C.RAW"), patterns.missingTextures(document, pattern));
        assertNull(patterns.build(document, CellArea.cell(1, 1), "One"));
        assertNull(patterns.build(document, new CellArea(0, 0, 16, 1), "Wide"));
    }
}
