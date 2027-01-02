package com.taptapdesign.stacktosix;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.MediaPlayer;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Map;

/** Existing Journey environments. Each visible route selects a bounded set of loops. */
final class AndroidJourneyAmbience {
    private static final String WORLDS = "assets/sound/worlds/";
    private static final String BEACH = "assets/sound/Board transitions/Beach/";
    private static final String WORLD_BED = WORLDS + "crumbleworlds.wav";
    private static final String UFO = "assets/sound/Board transitions/Area 55/ufo movement.wav";
    private static final String BEES = WORLDS + "Forest/soft bees ambiance.wav";
    private final Context context;
    private final Handler gaps = new Handler(Looper.getMainLooper());
    private final Map<String, Voice> active = new LinkedHashMap<>();
    private boolean audible, ducked, hub, gameplay, journey, result, shipVisible;
    private long worldBedFadeAt;
    private int world;

    private static final class Voice {
        MediaPlayer player;
        float gain;
        float envelope = 1;
        final Object fade = new Object();
        boolean ready, resting;
        Voice(MediaPlayer player, float gain) { this.player = player; this.gain = gain; }
    }

    AndroidJourneyAmbience(Context context) { this.context = context; }

    void route(boolean gameplay, int world, boolean hub, boolean journey) {
        boolean newWorld = world > 0 && !gameplay && (this.world != world || this.gameplay);
        if (newWorld) worldBedFadeAt = android.os.SystemClock.uptimeMillis() + 5000;
        if (world == 0 || gameplay) worldBedFadeAt = 0;
        if (world != 3 || gameplay) shipVisible(false);
        this.gameplay = gameplay;
        this.world = world;
        this.hub = hub;
        this.journey = journey;
        result = false;
        reconcile();
    }

    void shipVisible(boolean visible) {
        boolean next = visible && world == 3 && !gameplay;
        if (next == shipVisible) return;
        shipVisible = next;
        Voice current = active.get(UFO);
        if (next) {
            retire(UFO);
            if (audible) start(UFO, .35f);
        } else if (current != null) {
            ramp(UFO, current, 0, android.os.SystemClock.uptimeMillis(), 300, true);
        }
    }

    void result(boolean showing) {
        result = showing;
        reconcile();
    }

    void audible(boolean value) {
        audible = value;
        if (value) reconcile();
        else for (Voice voice : active.values()) {
            gaps.removeCallbacksAndMessages(voice);
            if (voice.ready && voice.player.isPlaying()) voice.player.pause();
        }
    }

    void duck(boolean value) {
        ducked = value;
        for (Voice voice : active.values()) if (voice.ready) mix(voice);
    }

    private void reconcile() {
        Map<String, Float> desired = new LinkedHashMap<>();
        long now = android.os.SystemClock.uptimeMillis();
        if (hub || worldBedFadeAt != 0 && now < worldBedFadeAt + 1000) {
            desired.put(WORLD_BED, hub ? .45f : .135f);
        }
        if (shipVisible) desired.put(UFO, .35f);
        if (world == 1 && !gameplay) {
            desired.put(BEES, .612f);
            desired.put(WORLDS + "Forest/forest nature sounds.wav", .612f);
        } else if (world == 1 && journey) {
            if (result) desired.put(BEES, .20f);
            else desired.put(WORLDS + "Forest/gameplay/forest-gameplay-sound.wav", .54f);
        } else if (world == 2 && (!gameplay || journey)) {
            desired.put(BEACH + "beach ambiance.wav", .28f);
            desired.put(BEACH + "galeb.wav", .36f);
        } else if (world == 3 && (!gameplay || journey)) {
            desired.put(WORLDS + "Area55/area55-ambient-loop-v1.wav", .36f);
        }
        for (String source : new ArrayList<>(active.keySet())) if (!desired.containsKey(source)) retire(source);
        if (!audible) return;
        for (var entry : desired.entrySet()) {
            Voice voice = active.get(entry.getKey());
            if (voice == null) start(entry.getKey(), entry.getValue());
            else {
                voice.gain = entry.getValue();
                if (voice.ready) {
                    if (entry.getKey().equals(WORLD_BED)) scheduleWorldBed(voice);
                    if (active.get(entry.getKey()) != voice) continue;
                    mix(voice);
                    if (voice.resting && entry.getKey().equals(UFO)) continue;
                    if (voice.resting) scheduleGull(entry.getKey(), voice);
                    else if (!voice.player.isPlaying()) voice.player.start();
                }
            }
        }
    }

