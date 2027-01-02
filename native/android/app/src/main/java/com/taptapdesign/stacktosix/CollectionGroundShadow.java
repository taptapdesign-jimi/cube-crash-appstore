package com.taptapdesign.stacktosix;

import android.graphics.Bitmap;

/** The iOS detail shadow's radial stops, blur padding and post-blur alpha gain. */
final class CollectionGroundShadow {
    private static final int PADDING = 30;
    private static final int RADIUS = 24;
    private static final float[] GAUSSIAN = kernel();

    private CollectionGroundShadow() {}

    static Bitmap raster(int width, int height) {
        int stride = width + 2 * PADDING;
        int rows = height + 2 * PADDING;
        float[] gradient = new float[stride * rows];
        for (int y = 0; y < height; y++) {
            double dy = 2 * (y + .5) / height - 1;
            for (int x = 0; x < width; x++) {
                double dx = 2 * (x + .5) / width - 1;
                double radius = Math.hypot(dx, dy);
                if (radius < .78) {
                    gradient[(y + PADDING) * stride + x + PADDING] = (float) (radius < .46
                            ? .32 - .16 * radius / .46 : .16 * (.78 - radius) / .32);
                }
            }
        }
        float[] horizontal = new float[gradient.length];
        for (int y = PADDING; y < rows - PADDING; y++) {
            for (int x = 0; x < stride; x++) {
                float sum = 0;
                for (int offset = Math.max(-RADIUS, -x); offset <= Math.min(RADIUS, stride - 1 - x); offset++) {
                    sum += gradient[y * stride + x + offset] * GAUSSIAN[offset + RADIUS];
                }
                horizontal[y * stride + x] = sum;
            }
        }
        int[] pixels = new int[gradient.length];
        for (int y = 0; y < rows; y++) {
            for (int x = 0; x < stride; x++) {
                float sum = 0;
                for (int offset = Math.max(-RADIUS, -y); offset <= Math.min(RADIUS, rows - 1 - y); offset++) {
                    sum += horizontal[(y + offset) * stride + x] * GAUSSIAN[offset + RADIUS];
                }
                int alpha = Math.min(255, Math.round(sum * 2.688f * 255));
                pixels[y * stride + x] = alpha << 24 | 0xb9693e;
            }
        }
        return Bitmap.createBitmap(pixels, stride, rows, Bitmap.Config.ARGB_8888);
    }

    private static float[] kernel() {
        float[] weights = new float[2 * RADIUS + 1];
        float total = 0;
        for (int offset = -RADIUS; offset <= RADIUS; offset++) {
            weights[offset + RADIUS] = (float) Math.exp(-offset * offset / 200.0);
            total += weights[offset + RADIUS];
        }
        for (int i = 0; i < weights.length; i++) weights[i] /= total;
        return weights;
    }
}
