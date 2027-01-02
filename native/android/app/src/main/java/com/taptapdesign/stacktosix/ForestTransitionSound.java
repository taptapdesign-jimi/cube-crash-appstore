package com.taptapdesign.stacktosix;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.SoundPool;
import java.util.Arrays;

/** Short Forest Stage transition cues on the owning visual clock. */
final class ForestTransitionSound {
    private static final int[] ASSETS = {R.raw.forest_stage_bees, R.raw.forest_stage_first,
            R.raw.forest_stage_second, R.raw.forest_stage_exit};
    private static final float[] TIMES = {0, .30f, .60f, .30f};
    private static final float[] GAINS = {.144f, .42f, .42f, .42f};
    private final Context context;
    private final int[] samples = new int[ASSETS.length];
    private final boolean[] loaded = new boolean[ASSETS.length];
    private final boolean[] started = new boolean[ASSETS.length];
    private SoundPool pool;
    private int bees;

    ForestTransitionSound(Context context) { this.context = context; }

    private boolean enabled() {
        return context.getSharedPreferences("settings", Context.MODE_PRIVATE).getBoolean("gameSoundsEnabled", true);
    }

    void prepare() {
        if (pool != null || !enabled()) return;
        SoundPool player = new SoundPool.Builder().setMaxStreams(4)
                .setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()).build();
        pool = player;
        player.setOnLoadCompleteListener((source, sample, status) -> {
            if (source != pool || status != 0) return;
            for (int i = 0; i < samples.length; i++) {
                if (samples[i] == sample) loaded[i] = true;
            }
        });
        for (int i = 0; i < ASSETS.length; i++) samples[i] = player.load(context, ASSETS[i], 1);
    }

    void sample(float time) {
        for (int i = 0; i < TIMES.length; i++) {
            if (started[i] || time < TIMES[i]) continue;
            if (pool != null && loaded[i] && enabled()) {
                int stream = pool.play(samples[i], GAINS[i], GAINS[i], 1, 0, 1);
                if (i == 0) bees = stream;
                started[i] = true;
            } else if (time > TIMES[i] + .10f) started[i] = true;
        }
        if (pool != null && bees != 0 && time >= 3) {
            float gain = GAINS[0] * Math.max(0, 1 - (time - 3));
            pool.setVolume(bees, gain, gain);
        }
    }

    void stop() {
        SoundPool old = pool;
        pool = null;
        bees = 0;
        Arrays.fill(loaded, false);
        if (old != null) old.release();
    }
}
