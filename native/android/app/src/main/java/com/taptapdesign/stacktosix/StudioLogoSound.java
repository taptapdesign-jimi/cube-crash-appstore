package com.taptapdesign.stacktosix;

import android.view.View;

/** iOS wood, crate and smoke contacts on the existing studio plaque timeline. */
final class StudioLogoSound {
    private static final String WOOD = "assets/sound/merge 6/wood.wav";
    private static final String AIR = "assets/sound/cjelina flip/Gentle_airy_whoosh_w_#4-1789152312787.wav";
    private static final String CRATE = "assets/sound/crate and backpack animaitons/crate/";
    private static final float MIX = .444823811f;
    private static final double SPEED_PEAK = .2371254081;
    private static final Swing[] SWINGS = {
            new Swing(.97, 27, 3, 1, .075),
            new Swing(1.04 + .24 * SPEED_PEAK, 23, 4, 1.05f, .065),
            new Swing(1.28 + .28 * SPEED_PEAK, 14, 1, 1.08f, .135),
            new Swing(1.56 + .28 * SPEED_PEAK, 7.5, 3, 1.05f, .075),
            new Swing(1.84 + .32 * SPEED_PEAK, 3.3, 4, 1.08f, .065),
            new Swing(2.16 + .28 * SPEED_PEAK, .8, 1, 1.1f, .135),
            new Swing(2.72 + .24 * SPEED_PEAK, 15, 3, 1, .075)
    };

    private record Swing(double sourceTime, double angle, int crate, float rate, double attack) {
        double contact() {
            return Math.max(StudioIntroMotion.CAPTION_ENTRY,
                    StudioIntroMotion.logoTime(sourceTime) - attack / rate);
        }
    }

    private StudioLogoSound() {}

    static void schedule(View owner, double elapsed) {
        AndroidGameAudio audio = AndroidGameAudio.from(owner);
        if (audio == null) return;
        double fall = StudioIntroMotion.logoTime(.52), landing = StudioIntroMotion.logoTime(.84);
        double exit = StudioIntroMotion.logoTime(3.56);
        cue(audio, owner, elapsed, fall, AIR, .85f, .95f, .42, .06);
        cue(audio, owner, elapsed, fall, CRATE + "crate2.wav", .54f, 1, .45, .06);
        cue(audio, owner, elapsed, landing, WOOD, .273f, 1, .22, .04);
        cue(audio, owner, elapsed, landing, "assets/sound/card reveal/poof.wav", .43f, 1, .70, .08);
        cue(audio, owner, elapsed, SWINGS[0].contact(), WOOD, .231f, 1.05f, .18, .04);
        cue(audio, owner, elapsed, SWINGS[1].contact(), WOOD, .189f, .98f, .18, .04);
        for (Swing swing : SWINGS) {
            if (swing.contact() >= StudioIntroMotion.CHARACTER_END - .10) continue;
            float gain = (float) Math.max(.16, .54 * Math.sqrt(swing.angle() / 27));
            cue(audio, owner, elapsed, swing.contact(), CRATE + "crate " + swing.crate() + ".wav",
                    gain, swing.rate(), .24, .04);
        }
        cue(audio, owner, elapsed, exit - .10, WOOD, .273f, 1, .22, .04);
        cue(audio, owner, elapsed, exit - .10, AIR, .65f, 1.2f, .36, .05);
        cue(audio, owner, elapsed, exit, CRATE + "crate 3.wav", .54f, 1, .36, .06);
        cue(audio, owner, elapsed, exit, "assets/sound/card reveal/puf.wav", .85f, 1, .43, .06);
    }

    private static void cue(AndroidGameAudio audio, View owner, double elapsed, double moment,
                            String path, float gain, float rate, double duration, double fade) {
        if (moment >= elapsed) audio.studioLogoClip(owner, path, gain * MIX, rate, moment - elapsed, duration, fade);
    }
}
