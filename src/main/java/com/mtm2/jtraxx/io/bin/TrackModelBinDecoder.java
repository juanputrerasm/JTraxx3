package com.mtm2.jtraxx.io.bin;

import com.mtm2.jtraxx.domain.track.TrackModel;
import com.mtm2.jtraxx.domain.track.TrackModelPolygon;
import com.mtm2.jtraxx.domain.track.TrackModelVertex;
import java.io.IOException;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;
import openphotex.OpenPhotexException;
import openphotex.model.BinModel;
import openphotex.model.BinParser;
import openphotex.model.Mrgl;

/** Fills a model from its {@code .BIN} data, read with OpenPhotex. */
public final class TrackModelBinDecoder {
    /** Traxx's base height of a model lies this much under its lowest vertex. */
    private static final int BASE_MARGIN = 31;

    public void decodeInto(TrackModel model) throws IOException {
        decodeInto(model, name -> null);
    }

    /**
     * @param frames the data of another model by file name, or null when there is none: an animated {@code .BIN} has no
     *     shape of its own, and shows its first frame here as it does in Traxx
     */
    public void decodeInto(TrackModel model, Function<String, byte[]> frames) throws IOException {
        model.getVertices().clear();
        model.getPolygons().clear();
        model.getAnimatedTextureNames().clear();
        model.getFrameModelNames().clear();
        model.setAnimatedTexturesSpec(null);
        model.setGeometryDecoded(false);
        model.setFormat("UNKNOWN");
        model.setMagnifyPower(65536);
        model.setRawVertexBounds(null);
        if (model.getData() == null) {
            return;
        }
        BinModel bin = parse(model.getData());
        switch (bin.kind()) {
            case LWO -> model.setFormat("LWO");
            case UNKNOWN -> model.setFormat(
                    bin.signature() == null ? "UNKNOWN" : String.format(Locale.ROOT, "0x%08X", bin.signature()));
            case MRGL -> {
                model.setFormat("BIN");
                shape(model, bin);
            }
            case ANIMATED -> {
                model.setFormat("ANIMATED_BIN");
                bin.frameNames().forEach(name -> model.getFrameModelNames().add(upper(name)));
                byte[] first = bin.frameNames().isEmpty() ? null : frames.apply(model.getFrameModelNames().get(0));
                if (first != null) {
                    BinModel frame = parse(first);
                    if (frame.kind() == BinModel.Kind.MRGL) {
                        shape(model, frame);
                    }
                }
            }
        }
    }

    private static BinModel parse(byte[] data) throws IOException {
        try {
            return BinParser.parseBin(data);
        } catch (OpenPhotexException ex) {
            throw new IOException(ex.getMessage(), ex);
        }
    }

    private static void shape(TrackModel model, BinModel bin) {
        if (!bin.vertexListValid()) {
            return;
        }
        if (bin.magnify() != null) {
            model.setMagnifyPower(bin.magnify());
        }
        int[] raw = bin.vertices();
        double scale = bin.magnify() != null && bin.magnify() > 0 ? 65536.0 / bin.magnify() : 1;
        int[] low = {Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MAX_VALUE};
        int[] high = {Integer.MIN_VALUE, Integer.MIN_VALUE, Integer.MIN_VALUE};
        for (int i = 0; i + 2 < raw.length; i += 3) {
            // The file's second coordinate is the height.
            int[] p = {raw[i] >> 1, raw[i + 2] >> 1, raw[i + 1] >> 1};
            for (int k = 0; k < 3; k++) {
                low[k] = Math.min(low[k], p[k]);
                high[k] = Math.max(high[k], p[k]);
            }
            model.getVertices().add(new TrackModelVertex(
                    (int) Math.floor(p[0] * scale), (int) Math.floor(p[1] * scale), (int) Math.floor(p[2] * scale)));
        }
        int base = (raw.length < 3 ? 0 : Math.min(0, low[2])) - BASE_MARGIN;
        model.setBaseZ((int) Math.floor(base * scale));
        if (raw.length >= 3) {
            model.setRawVertexBounds(new TrackModel.VertexBounds(
                    raw.length / 3, base, low[0], high[0], low[1], high[1], low[2], high[2]));
        }
        for (BinModel.Face face : bin.faces()) {
            model.getPolygons().add(polygon(face, bin.materials()));
            if (face.textureFrames() != null) {
                for (String name : face.textureFrames().subList(1, face.textureFrames().size())) {
                    if (!name.isBlank() && !model.getAnimatedTextureNames().contains(upper(name))) {
                        model.getAnimatedTextureNames().add(upper(name));
                    }
                }
            }
        }
        if (!model.getAnimatedTextureNames().isEmpty()) {
            model.setAnimatedTexturesSpec(String.join(";", model.getAnimatedTextureNames()));
        }
        model.setGeometryDecoded(true);
    }

    private static TrackModelPolygon polygon(BinModel.Face face, List<BinModel.Material> materials) {
        int[] normal = face.storedNormal();
        boolean twoSided = face.material() != null && (materials.get(face.material()).flags() & Mrgl.Mat.TWOSIDED) != 0;
        return new TrackModelPolygon(
                face.opcode(),
                face.mapped() ? upper(face.textureName()) : "",
                face.vertexIndices(),
                face.u(),
                face.v(),
                face.solidColor(),
                normal[0],
                normal[1],
                normal[2],
                face.magic(),
                face.textureFrames() == null ? List.of() : face.textureFrames().stream().map(TrackModelBinDecoder::upper).toList(),
                face.textureFrameSeconds() == null ? 0 : face.textureFrameSeconds().floatValue(),
                twoSided);
    }

    private static String upper(String value) {
        return value == null ? "" : value.trim().toUpperCase(Locale.ROOT);
    }
}
