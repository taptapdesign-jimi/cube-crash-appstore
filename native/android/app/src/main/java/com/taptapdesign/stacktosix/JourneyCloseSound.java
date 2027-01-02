package com.taptapdesign.stacktosix;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.SoundPool;

/** The authored finite Journey card flip and Close layers. */
final class JourneyCloseSound {
    private static final int MENU = 0, FLIP = 1, SOFT = 2;
    private static final int[] SOURCES = {R.raw.journey_close_whoosh, R.raw.journey_card_flip,
            R.raw.journey_card_flip_soft};
    private final Context context;
    private SoundPool pool;
    private final int[] samples = new int[SOURCES.length];
    private final boolean[] ready = new boolean[SOURCES.length];

    JourneyCloseSound(Context context) { this.context = context; }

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
                if (sample == samples[i]) ready[i] = true;
            }
        });
        for (int i = 0; i < SOURCES.length; i++) samples[i] = player.load(context, SOURCES[i], 1);
    }

    void flip(boolean manual) {
        if (pool == null || !enabled()) return;
        if (!manual) {
            sound(MENU, .42f);
            sound(FLIP, .42f);
        }
        sound(SOFT, manual ? .6f : .42f);
    }

    private void sound(int index, float gain) {
        if (ready[index]) pool.play(samples[index], gain, gain, 1, 0, 1);
    }

    void stop() {
        SoundPool retired = pool;
        pool = null;
        java.util.Arrays.fill(ready, false);
        if (retired != null) retired.release();
    }
}
