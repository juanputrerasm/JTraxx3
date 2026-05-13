package com.mtm2.jtraxx.io.txp;

import com.mtm2.jtraxx.io.txx.LegacyBinaryReader;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Reads and writes legacy `.txp` pattern files used by Traxx.
 */
public final class TexturePatternFileCodec {
    private static final int MAX_PATTERNS = 256;
    private static final int MAX_PATTERN_CELLS = 256;
    private static final int TEXTURE_NAME_LEN = 32;
    private static final int BITMAP_INFO_256_SIZE = 40 + 256 * 4;

    public TexturePatternFile read(Path path) throws IOException {
        LegacyBinaryReader reader = new LegacyBinaryReader(Files.readAllBytes(path));
        String header = reader.readFixedAscii(5);
        if (!"TXPH1".equals(header)) {
            throw new IOException("Unsupported pattern file header: " + header);
        }
        int count = reader.readUInt16();
        if (count < 0 || count > MAX_PATTERNS) {
            throw new IOException("Suspicious pattern count: " + count);
        }

        TexturePatternFile file = new TexturePatternFile();
        for (int i = 0; i < count; i++) {
            file.getPatterns().add(readPattern(reader));
        }
        return file;
    }

    public void write(TexturePatternFile file, Path path) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        writeAscii(out, "TXPH1");
        writeUInt16(out, Math.min(MAX_PATTERNS, file.getPatterns().size()));
        int count = 0;
        for (TexturePattern pattern : file.getPatterns()) {
            if (count >= MAX_PATTERNS) {
                break;
            }
            writePattern(out, pattern);
            count++;
        }
        Path parent = path.getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }
        Files.write(path, out.toByteArray());
    }

    private TexturePattern readPattern(LegacyBinaryReader reader) throws IOException {
        String id = reader.readFixedAscii(4);
        if (!"TXP1".equals(id)) {
            throw new IOException("Unsupported pattern record header: " + id);
        }

        int nameLength = reader.readUnsignedByte();
        if (nameLength < 1 || nameLength > 40) {
            throw new IOException("Suspicious pattern name length: " + nameLength);
        }

        TexturePattern pattern = new TexturePattern();
        pattern.setName(decodeString(reader.readBytes(nameLength)));
        int width = reader.readUInt16();
        int height = reader.readUInt16();
        if (width < 1 || height < 1 || width * height > MAX_PATTERN_CELLS) {
            throw new IOException("Suspicious pattern dimensions: " + width + "x" + height);
        }
        pattern.setWidth(width);
        pattern.setHeight(height);
        int[] cells = new int[width * height];
        for (int i = 0; i < cells.length; i++) {
            cells[i] = reader.readUInt16();
        }
        pattern.setEncodedCells(cells);

        int textureCount = reader.readInt32();
        if (textureCount < 0 || textureCount > MAX_PATTERN_CELLS) {
            throw new IOException("Suspicious pattern texture count: " + textureCount);
        }
        for (int i = 0; i < textureCount; i++) {
            pattern.getTextureNames().add(reader.readFixedAscii(TEXTURE_NAME_LEN).trim());
        }

        byte[] bitmapInfo = reader.readBytes(BITMAP_INFO_256_SIZE);
        int thumbnailWidth = readInt32LE(bitmapInfo, 4);
        int rawHeight = readInt32LE(bitmapInfo, 8);
        int thumbnailHeight = Math.abs(rawHeight);
        pattern.setThumbnailWidth(Math.max(0, thumbnailWidth));
        pattern.setThumbnailHeight(thumbnailHeight);
        pattern.setThumbnailPalette(readPalette(bitmapInfo));
        int thumbnailBytes = Math.multiplyExact(Math.max(0, thumbnailWidth), thumbnailHeight);
        pattern.setThumbnailData(reader.readBytes(thumbnailBytes));
        pattern.setAutoload(reader.readInt32() != 0);
        return pattern;
    }

    private void writePattern(ByteArrayOutputStream out, TexturePattern pattern) {
        writeAscii(out, "TXP1");
        byte[] name = encodeFixed(pattern.getName(), 40, false);
        int len = Math.max(1, trimLength(name));
        out.write(len);
        out.write(name, 0, len);
        writeUInt16(out, pattern.getWidth());
        writeUInt16(out, pattern.getHeight());
        int cellCount = Math.min(pattern.getEncodedCells().length, pattern.getWidth() * pattern.getHeight());
        for (int i = 0; i < cellCount; i++) {
            writeUInt16(out, pattern.getEncodedCells()[i]);
        }
        for (int i = cellCount; i < pattern.getWidth() * pattern.getHeight(); i++) {
            writeUInt16(out, 0);
        }

        writeInt32(out, Math.min(MAX_PATTERN_CELLS, pattern.getTextureNames().size()));
        int textureCount = 0;
        for (String textureName : pattern.getTextureNames()) {
            if (textureCount >= MAX_PATTERN_CELLS) {
                break;
            }
            out.writeBytes(encodeFixed(textureName, TEXTURE_NAME_LEN, true));
            textureCount++;
        }
        writeBitmapInfo(out, pattern);
        out.writeBytes(pattern.getThumbnailData());
        writeInt32(out, pattern.isAutoload() ? 1 : 0);
    }

    private static void writeBitmapInfo(ByteArrayOutputStream out, TexturePattern pattern) {
        byte[] info = new byte[BITMAP_INFO_256_SIZE];
        writeInt32LE(info, 0, 40);
        writeInt32LE(info, 4, pattern.getThumbnailWidth());
        writeInt32LE(info, 8, -pattern.getThumbnailHeight());
        writeUInt16LE(info, 12, 1);
        writeUInt16LE(info, 14, 8);
        writeInt32LE(info, 32, 256);
        writeInt32LE(info, 36, 256);
        int[] palette = pattern.getThumbnailPalette();
        for (int i = 0; i < Math.min(256, palette.length); i++) {
            int color = palette[i];
            int offset = 40 + i * 4;
            info[offset] = (byte) (color & 0xFF);
            info[offset + 1] = (byte) ((color >> 8) & 0xFF);
            info[offset + 2] = (byte) ((color >> 16) & 0xFF);
            info[offset + 3] = 0;
        }
        out.writeBytes(info);
    }

    private static int[] readPalette(byte[] bitmapInfo) {
        int[] palette = new int[256];
        for (int i = 0; i < palette.length; i++) {
            int offset = 40 + i * 4;
            int b = Byte.toUnsignedInt(bitmapInfo[offset]);
            int g = Byte.toUnsignedInt(bitmapInfo[offset + 1]);
            int r = Byte.toUnsignedInt(bitmapInfo[offset + 2]);
            palette[i] = 0xFF000000 | (r << 16) | (g << 8) | b;
        }
        return palette;
    }

    private static String decodeString(byte[] bytes) {
        int end = 0;
        while (end < bytes.length && bytes[end] != 0) {
            end++;
        }
        return new String(bytes, 0, end, StandardCharsets.ISO_8859_1).trim();
    }

    private static byte[] encodeFixed(String value, int length, boolean nullTerminated) {
        byte[] encoded = value != null ? value.getBytes(StandardCharsets.ISO_8859_1) : new byte[0];
        byte[] out = new byte[length];
        int copyLength = Math.min(encoded.length, nullTerminated ? length - 1 : length);
        System.arraycopy(encoded, 0, out, 0, copyLength);
        return out;
    }

    private static int trimLength(byte[] bytes) {
        int end = bytes.length;
        while (end > 0 && bytes[end - 1] == 0) {
            end--;
        }
        return end;
    }

    private static void writeAscii(ByteArrayOutputStream out, String value) {
        out.writeBytes(value.getBytes(StandardCharsets.ISO_8859_1));
    }

    private static void writeUInt16(ByteArrayOutputStream out, int value) {
        out.write(value & 0xFF);
        out.write((value >>> 8) & 0xFF);
    }

    private static void writeInt32(ByteArrayOutputStream out, int value) {
        out.write(value & 0xFF);
        out.write((value >>> 8) & 0xFF);
        out.write((value >>> 16) & 0xFF);
        out.write((value >>> 24) & 0xFF);
    }

    private static int readInt32LE(byte[] bytes, int offset) {
        return (bytes[offset] & 0xFF)
                | ((bytes[offset + 1] & 0xFF) << 8)
                | ((bytes[offset + 2] & 0xFF) << 16)
                | ((bytes[offset + 3] & 0xFF) << 24);
    }

    private static void writeInt32LE(byte[] bytes, int offset, int value) {
        bytes[offset] = (byte) (value & 0xFF);
        bytes[offset + 1] = (byte) ((value >>> 8) & 0xFF);
        bytes[offset + 2] = (byte) ((value >>> 16) & 0xFF);
        bytes[offset + 3] = (byte) ((value >>> 24) & 0xFF);
    }

    private static void writeUInt16LE(byte[] bytes, int offset, int value) {
        bytes[offset] = (byte) (value & 0xFF);
        bytes[offset + 1] = (byte) ((value >>> 8) & 0xFF);
    }
}
