package com.taptapdesign.stacktosix;

import android.animation.ValueAnimator;
import android.content.Context;
import android.media.MediaPlayer;
import android.util.Log;

/** Two authored soundtrack routes, with the original intro and loop frame split. */
final class AndroidGameMusic {
    private static final float MENU = .578f * .8f * .7f;
    private static final float GAMEPLAY = .11f * 1.4f;
    private final Context context;
    private final int[] positions = new int[2];
    private final boolean[] loops = new boolean[2];
    private Deck current, departing;
    private boolean gameplay, audible, ducked, result, arcadeResult, saxActive, resultSaxFinished;
    private long resultEpoch;

    AndroidGameMusic(Context context) { this.context = context; }

    void route(boolean gameplay) {
        this.gameplay = gameplay;
        resetResultHook();
        result = false;
        reconcile();
    }

    void result(boolean showing, boolean arcade) {
        resetResultHook();
        result = showing;
        arcadeResult = arcade;
        if (current != null && audible) current.fade(target(), showing ? 420 : 1000, null);
    }

    private void resetResultHook() {
        resultEpoch++;
        saxActive = false;
        resultSaxFinished = false;
    }

    Runnable beginResultSax() {
        if (!result) return null;
        long epoch = ++resultEpoch;
        saxActive = true;
        if (current != null && audible) current.fade(target(), 420, null);
        traceResultMusic("duck");
        return () -> {
            if (resultEpoch != epoch) return;
            saxActive = false;
            resultSaxFinished = true;
            if (current != null && audible) current.fade(target(), 1000, null);
            traceResultMusic("resume");
        };
    }

    private void traceResultMusic(String event) {
        if (Log.isLoggable("StackAudio", Log.DEBUG))
            Log.d("StackAudio", "Result soundtrack " + event + " target=" + target());
    }

    void audible(boolean active, boolean enabled) {
        audible = active;
        if (!enabled) {
            retireCurrent();
        } else if (active) reconcile();
        else if (current != null) current.pause();
        if (!active && departing != null) {
            departing.close();
            departing = null;
        }
    }

    void duck(boolean value) {
        ducked = value;
        if (current != null && audible) current.fade(target(), 180, null);
    }

    private float target() {
        float gain = gameplay ? GAMEPLAY : MENU;
        if (result) {
            if (saxActive) gain = 0;
            else if (resultSaxFinished) gain = arcadeResult ? GAMEPLAY : MENU;
            else if (arcadeResult) gain = .07f;
        }
        return ducked ? gain * .25f : gain;
    }

    private void reconcile() {
        if (!audible) return;
        int track = gameplay ? 1 : 0;
        if (current != null && current.track == track) {
            current.start();
            current.fade(target(), 420, null);
            return;
        }
        if (departing != null) departing.close();
        Deck old = current;
        departing = old;
        if (old != null) remember(old);
        Deck replacement = new Deck(track);
        current = replacement;
        try {
            replacement.prepare(() -> {
                if (current != replacement || !audible) return;
                replacement.start();
                replacement.fade(target(), old == null ? 420 : 1250, null);
                if (departing == old && old != null) old.fade(0, 1250, () -> {
                    old.close();
                    if (departing == old) departing = null;
                });
            });
        } catch (Exception failure) {
            Log.e("StackAudio", "Soundtrack preparation failed", failure);
            failed(replacement);
        }
    }

    private void failed(Deck deck) {
        deck.close();
        if (current != deck) return;
        current = null;
        if (departing != null) {
            departing.close();
            departing = null;
        }
    }

    private void remember(Deck deck) {
        if (!deck.ready) return;
        positions[deck.track] = deck.player().getCurrentPosition();
        loops[deck.track] = deck.inLoop;
    }

    private void retireCurrent() {
        if (current == null) return;
        remember(current);
        current.close();
        current = null;
    }

    void close() {
        audible = false;
        retireCurrent();
        if (departing != null) {
            departing.close();
            departing = null;
        }
    }

    private final class Deck {
        final int track;
        MediaPlayer intro, loop;
        boolean introReady, loopReady, ready, inLoop, closed;
        float gain;
        ValueAnimator fade;

        Deck(int track) {
            this.track = track;
            inLoop = loops[track];
        }

        void prepare(Runnable available) throws java.io.IOException {
            String name = track == 0 ? "menu" : "gameplay";
            var attributes = AndroidGameAudio.attributes(android.media.AudioAttributes.CONTENT_TYPE_MUSIC);
            loop = AndroidGameAudio.open(context, name + "-loop.wav", attributes);
            loop.setOnPreparedListener(player -> {
                if (closed) return;
                player.setLooping(true);
                loopReady = true;
                prepared(available);
            });
            loop.setOnErrorListener((player, what, extra) -> {
                Log.e("StackAudio", "Soundtrack loop error " + what + "/" + extra);
                failed(this);
                return true;
            });
            if (inLoop) introReady = true;
            else {
                intro = AndroidGameAudio.open(context, name + "-intro.wav", attributes);
                intro.setOnPreparedListener(player -> {
                    if (closed) return;
                    introReady = true;
                    prepared(available);
                });
                intro.setOnCompletionListener(player -> {
                    if (closed || player != intro) return;
                    inLoop = true;
                    intro = null;
                    player.release();
                });
                intro.setOnErrorListener((player, what, extra) -> {
                    Log.e("StackAudio", "Soundtrack intro error " + what + "/" + extra);
                    failed(this);
                    return true;
                });
                intro.prepareAsync();
            }
            loop.prepareAsync();
        }

        private void prepared(Runnable available) {
            if (ready || !introReady || !loopReady || closed) return;
            ready = true;
            if (intro != null) intro.setNextMediaPlayer(loop);
            volume(0);
            Runnable begin = () -> {
                if (closed) return;
                available.run();
            };
            if (positions[track] > 0) {
                MediaPlayer media = player();
                media.setOnSeekCompleteListener(seeked -> {
                    seeked.setOnSeekCompleteListener(null);
                    begin.run();
                });
                media.seekTo(positions[track], MediaPlayer.SEEK_CLOSEST);
            } else begin.run();
        }

        MediaPlayer player() { return inLoop ? loop : intro; }
        void start() { if (ready && !closed) player().start(); }

        void pause() {
            if (fade != null) fade.cancel();
            if (ready && !closed && player().isPlaying()) player().pause();
        }

        void volume(float value) {
            gain = value;
            if (intro != null && introReady) intro.setVolume(value, value);
            if (loop != null && loopReady) loop.setVolume(value, value);
        }

        void fade(float to, long duration, Runnable end) {
            if (!ready || closed) {
                if (end != null) end.run();
                return;
            }
            if (fade != null) fade.cancel();
            fade = ValueAnimator.ofFloat(gain, to);
            fade.setDuration(duration);
            fade.addUpdateListener(value -> volume((float) value.getAnimatedValue()));
            if (end != null) fade.addListener(new android.animation.AnimatorListenerAdapter() {
                private boolean cancelled;
                @Override public void onAnimationCancel(android.animation.Animator animation) { cancelled = true; }
                @Override public void onAnimationEnd(android.animation.Animator animation) {
                    if (!cancelled && fade == animation && !closed) end.run();
                }
            });
            fade.start();
        }

        void close() {
            if (closed) return;
            closed = true;
            if (fade != null) fade.cancel();
            if (intro != null) intro.release();
            if (loop != null) loop.release();
            intro = loop = null;
        }
    }
}
