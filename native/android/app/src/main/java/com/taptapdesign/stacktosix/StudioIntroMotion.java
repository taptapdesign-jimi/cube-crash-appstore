package com.taptapdesign.stacktosix;

/** Time and viewport projection from the release's NativeStudioIntroView. */
final class StudioIntroMotion {
    static final double DURATION = 4.33;
    static final double LEAD = .24;
    static final double HOLD = .10;
    static final double SPEED = (4 - LEAD) / (DURATION - HOLD - .05);
    static final double EXIT_SPEED = 1.2;
    static final double LOGO_EXIT = (3.56 - LEAD) / SPEED + HOLD;
    static final double LOGO_END = logoTime(4);
    static final double CHARACTER_ENTRY = .45;
    static final double CHARACTER_EXIT = LOGO_END + .08 - .65;
    static final double CHARACTER_END = CHARACTER_EXIT + .65;
    static final double CAPTION_ENTRY = (.95 - LEAD) / SPEED;
    static final double TABLET_WIDTH = 390;
    static final double TABLET_HEIGHT = 844;
    static final double[] LOGO_BEZIER = {.175, .885, .32, 1.275};

    record Character(String key, String still, double restScale, double x, double y,
                     double phoneSize, double tabletSize, double phoneOffset, double tabletOffset) {}

    static final Character[] CHARACTERS = {
            new Character("lik-kauc", "lik-kauc", 1.1475, 0, 40, 1, 1.15, 0, .02),
            new Character("lik-gitara", "lik-gitara", 1.10, 0, 16, 1.05, 1.15, 0, .05),
            new Character("lik-slikanje", "lik slikanje", 1.08, 20, 10, 1.05, 1.10, .04, .05),
            new Character("lik-cvijet", "lik-cvijet", 1.08, 0, 8, 1, 1.10, 0, .05),
            new Character("lik-board", "lik-board", 1.04, 0, 16, 1, 1.10, 0, .07),
            new Character("lik-game", "lik-game", 1.08, 0, 0, 1, 1.10, 0, .05),
            new Character("lik-laptop", "lik-laptop", 1.7424, 0, 8, 1, 1.10, 0, .02),
            new Character("lik-speceraj", "lik-speceraj", 1.37214, 0, 20, 1, 1, .02, .05),
            new Character("pas-novine", "pas novine", 1.43, 0, 16, .96, 1.21, 0, .04)
    };

    record Layout(boolean tablet, double width, double height, double offsetX, double offsetY, double projection,
                  double logoWidth, double logoHeight, double logoTop, double characterWidth, double characterHeight,
                  double characterX, double characterY) {
        static Layout make(double viewportW, double viewportH, double insetLeft, double insetTop,
                           double insetRight, double insetBottom, double logoAspect, double characterAspect,
                           Character character) {
            boolean tablet = viewportW >= 600 && viewportH >= 850 && viewportH > viewportW;
            double width = tablet ? TABLET_WIDTH : viewportW, height = tablet ? TABLET_HEIGHT : viewportH;
            double availableWidth = viewportW - insetLeft - insetRight, availableHeight = viewportH - insetTop - insetBottom;
            double projection = tablet ? Math.max(0, Math.min(1.33, Math.min(Math.max(0, availableWidth - 48) / width,
                    availableHeight / height))) : 1;
            double ox = tablet ? insetLeft + (availableWidth - width * projection) / 2 : 0;
            double oy = tablet ? insetTop + (availableHeight - height * projection) / 2 : 0;
            double logoWidth = Math.min(width * .806, 315), logoHeight = logoWidth * logoAspect;
            double characterWidth = Math.min(width * .74, 289);
            double characterHeight = Math.min(height * .54, characterWidth * characterAspect);
            double top = (height - logoHeight - 29 - 20 - characterHeight) / 2;
            double size = tablet ? 1.5 * .70 * character.tabletSize() : character.phoneSize();
            double dy = character.y() + height * (tablet ? character.tabletOffset() : character.phoneOffset());
            return new Layout(tablet, width, height, ox, oy, projection, logoWidth, logoHeight, top,
                    characterWidth * size, characterHeight * size, width / 2 + character.x(),
                    top + logoHeight + 49 + characterHeight / 2 + dy);
        }
    }

