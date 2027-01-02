package com.taptapdesign.stacktosix;

/** Original Journey foreground path and entry pose from NativeJourneyBottomDecorPlan. */
final class JourneyBoardDecorPlan {
    static final double ENTRY_DURATION = .62;
    private static final String ROOT = "assets/journey assets/";

    record Pose(double offsetY, double scaleX, double scaleY, double opacity) {}

    private JourneyBoardDecorPlan() {}

    static String asset(int board, int forestChoice, boolean highDensity) {
        if (board >= 21) {
            return ROOT + "robo/robo hud/area" + (board - 20) + (highDensity ? "@2x.png" : ".png");
        }
        if (board >= 11) {
            int unit = board - 10;
            String density = !highDensity || unit == 9 ? "" : unit == 3 ? "@3x" : "@2x";
            return ROOT + "beach/beach hud/beach-hud" + unit + density + ".png";
        }
        return ROOT + "bottom" + forestChoice + (highDensity ? "@2x.png" : ".png");
    }

    static Pose entry(double seconds) {
        if (seconds < .48) {
            double p = 1 - Math.pow(1 - unit(seconds / .48), 4);
            return new Pose(mix(84, 0, p), mix(.94, 1.018, p), mix(.82, .985, p), p);
        }
        double p = 1 - Math.pow(1 - unit((seconds - .48) / .14), 3);
        return new Pose(0, mix(1.018, 1, p), mix(.985, 1, p), 1);
    }

    private static double unit(double value) {
        return Math.max(0, Math.min(1, value));
    }

    private static double mix(double start, double end, double progress) {
        return start + (end - start) * progress;
    }
}
