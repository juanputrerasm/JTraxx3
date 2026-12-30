package com.mtm2.jtraxx.editor;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

import com.mtm2.jtraxx.app.TrackFileService;
import com.mtm2.jtraxx.domain.track.TexturePaletteRemapper;
import com.mtm2.jtraxx.domain.track.TrackBox;
import com.mtm2.jtraxx.domain.track.TrackDocument;
import com.mtm2.jtraxx.domain.track.TrackModel;
import com.mtm2.jtraxx.domain.track.TrackModelPolygon;
import com.mtm2.jtraxx.domain.track.TrackTexture;
import com.mtm2.jtraxx.io.stock.StockAssets;
import com.mtm2.jtraxx.io.tex.PaletteFiles;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.HexFormat;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PaletteServiceTest {
    private final TrackDocument document = new TrackFileService().createNewTrack(true);

    private TrackTexture texture(int k, int side) {
        byte[] pixels = new byte[side * side];
        for (int p = 0; p < pixels.length; p++) {
            pixels[p] = (byte) (p * 7 + k * 13 + (p >> 6) * 3);
        }
        byte[] act = new byte[768];
        for (int c = 0; c < 256; c++) {
            act[c * 3] = (byte) (c * 37 + k * 50);
            act[c * 3 + 1] = (byte) (c * 91 + k * 11);
            act[c * 3 + 2] = (byte) (c * c + k);
        }
        TrackTexture texture = new TrackTexture();
        texture.setName("T" + k + ".RAW");
        TexturePaletteRemapper.setPicture(document, texture, pixels, act);
        return texture;
    }

    @Test
    void everyStockPaletteIsRecognised() {
        for (int i = 1; i < StockAssets.CUSTOM_PALETTE; i++) {
            PaletteService.selectStock(document, i);
            assertEquals(i, StockAssets.paletteNumber(document.getPalette().getActData()));
            assertEquals(i, document.getFogMap()[0]);
        }
        PaletteService.selectStock(document, 0);
        assertArrayEquals(StockAssets.farmRoadFogMap(), document.getFogMap());
    }

    @Test
    void fogTakesTheLastOfTheNearestColoursBetween10And229() {
        byte[] colours = new byte[768];
        // Black everywhere, and pure red in a colour that fog may use and in one it may not.
        colours[3 * 50] = (byte) 251;
        colours[3 * 240] = (byte) 251;
        PaletteService.selectCustom(document, colours);
        byte[] fog = document.getFogMap();
        assertEquals(16, fog[0]);
        assertEquals(229, fog[1] & 255);
        assertEquals(50, fog[31 << 10]);
    }

    @Test
    void texturesKeepTheirOwnColoursThroughAChange() {
        TrackTexture texture = texture(1, 64);
        document.getTextures().add(texture);
        byte[] before = texture.getData().clone();
        PaletteService.selectStock(document, 6);
        assertEquals(false, Arrays.equals(before, texture.getData()));
        PaletteService.selectStock(document, 0);
        assertArrayEquals(before, texture.getData());
    }

    @Test
    void anMtm1TrackKeepsTheGamesPalette() {
        TrackDocument mtm1 = new TrackFileService().createNewTrack(false);
        byte[] colours = mtm1.getPalette().getActData();
        PaletteService.selectStock(mtm1, 3);
        assertSame(colours, mtm1.getPalette().getActData());
    }

    /** The digest comes from JSTraxx's port of the same C++, given the same textures. */
    @Test
    void theOptimalPaletteIsTraxxs() throws Exception {
        assertNull(OptimalPalette.of(document));
        for (int k = 0; k < 6; k++) {
            document.getTextures().add(texture(k, k == 2 ? 256 : 64));
        }
        TrackTexture onModel = texture(6, 64);
        document.getModelTextures().add(onModel);
        TrackModel model = new TrackModel();
        model.setName("M.BIN");
        model.getPolygons().add(new TrackModelPolygon(TrackModelPolygon.TYPE_NORMAL_TEXTURE, "T6.RAW",
                new int[3], new int[3], new int[3], 0, 0, 0, 0, 0));
        document.getModels().add(model);
        for (int i = 0; i < 2; i++) {
            TrackBox box = new TrackBox();
            box.setModelName("M.BIN");
            document.getBoxes().add(box);
        }
        byte[] cells = new byte[2 * 65536];
        for (int i = 0; i < 1000; i++) {
            cells[2 * i] = (byte) (i % 5);
        }
        document.getTerrain().setClrData(cells);
        byte[] digest = MessageDigest.getInstance("SHA-256").digest(OptimalPalette.of(document));
        assertEquals("82712336b2a9cc29", HexFormat.of().formatHex(digest).substring(0, 16));
    }

    @Test
    void palettesSurviveBothKindsOfFile(@TempDir Path folder) throws Exception {
        byte[] colours = StockAssets.palette(4);
        for (String name : new String[] {"a.PAL", "a.act"}) {
            PaletteFiles.write(folder.resolve(name), colours);
            assertArrayEquals(colours, PaletteFiles.read(folder.resolve(name)));
        }
        assertEquals(24 + 1024 + 4, Files.size(folder.resolve("a.PAL")));
        assertEquals(768, Files.size(folder.resolve("a.act")));
    }
}
