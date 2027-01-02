package com.taptapdesign.stacktosix;

import android.content.Context;
import android.content.res.AssetFileDescriptor;
import android.media.AudioAttributes;
import android.media.SoundPool;
import android.media.MediaPlayer;
import android.media.PlaybackParams;
import android.os.Handler;
import android.os.Looper;
import java.io.IOException;
import java.util.Arrays;

/** Board-scoped playback of the board contact and Wild delivery and HUD coin cues from iOS. */
final class OrdinaryBoardSound {
    private enum Voice { PICKUP, RETURN, STACK, SIX_BOOM, SIX_STACK }

    private enum Clip {
        WOOSH(R.raw.board_wood_woosh), STACK(R.raw.board_wood_stack), BOOM(R.raw.board_six_boom),
        WILD_LANDING(R.raw.board_wild_landing), HUD_COIN(R.raw.board_hud_coin_sound), TNT_COIN(R.raw.board_tnt_coin_sound);

        final int resource;
        Clip(int resource) { this.resource = resource; }
    }

    private final TempoLayer wood = new TempoLayer(R.raw.board_wood_contact, "wood.wav", 1.5f);
    private final TempoLayer primary = new TempoLayer(R.raw.board_six_primary, "merge six obicna.mp3", 1.3f);
    private final TempoLayer crash = new TempoLayer(R.raw.board_six_crash, "merge6 crash.mp3", 1.3f);

    private final Context context;
    private final Handler tails = new Handler(Looper.getMainLooper());
    private final int[] samples = new int[Clip.values().length];
    private final boolean[] loaded = new boolean[samples.length];
    private final int[] streams = new int[Voice.values().length];
    private SoundPool pool;
    private float reviewGain = 1f;
    private int barrelSample;
    private boolean barrelReady;
    private String barrelSource;
    private float barrelGain;

    OrdinaryBoardSound(Context context) { this.context = context; }

    private boolean enabled() {
        return context.getSharedPreferences("settings", Context.MODE_PRIVATE).getBoolean("gameSoundsEnabled", true);
    }

