package com.taptapdesign.stacktosix;

import android.graphics.Bitmap;

/** The iOS detail shadow's radial stops, blur padding and post-blur alpha gain. */
final class CollectionGroundShadow {
    private static final int PADDING = 30;
    private static final int RADIUS = 30;
    private static final float[] GAUSSIAN = kernel();

    record Pose(float x, float scaleX, float scaleY, float alpha) {
        Pose approaching(Pose target, float amount) {
            return new Pose(x + (target.x - x) * amount,
                    scaleX + (target.scaleX - scaleX) * amount,
                    scaleY + (target.scaleY - scaleY) * amount,
                    alpha + (target.alpha - alpha) * amount);
        }
    }

    record Response(float motion, float width, float opacity, float follow, double lag) {
        static Response forIdentity(String identity) {
            return switch (identity) {
                case "kanta" -> new Response(.5f, 0, .5f, 1, .06);
                case "wild-star" -> new Response(.85f, .35f, .75f, .65f, .045);
                case "flower" -> new Response(.75f, 0, .85f, 0, .065);
                case "barell" -> new Response(1, 1, .85f, 1, 0);
                case "bee" -> new Response(.85f, .3f, .75f, .45f, .075);
                case "fish" -> new Response(.8f, .25f, .5f, .45f, .09);
                case "laser-gun" -> new Response(.9f, .4f, .65f, .8f, .04);
                case "bloob-ball" -> new Response(.7f, 0, .65f, .6f, .08);
                default -> new Response(1, 1, 1, 1, 0);
            };
        }

        Pose target(String identity, float center, float bodyCenter, float lift, float footprint, double seconds) {
            if (identity.equals("kite")) {
                double phase = seconds * 2 * Math.PI / CollectionDetailArtwork.KITE_GLIDE_PERIOD;
                float glideLift = (float) ((1 - Math.cos(phase)) / 2);
                float sway = (float) Math.sin(phase);
                return new Pose(center + 4 * sway, 1 - .18f * glideLift,
                        1 - .12f * glideLift, .96f - .32f * glideLift);
            }
            float proximity = Math.max(.4f, Math.min(1.15f, 32 / Math.max(16, 32 + lift)));
            boolean barrel = identity.equals("barell");
            boolean juice = identity.equals("wild-juice");
            float shadowFollow = juice ? smooth((proximity - .4f) / .15f) : follow;
            float scale = 1 + (proximity - 1) * motion;
            float alphaProximity = barrel ? 1 : proximity;
            float rawAlpha = Math.min(1, .5f + (alphaProximity - .4f) / .7f * .5f);
            float contact = barrel || juice ? 1 - .2f * smooth((proximity - .4f) / .6f) : 1;
            return new Pose(center + (bodyCenter - center) * shadowFollow,
                    scale * (1 + (footprint - 1) * width) * contact, scale, 1 + (rawAlpha - 1) * opacity);
        }

        private static float smooth(float input) {
            float t = Math.max(0, Math.min(1, input));
            return t * t * (3 - 2 * t);
        }
    }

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