    private void start(String source, float gain) {
        try {
            var player = AndroidGameAudio.open(context, source,
                    AndroidGameAudio.attributes(AudioAttributes.CONTENT_TYPE_MUSIC));
            Voice voice = new Voice(player, gain);
            active.put(source, voice);
            boolean gull = source.endsWith("/galeb.wav");
            boolean ship = source.equals(UFO);
            player.setOnPreparedListener(ready -> {
                if (active.get(source) != voice) return;
                voice.ready = true;
                ready.setLooping(!gull && !ship);
                if (ship && !shipVisible) {
                    retire(source);
                    return;
                }
                if (ship) {
                    voice.envelope = 0;
                    ramp(source, voice, 1, android.os.SystemClock.uptimeMillis(), 250, false);
                } else if (source.equals(WORLD_BED)) scheduleWorldBed(voice);
                if (active.get(source) != voice) return;
                mix(voice);
                if (audible) ready.start();
            });
            if (gull || ship) player.setOnCompletionListener(done -> {
                voice.resting = true;
                if (audible && gull) scheduleGull(source, voice);
            });
            player.setOnErrorListener((failed, what, extra) -> {
                Log.w("StackAudio", "Ambience playback error " + what + "/" + extra + ": " + source);
                retire(source);
                return true;
            });
            player.prepareAsync();
        } catch (Exception error) {
            retire(source);
            Log.w("StackAudio", "Unavailable ambience " + source, error);
        }
    }

    private void scheduleGull(String source, Voice voice) {
        gaps.removeCallbacksAndMessages(voice);
        gaps.postDelayed(() -> {
            if (audible && active.get(source) == voice) {
                voice.resting = false;
                voice.player.seekTo(0);
                voice.player.start();
            }
        }, voice, 15000);
    }

    private void scheduleWorldBed(Voice voice) {
        if (hub) {
            gaps.removeCallbacksAndMessages(voice.fade);
            voice.envelope = 1;
        } else {
            voice.envelope = 1;
            ramp(WORLD_BED, voice, 0, worldBedFadeAt, 1000, true);
        }
    }

    private void ramp(String source, Voice voice, float target, long start, long duration, boolean retireAtEnd) {
        gaps.removeCallbacksAndMessages(voice.fade);
        float from = voice.envelope;
        Runnable step = new Runnable() {
            @Override public void run() {
                if (active.get(source) != voice) return;
                long now = android.os.SystemClock.uptimeMillis();
                float fraction = Math.max(0, Math.min(1, (now - start) / (float) duration));
                voice.envelope = from + (target - from) * fraction;
                if (fraction == 1 && retireAtEnd) {
                    retire(source);
                    return;
                }
                if (voice.ready) mix(voice);
                if (fraction < 1) gaps.postAtTime(this, voice.fade, Math.min(start + duration, now + 40));
            }
        };
        if (start > android.os.SystemClock.uptimeMillis()) gaps.postAtTime(step, voice.fade, start);
        else step.run();
    }

    private void mix(Voice voice) {
        float gain = voice.gain * voice.envelope * (ducked ? .25f : 1);
        voice.player.setVolume(gain, gain);
    }

    private void retire(String source) {
        Voice voice = active.remove(source);
        if (voice == null) return;
        gaps.removeCallbacksAndMessages(voice);
        gaps.removeCallbacksAndMessages(voice.fade);
        voice.player.release();
    }

    void close() {
        audible = false;
        for (String source : new ArrayList<>(active.keySet())) retire(source);
    }
}