    void prepare() {
        if (pool != null || !enabled()) return;
        reviewGain = AndroidGameAudio.reviewOutputGain(context);
        // Seven coin tails can overlap the four contact layers in a reduced-motion burst.
        SoundPool player = new SoundPool.Builder().setMaxStreams(12)
                .setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()).build();
        pool = player;
        player.setOnLoadCompleteListener((source, sample, status) -> {
            if (source != pool || status != 0) return;
            if (sample == barrelSample) barrelReady = true;
            for (int i = 0; i < samples.length; i++) {
                if (samples[i] == sample) loaded[i] = true;
            }
        });
        for (Clip clip : Clip.values()) samples[clip.ordinal()] = player.load(context, clip.resource, 1);
        wood.prepare();
        primary.prepare();
        crash.prepare();
    }

    void pickup() {
        if (enabled()) playVoice(Voice.PICKUP, Clip.WOOSH, .2592f, 1);
    }

    void rejected() {
        if (enabled()) playVoice(Voice.RETURN, Clip.WOOSH, .24f, 1);
    }

    void contact(boolean six) {
        if (pool == null || !enabled()) return;
        if (!six) {
            playContact(Voice.STACK, Clip.STACK, "stack.mp3", .48f, 1);
            wood.play(.2304f);
            return;
        }
        playMergeSix(1);
    }

    boolean beeFoundation() {
        if (pool == null || !enabled() || !primary.ready || !crash.ready
                || !loaded[Clip.BOOM.ordinal()] || !loaded[Clip.STACK.ordinal()]) return false;
        playMergeSix(.65f);
        return true;
    }

    private void playMergeSix(float level) {
        tails.removeCallbacksAndMessages(null);
        // Dispatch the decoded attack before the tempo layers make MediaPlayer calls.
        playContact(Voice.SIX_BOOM, Clip.BOOM, "merge6 boom.mp3", .36f * level, 1);
        playContact(Voice.SIX_STACK, Clip.STACK, "stack.mp3", .48f * level, 1);
        primary.play(.3f * level);
        float crashGain = .1632f * level;
        boolean crashStarted = crash.play(crashGain);
        if (!crashStarted) return;
        // The iOS crash layer stops at 892 ms with a 120 ms fade.
        for (int step = 1; step <= 5; step++) {
            float gain = crashGain * (1 - step / 6f);
            tails.postDelayed(() -> crash.volume(gain), 772 + 20L * step);
        }
        tails.postDelayed(crash::rewind, 892);
    }

    private void playContact(Voice voice, Clip sample, String clip, float gain, float rate) {
        if (playVoice(voice, sample, gain, rate) != 0) traceContact(clip, gain, rate);
    }

    private static void traceContact(String clip, float gain, float rate) {
        if (android.util.Log.isLoggable("StackAudio", android.util.Log.DEBUG)) {
            android.util.Log.d("StackAudio", "Started cue: assets/sound/merge 6/" + clip
                    + " gain=" + gain + " rate=" + rate + " pitch=1.0 latenessMs=0");
        }
    }

    /** SoundPool rate shifts pitch. These three iOS players change tempo independently. */
    private final class TempoLayer {
        private final int resource;
        private final String source;
        private final float rate;
        private MediaPlayer player;
        private boolean ready, started;

        TempoLayer(int resource, String source, float rate) {
            this.resource = resource;
            this.source = source;
            this.rate = rate;
        }

        void prepare() {
            MediaPlayer candidate = new MediaPlayer();
            player = candidate;
            try (AssetFileDescriptor file = context.getResources().openRawResourceFd(resource)) {
                candidate.setAudioAttributes(AndroidGameAudio.attributes(AudioAttributes.CONTENT_TYPE_SONIFICATION));
                candidate.setDataSource(file.getFileDescriptor(), file.getStartOffset(), file.getLength());
                candidate.setOnPreparedListener(prepared -> ready = player == prepared);
                candidate.setOnErrorListener((failed, what, extra) -> {
                    if (player == failed) release();
                    return true;
                });
                candidate.prepareAsync();
            } catch (IOException | RuntimeException error) {
                release();
            }
        }

        boolean play(float gain) {
            if (!ready) return false;
            try {
                if (started) rewind();
                volume(gain);
                player.setPlaybackParams(new PlaybackParams().setSpeed(rate).setPitch(1f)
                        .setAudioFallbackMode(PlaybackParams.AUDIO_FALLBACK_MODE_FAIL));
                player.start();
                started = true;
                traceContact(source, gain, rate);
                return true;
            } catch (IllegalStateException | IllegalArgumentException error) {
                release();
                return false;
            }
        }

        void volume(float gain) {
            if (ready) player.setVolume(gain, gain);
        }

        void rewind() {
            if (!ready) return;
            player.pause();
            player.seekTo(0, MediaPlayer.SEEK_CLOSEST);
            started = false;
        }

        void release() {
            ready = started = false;
            MediaPlayer retired = player;
            player = null;
            if (retired != null) retired.release();
        }
    }

    void wildLanding() {
        if (enabled()) play(Clip.WILD_LANDING, .3f, 1);
    }

    void tntCoinLaunch() {
        if (enabled() && play(Clip.TNT_COIN, .12f, 1) != 0
                && android.util.Log.isLoggable("StackAudio", android.util.Log.DEBUG)) {
            android.util.Log.d("StackAudio", "Started cue: assets/sound/coins/tnt coin.wav gain=0.12 rate=1.0 latenessMs=0");
        }
    }

    void hudCoinArrival(float sizeFraction) {
        if (!enabled()) return;
        float gain = .6f * (1.05f + .20f * sizeFraction);
        // Keep the relative size accents under the review mixer’s unity limit.
        float outputGain = gain * Math.min(reviewGain, 1f / .75f);
        if (play(Clip.HUD_COIN, outputGain, 1) != 0
                && android.util.Log.isLoggable("StackAudio", android.util.Log.DEBUG)) {
            android.util.Log.d("StackAudio", "Started cue: assets/sound/coins/hud coin.wav"
                    + " gain=" + outputGain + " authoredGain=" + gain + " rate=1.0 latenessMs=0");
        }
    }

    void prepareBarrelRepeat(String packagedPath, String source, float gain) {
        if (pool == null || !enabled()) return;
        if (barrelSample != 0) pool.unload(barrelSample);
        barrelSample = 0;
        barrelReady = false;
        barrelSource = source;
        barrelGain = gain;
        try (AssetFileDescriptor file = context.getAssets().openFd(packagedPath)) {
            barrelSample = pool.load(file, 1);
        } catch (IOException ignored) {
            // The authored effects transport still owns playback if preparation fails.
        }
    }

    boolean barrelRepeat() {
        if (!enabled() || pool == null || !barrelReady) return false;
        if (pool.play(barrelSample, barrelGain, barrelGain, 1, 0, 1) == 0) return false;
        if (android.util.Log.isLoggable("StackAudio", android.util.Log.DEBUG)) {
            android.util.Log.d("StackAudio", "Started cue: " + barrelSource + " gain=" + barrelGain
                    + " rate=1.0 latenessMs=0");
        }
        return true;
    }

    private int playVoice(Voice voice, Clip clip, float gain, float rate) {
        if (pool == null) return 0;
        int index = voice.ordinal();
        int previous = streams[index];
        if (previous != 0) pool.stop(previous);
        int stream = play(clip, gain, rate);
        streams[index] = stream;
        if (previous != 0 && stream != 0 && android.util.Log.isLoggable("StackAudio", android.util.Log.DEBUG)) {
            android.util.Log.d("StackAudio", "Replaced board voice: " + voice);
        }
        return stream;
    }

    private int play(Clip clip, float gain, float rate) {
        int index = clip.ordinal();
        if (pool == null || !loaded[index]) return 0;
        return pool.play(samples[index], gain, gain, 1, 0, rate);
    }

    void stop() {
        tails.removeCallbacksAndMessages(null);
        SoundPool retired = pool;
        pool = null;
        barrelSample = 0;
        barrelReady = false;
        barrelSource = null;
        Arrays.fill(loaded, false);
        Arrays.fill(streams, 0);
        if (retired != null) retired.release();
        wood.release();
        primary.release();
        crash.release();
    }
}
