package com.guitarbill.jtraxx3.io.txx;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

/**
 * Small little-endian cursor for legacy Traxx binary payloads.
 */
public final class LegacyBinaryReader {

    private final byte[] data;
    private int position;

    public LegacyBinaryReader(byte[] data) {
        this.data = data.clone();
    }

    public int position() {
        return position;
    }

    public int remaining() {
        return data.length - position;
    }

    public void skip(int length) throws IOException {
        require(length);
        position += length;
    }

    public byte[] readBytes(int length) throws IOException {
        require(length);
        byte[] slice = new byte[length];
        System.arraycopy(data, position, slice, 0, length);
        position += length;
        return slice;
    }

    public int readUnsignedByte() throws IOException {
        require(1);
        return data[position++] & 0xFF;
    }

    public short readInt16() throws IOException {
        return (short) readUInt16();
    }

    public int readUInt16() throws IOException {
        require(2);
        int value = (data[position] & 0xFF) | ((data[position + 1] & 0xFF) << 8);
        position += 2;
        return value;
    }

    public int readInt32() throws IOException {
        require(4);
        int value = (data[position] & 0xFF)
                | ((data[position + 1] & 0xFF) << 8)
                | ((data[position + 2] & 0xFF) << 16)
                | ((data[position + 3] & 0xFF) << 24);
        position += 4;
        return value;
    }

    public float readFloat32() throws IOException {
        return Float.intBitsToFloat(readInt32());
    }

    public String readFixedAscii(int length) throws IOException {
        byte[] bytes = readBytes(length);
        int end = 0;
        while (end < bytes.length && bytes[end] != 0) {
            end++;
        }
        return new String(bytes, 0, end, StandardCharsets.ISO_8859_1);
    }

    public String readLengthPrefixedCString() throws IOException {
        int length = readUnsignedByte();
        if (length == 0) {
            return "";
        }
        byte[] bytes = readBytes(length);
        int end = bytes.length;
        if (end > 0 && bytes[end - 1] == 0) {
            end--;
        }
        return new String(bytes, 0, end, StandardCharsets.ISO_8859_1);
    }

    private void require(int length) throws IOException {
        if (length < 0 || position + length > data.length) {
            throw new IOException("Unexpected end of legacy binary payload");
        }
    }
}