    record Glyph(double scale, double alpha, double tiltX, double tiltY, double depth) {}

    private StudioIntroMotion() {}

    static double logoTime(double source) {
        double clock = Math.max(0, Math.min(4, source) - LEAD) / SPEED + (source > 2.9600001 ? HOLD : 0);
        return clock <= LOGO_EXIT ? clock : LOGO_EXIT + (clock - LOGO_EXIT) / EXIT_SPEED;
    }

    static double logoSource(double time) {
        double clock = time <= LOGO_EXIT ? time : LOGO_EXIT + (time - LOGO_EXIT) * EXIT_SPEED;
        double holdStart = (2.96 - LEAD) / SPEED;
        if (clock <= holdStart) return Math.max(LEAD, LEAD + clock * SPEED);
        if (clock <= holdStart + HOLD) return 2.96;
        return Math.min(4, LEAD + (clock - HOLD) * SPEED);
    }

    static double characterScale(double time, double rest) {
        if (time < CHARACTER_ENTRY) return rest * .82;
        if (time < CHARACTER_ENTRY + .55) return rest * (.82 + .18 * backOut((time - CHARACTER_ENTRY) / .55, 1.8));
        if (time < CHARACTER_EXIT) return rest;
        return rest * (1 - backIn((time - CHARACTER_EXIT) / .65, 2.2));
    }

    static double fallbackLogoScale(double time) {
        if (time < .65) return bezier((time - .045) / .65, LOGO_BEZIER);
        if (time < LOGO_EXIT) return 1;
        return 1 - backIn((time - LOGO_EXIT) / (LOGO_END - LOGO_EXIT), 2.2);
    }

    static Glyph glyph(double time, int index) {
        double exit = time - (CHARACTER_EXIT - .10) - index * .05;
        if (exit >= 0) {
            if (exit < .13) {
                double p = cubicOut(exit / .13);
                return new Glyph(1 + .1 * p, 1, 0, 0, 30 * p);
            }
            double p = Math.pow(unit((exit - .13) / .17), 3);
            int sign = index % 2 == 0 ? 1 : -1;
            return new Glyph(1.1 * (1 - p), 1 - p, sign * 45 * p, sign * 30 * p, 30 - 130 * p);
        }
        double local = (time - CAPTION_ENTRY - index * .12) * .44 / (.44 + 7 * .02 + 1 - 7 * .12);
        if (local < 0) return new Glyph(0, 0, 0, 0, 0);
        if (local < .24) {
            double p = backOut(local / .24, 2);
            return new Glyph(1.32 * p, p, -5 * p, 0, 20 * p);
        }
        if (local < .34) {
            double p = cubicOut((local - .24) / .10);
            return new Glyph(mix(1.32, .90, p), 1, -5 * (1 - p), 0, 20 * (1 - p));
        }
        if (local < .44) {
            double p = backOut((local - .34) / .10, 1.5);
            return new Glyph(mix(.90, 1, p), 1, 0, 0, 0);
        }
        return new Glyph(1, 1, 0, 0, 0);
    }

    static double unit(double value) { return Math.min(1, Math.max(0, value)); }
    static double mix(double a, double b, double t) { return a + (b - a) * t; }
    private static double cubicOut(double t) { return 1 - Math.pow(1 - unit(t), 3); }
    private static double backOut(double t, double overshoot) {
        double p = unit(t) - 1;
        return 1 + p * p * ((overshoot + 1) * p + overshoot);
    }
    private static double backIn(double t, double overshoot) {
        double p = unit(t);
        return p * p * ((overshoot + 1) * p - overshoot);
    }
    static double bezier(double time, double[] control) {
        if (time <= 0 || time >= 1) return unit(time);
        double lo = 0, hi = 1;
        for (int i = 0; i < 21; i++) {
            double middle = (lo + hi) / 2;
            if (cubic(middle, control[0], control[2]) < time) lo = middle;
            else hi = middle;
        }
        return cubic((lo + hi) / 2, control[1], control[3]);
    }
    private static double cubic(double value, double a, double b) {
        double inv = 1 - value;
        return 3 * inv * inv * value * a + 3 * inv * value * value * b + value * value * value;
    }
}
