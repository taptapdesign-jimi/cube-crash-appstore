package com.taptapdesign.stacktosix;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;

/** Splits the original independent full-canvas WebP frames for bounded Android decoding. */
final class StudioIntroWebp {
    static final int MEMORY_BUDGET = 80 * 1024 * 1024;
    private static final int MAX_DIMENSION = 1536;
    private static final int MAX_FRAMES = 90;

    record Frame(int offset, int size, int durationMs) {}
    record Loop(byte[] source, int width, int height, int alpha, List<Frame> frames) {
        int scaledWidth() { return Math.max(1, (int) Math.floor(width * downscale())); }
        int scaledHeight() { return Math.max(1, (int) Math.floor(height * downscale())); }
        private double downscale() {
            return Math.min(1, Math.sqrt(MEMORY_BUDGET / (width * (double) height * 4 * frames.size())));
        }
        byte[] still(Frame frame) {
            byte[] data = new byte[30 + frame.size()];
            write(data, 0, "RIFF");
            number(data, 4, 4, data.length - 8);
            write(data, 8, "WEBP");
            write(data, 12, "VP8X");
            number(data, 16, 4, 10);
            data[20] = (byte) alpha;
            number(data, 24, 3, width - 1);
            number(data, 27, 3, height - 1);
            System.arraycopy(source, frame.offset(), data, 30, frame.size());
            return data;
        }
    }

    private StudioIntroWebp() {}

    static Loop read(byte[] data, BooleanSupplier current) {
        if (data.length < 12 || !tag(data, 0, "RIFF") || !tag(data, 8, "WEBP")
                || number(data, 4, 4) != data.length - 8) return null;
        int offset = 12, width = 0, height = 0, alpha = 0;
        List<Frame> frames = new ArrayList<>();
        while (offset + 8 <= data.length) {
            if (!current.getAsBoolean()) return null;
            int length = number(data, offset + 4, 4), body = offset + 8;
            if (length < 0 || length > data.length - body || (length & 1) > data.length - body - length) return null;
            if (tag(data, offset, "VP8X")) {
                if (length != 10 || width != 0) return null;
                width = number(data, body + 4, 3) + 1;
                height = number(data, body + 7, 3) + 1;
                if (width > MAX_DIMENSION || height > MAX_DIMENSION) return null;
                alpha = data[body] & 0x10;
            } else if (tag(data, offset, "ANMF")) {
                if (length < 24 || width <= 0 || height <= 0 || frames.size() == MAX_FRAMES
                        || number(data, body, 3) != 0 || number(data, body + 3, 3) != 0
                        || number(data, body + 6, 3) + 1 != width || number(data, body + 9, 3) + 1 != height
                        || (data[body + 15] & 2) == 0) return null;
                int start = body + 16, end = body + length, cursor = start;
                boolean image = false;
                while (cursor + 8 <= end) {
                    int chunk = number(data, cursor + 4, 4);
                    if (chunk < 0 || chunk > end - cursor - 8) return null;
                    boolean pixels = tag(data, cursor, "VP8 ") || tag(data, cursor, "VP8L");
                    if (!pixels && !tag(data, cursor, "ALPH")) return null;
                    image |= pixels;
                    cursor += 8 + chunk + (chunk & 1);
                }
                if (!image || cursor != end) return null;
                frames.add(new Frame(start, end - start, Math.max(10, number(data, body + 12, 3))));
            }
            offset = body + length + (length & 1);
        }
        return offset == data.length && frames.size() > 1 ? new Loop(data, width, height, alpha, frames) : null;
    }

    private static boolean tag(byte[] data, int offset, String value) {
        for (int i = 0; i < 4; i++) if (data[offset + i] != (byte) value.charAt(i)) return false;
        return true;
    }

    private static int number(byte[] data, int offset, int length) {
        int value = 0;
        for (int i = 0; i < length; i++) value |= (data[offset + i] & 255) << (i * 8);
        return value;
    }

    private static void number(byte[] data, int offset, int length, int value) {
        for (int i = 0; i < length; i++) data[offset + i] = (byte) (value >>> (i * 8));
    }

    private static void write(byte[] data, int offset, String text) {
        for (int i = 0; i < 4; i++) data[offset + i] = (byte) text.charAt(i);
    }
}
