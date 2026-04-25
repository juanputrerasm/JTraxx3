package com.mtm2.jtraxx.io.pod;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/**
 * Writes legacy POD archives using the 80-byte comment and 32-byte item table layout.
 */
public final class PodArchiveWriter {
    private static final int COMMENT_SIZE = 80;
    private static final int ENTRY_NAME_SIZE = 32;
    private static final int ENTRY_SIZE = 40;
    private static final int MAX_ITEMS = 4096;

    public void write(Path path, String comment, List<Blob> blobs) throws IOException {
        byte[] bytes = buildBytes(comment, blobs);
        Path parent = path.getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }
        Files.write(path, bytes);
    }

    public byte[] buildBytes(String comment, List<Blob> blobs) throws IOException {
        if (blobs == null || blobs.isEmpty()) {
            throw new IllegalArgumentException("At least one POD entry is required.");
        }
        if (blobs.size() > MAX_ITEMS) {
            throw new IOException("Too many POD entries: " + blobs.size());
        }

        int headerSize = Integer.BYTES + COMMENT_SIZE + blobs.size() * ENTRY_SIZE;
        int[] offsets = new int[blobs.size()];
        int cursor = headerSize;
        for (int i = 0; i < blobs.size(); i++) {
            offsets[i] = cursor;
            cursor = Math.addExact(cursor, blobs.get(i).data().length);
        }

        ByteArrayOutputStream out = new ByteArrayOutputStream(cursor);
        writeInt32(out, blobs.size());
        writeFixedAscii(out, comment, COMMENT_SIZE);
        for (int i = 0; i < blobs.size(); i++) {
            Blob blob = blobs.get(i);
            writeFixedAscii(out, blob.name(), ENTRY_NAME_SIZE);
            writeInt32(out, blob.data().length);
            writeInt32(out, offsets[i]);
        }
        for (Blob blob : blobs) {
            out.writeBytes(blob.data());
        }
        return out.toByteArray();
    }

    private static void writeFixedAscii(ByteArrayOutputStream out, String value, int length) {
        byte[] bytes = value != null ? value.getBytes(StandardCharsets.ISO_8859_1) : new byte[0];
        int copyLength = Math.min(bytes.length, length - 1);
        out.write(bytes, 0, copyLength);
        if (copyLength < length) {
            out.writeBytes(new byte[length - copyLength]);
        }
    }

    private static void writeInt32(ByteArrayOutputStream out, int value) {
        out.write(value & 0xFF);
        out.write((value >>> 8) & 0xFF);
        out.write((value >>> 16) & 0xFF);
        out.write((value >>> 24) & 0xFF);
    }

    public record Blob(String name, byte[] data) {
        public Blob {
            if (name == null || name.isBlank()) {
                throw new IllegalArgumentException("POD entry name is required.");
            }
            if (data == null) {
                throw new IllegalArgumentException("POD entry data is required.");
            }
        }
    }
}
