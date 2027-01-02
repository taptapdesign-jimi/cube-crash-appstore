package com.taptapdesign.stacktosix;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.AssetFileDescriptor;
import android.media.AudioAttributes;
import android.media.AudioFocusRequest;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.media.PlaybackParams;
import android.media.SoundPool;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.View;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

/** Activity audio boundary for committed Android scene contacts using the iOS catalog. */
final class AndroidGameAudio {
    private static final String TAG = "StackAudio";
    private static final String ROOT = "release-audio/";
    private static final int MAX_VOICES = 20;
    private static final AudioAttributes EFFECTS = attributes(AudioAttributes.CONTENT_TYPE_SONIFICATION);
    private static final AudioAttributes SPEECH = attributes(AudioAttributes.CONTENT_TYPE_SPEECH);

    private final Context context;
    private final SharedPreferences preferences;
    private final AndroidGameMusic music;
    private final AndroidJourneyAmbience ambience;
    private final AudioManager manager;
    private final AudioFocusRequest focus;
    private final Handler clock = new Handler(Looper.getMainLooper());
    private static final String[] CONTACT_GROUPS = {
            "tab", "back", "cardTap", "modalWhoosh", "exitModal", "swipe", "cleanCTA0", "noMoves"
    };
    private static final int MAX_CONTACT_STREAMS = 12;
    private final Map<String, Integer> contactSamples = new LinkedHashMap<>();
    private final HashSet<Integer> readyContactSamples = new HashSet<>();
    private final Map<Integer, View> contactStreams = new LinkedHashMap<>();
    private SoundPool contactPool;
    private float contactReviewGain = 1;
    private static final String[] BEE_GROUPS = {"poof", "bee", "beeFinale"};
    private static final String BEE_AUDIO = "assets/sound/Wild and special kockice/bee/";
    private static final class Contact {
        final MediaPlayer player;
        final float gain;
        final View board;
        boolean ready;

        Contact(MediaPlayer player, float gain, View board) {
            this.player = player;
            this.gain = gain;
            this.board = board;
        }
    }
    private final Map<String, Contact> preparedContacts = new LinkedHashMap<>();
    private final Map<String, Contact> selectedWildContacts = new LinkedHashMap<>();
    private final Map<String, Contact> selectedWildRepeats = new LinkedHashMap<>();
    private View selectedWildBoard;
    private String selectedWildGroup;
    private final Map<String, Contact> tntBonusContacts = new LinkedHashMap<>();
    private final Map<String, Contact> boardEntryContacts = new LinkedHashMap<>();
    private View boardEntryOwner;
    private View beeBoard;
    private final Map<MediaPlayer, Object> voices = new LinkedHashMap<>();
    private final Map<MediaPlayer, StudioIntroView> studioVoices = new LinkedHashMap<>();
    private final Map<MediaPlayer, Runnable> resultSaxReleases = new LinkedHashMap<>();
    private final Map<String, Integer> lastChoices = new LinkedHashMap<>();
    private final Object speechVoice = new Object();
    private final Object arcadeCelebration = new Object();
    private final Object arcadeCharacter = new Object();
    private final Object roundWon = new Object();
    private final Object rewardReveal = new Object();
    private final Object rewardSpeech = new Object();
    private final java.util.LinkedHashSet<String> tutorialQueue = new java.util.LinkedHashSet<>();
    private View speechOwner;
    private static final String TUTORIAL_BARK = "nala-bark";
    private String tutorialScene;
    private boolean interimRewardSpeaking;
    private SpeechLine queuedRewardSpeech;

    private record SpeechLine(String source, float gain, double delay) {}

    final class KantaFade {
        private final Map<MediaPlayer, Float> captured = new LinkedHashMap<>();
        private float fraction;

        void sample(double progress) {
            fraction = (float) Math.min(1, Math.max(0, progress));
            var iterator = captured.entrySet().iterator();
            while (iterator.hasNext()) {
                var entry = iterator.next();
                MediaPlayer player = entry.getKey();
                if (!voices.containsKey(player)) {
                    iterator.remove();
                } else if (fraction == 1) {
                    retire(player);
                    iterator.remove();
                } else {
                    float gain = entry.getValue() * (1 - fraction);
                    player.setVolume(gain, gain);
                }
            }
        }
    }

    KantaFade playKantaContact(View board) {
        KantaFade capture = new KantaFade();
        play(board, "kanta", null, 0, Double.NaN, 1, capture);
        return capture;
    }

    KantaFade playKantaWalking(View board, KantaFade capture) {
        KantaFade selected = capture == null ? new KantaFade() : capture;
        play(board, "kantaWalking", null, 0, Double.NaN, 1, selected);
        return selected;
    }
    private final SharedPreferences.OnSharedPreferenceChangeListener preferenceListener = (prefs, key) -> {
        if ("musicEnabled".equals(key) || "gameSoundsEnabled".equals(key)) reconcileSettings();
    };
    private JSONObject groups = new JSONObject(), speech = new JSONObject(), speechPolicy = new JSONObject();
    private JSONObject resultTitles = new JSONObject();
    private boolean foreground, focused, closed;
    private boolean startupContactPreparationDeferred;
    private int effectGeneration;

    AndroidGameAudio(Context context, SharedPreferences preferences) {
        this.context = context;
        this.preferences = preferences;
        manager = context.getSystemService(AudioManager.class);
        music = new AndroidGameMusic(context);
        ambience = new AndroidJourneyAmbience(context);
        focus = new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                .setAudioAttributes(attributes(AudioAttributes.CONTENT_TYPE_MUSIC))
                .setAcceptsDelayedFocusGain(true).setOnAudioFocusChangeListener(this::focusChanged, clock).build();
        try (var source = context.getAssets().open(ROOT + "catalog.json")) {
            var bytes = new java.io.ByteArrayOutputStream();
            byte[] buffer = new byte[8192];
            for (int count; (count = source.read(buffer)) != -1;) bytes.write(buffer, 0, count);
            JSONObject catalog = new JSONObject(new String(bytes.toByteArray(), StandardCharsets.UTF_8));
            groups = catalog.getJSONObject("catalog");
            speech = catalog.getJSONObject("speech");
            JSONObject policy = catalog.optJSONObject("speechPolicy");
            if (policy != null) speechPolicy = policy;
            resultTitles = catalog.getJSONObject("resultTitles");
        } catch (IOException | JSONException failure) {
            Log.e(TAG, "Cannot read authored audio catalog", failure);
        }
        preferences.registerOnSharedPreferenceChangeListener(preferenceListener);
    }

    static AndroidGameAudio from(View view) {
        if (view.getContext() instanceof MainActivity activity) return activity.gameAudio();
        return null;
    }

    static void cue(View view, String name) {
        AndroidGameAudio audio = from(view);
        if (audio != null) audio.play(view, name);
    }

    static void modalEnter(View view) {
        cue(view, "modalWhoosh");
        cue(view, "exitModal");
    }

    static void modalExit(View view) {
        AndroidGameAudio audio = from(view);
        if (audio != null && view.getContext() instanceof MainActivity activity)
            audio.playPreparedModalWhoosh(activity.navigationAudioSurface());
    }

    static void modalClose(View view) {
        cue(view, "back");
        modalExit(view);
    }

    static void voice(View view, String scene) {
        AndroidGameAudio audio = from(view);
        if (audio != null) audio.speak(view, scene);
    }

    static void navigationVoice(View view, String scene) {
        if (view.getContext() instanceof MainActivity activity)
            activity.gameAudio().speak(activity.navigationAudioSurface(), scene);
    }

    static void worldVoice(View view, int world) {
        if (!(view.getContext() instanceof MainActivity activity)) return;
        AndroidGameAudio audio = activity.gameAudio();
        if (!audio.soundsEnabled()) return;
        int choice = audio.choose("world-" + world, world == 1 ? 5 : 4);
        JSONArray group = audio.groups.optJSONArray("worldSpeech-" + world + "-" + choice);
        JSONObject cue = group == null ? null : group.optJSONObject(0);
        if (cue == null) return;
        audio.startSpeech(activity.navigationAudioSurface(), cue.optString("source"),
                (float) cue.optDouble("gain", 1), cue.optDouble("delay"));
    }

    void historyEnter(View sheet, boolean combo, boolean gameplay) {
        playPreparedModalWhoosh(sheet);
        if (!gameplay) play(sheet, "exitModal");
        historyVoice(sheet, combo);
    }

    private void historyVoice(View sheet, boolean combo) {
        if (!soundsEnabled() || !(sheet.getContext() instanceof MainActivity activity)) return;
        String pool = combo ? "combo" : "high-score";
        JSONArray group = groups.optJSONArray(pool + "-0" + (1 + choose(pool, 3)));
        JSONObject cue = group == null ? null : group.optJSONObject(0);
        if (cue != null) startSpeech(activity.navigationAudioSurface(), cue.optString("source"),
                (float) cue.optDouble("gain"), cue.optDouble("delay"));
    }

    void resultTitle(View owner, boolean clean, CharSequence title) {
        JSONObject bank = resultTitles.optJSONObject(clean ? "clean" : "fail");
        JSONObject entries = bank == null ? null : bank.optJSONObject("sources");
        String source = entries == null ? "" : entries.optString(title.toString());
        if (!source.isEmpty()) admit(owner, owner, source, (float) bank.optDouble("gain"),
                1, clean ? .22 : .24, Double.NaN, 0, SPEECH);
    }

    void collectionVoice(View owner) {
        if (!soundsEnabled()) return;
        JSONArray group = groups.optJSONArray("collectionSpeech" + choose("collection-speech", 7));
        JSONObject cue = group == null ? null : group.optJSONObject(0);
        if (cue != null) startSpeech(navigationSurface(owner), cue.optString("source"), .86176193f, cue.optDouble("delay"));
    }

    static AudioAttributes attributes(int content) {
        return new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).setContentType(content).build();
    }

    private static final String EMULATOR_AUDIO_BOOST_FILE = "emulator-audio-boost";
    private static final float EMULATOR_AUDIO_GAIN = 2.5f;

    static float reviewOutputGain(Context context) {
        return BuildConfig.DEBUG && "ranchu".equals(android.os.Build.HARDWARE)
                && context.getFileStreamPath(EMULATOR_AUDIO_BOOST_FILE).isFile()
                ? EMULATOR_AUDIO_GAIN : 1f;
    }

    private static final class EmulatorReviewPlayer extends MediaPlayer {
        private final float gain;

        EmulatorReviewPlayer(float gain) { this.gain = gain; }

        @Override public void setVolume(float leftVolume, float rightVolume) {
            super.setVolume(Math.min(1, leftVolume * gain), Math.min(1, rightVolume * gain));
        }
    }

    static MediaPlayer open(Context context, String path, AudioAttributes attributes) throws IOException {
        float gain = reviewOutputGain(context);
        MediaPlayer player = gain > 1f ? new EmulatorReviewPlayer(gain) : new MediaPlayer();
        try (AssetFileDescriptor file = context.getAssets().openFd(path.startsWith("tutorial-speech/") ? path : ROOT + path)) {
            player.setAudioAttributes(attributes);
            player.setDataSource(file.getFileDescriptor(), file.getStartOffset(), file.getLength());
            return player;
        } catch (IOException | RuntimeException error) {
            player.release();
            throw error;
        }
    }

    void worldShipVisible(boolean visible) {
        ambience.shipVisible(visible);
    }

    void route(boolean gameplay, int world, boolean hub, boolean journey) {
        music.route(gameplay);
        ambience.route(gameplay, world, hub, journey);
    }

    void result(boolean showing, boolean arcade) {
        music.result(showing, arcade);
        ambience.result(showing);
    }

    void setForeground(boolean value) {
        if (closed || foreground == value) return;
        foreground = value;
        if (value) focused = manager.requestAudioFocus(focus) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED;
        else {
            focused = false;
            manager.abandonAudioFocusRequest(focus);
        }
        reconcileSettings();
    }

    private void focusChanged(int change) {
        if (!foreground || closed) return;
        if (change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK) {
            music.duck(true);
            ambience.duck(true);
            return;
        }
        focused = change == AudioManager.AUDIOFOCUS_GAIN;
        music.duck(false);
        ambience.duck(false);
        reconcileSettings();
    }

    private boolean soundsEnabled() {
        return !closed && foreground && focused && preferences.getBoolean("gameSoundsEnabled", true);
    }

    private void reconcileSettings() {
        music.audible(!closed && foreground && focused && preferences.getBoolean("musicEnabled", true),
                preferences.getBoolean("musicEnabled", true));
        ambience.audible(soundsEnabled());
        if (soundsEnabled()) {
            prepareContacts();
            prepareBeeContacts();
            prepareBoardEntryContacts();
        } else stopEffects();
    }

    void deferStartupContactPreparation() {
        startupContactPreparationDeferred = true;
    }

    void completeStartupContactPreparation() {
        if (!startupContactPreparationDeferred) return;
        startupContactPreparationDeferred = false;
        if (soundsEnabled()) prepareContacts(true);
    }

    private void prepareContacts() {
        prepareContacts(false);
    }

    private void prepareContacts(boolean afterStartup) {
        if (contactPool != null || startupContactPreparationDeferred) return;
        SoundPool pool = new SoundPool.Builder().setMaxStreams(MAX_CONTACT_STREAMS)
                .setAudioAttributes(EFFECTS).build();
        contactPool = pool;
        contactReviewGain = reviewOutputGain(context);
        pool.setOnLoadCompleteListener((loadedPool, sample, status) -> {
            if (loadedPool == contactPool && status == 0) readyContactSamples.add(sample);
        });
        long next = android.os.SystemClock.uptimeMillis();
        var sources = new java.util.LinkedHashSet<String>();
        for (String group : CONTACT_GROUPS) {
            JSONArray cues = groups.optJSONArray(group);
            if (cues == null) continue;
            for (int index = 0; index < cues.length(); index++) {
                JSONObject cue = cues.optJSONObject(index);
                if (cue != null) sources.add(cue.optString("source"));
            }
        }
        for (String source : sources) {
            if (afterStartup) {
                clock.postAtTime(() -> {
                    if (pool == contactPool && soundsEnabled()) loadContactSample(pool, source);
                }, pool, next);
                next += 35;
            } else {
                loadContactSample(pool, source);
            }
        }
    }

    private void loadContactSample(SoundPool pool, String source) {
        try (AssetFileDescriptor file = context.getAssets().openFd(ROOT + source)) {
            int sample = pool.load(file, 1);
            if (sample != 0) contactSamples.put(source, sample);
        } catch (IOException | RuntimeException failure) {
            Log.w(TAG, "Cannot preload contact cue: " + source, failure);
        }
    }

    private boolean playContactSample(View owner, String source, float gain) {
        Integer sample = contactSamples.get(source);
        if (contactPool == null || sample == null || !readyContactSamples.contains(sample)
                || !owner.isAttachedToWindow()) return false;
        float volume = Math.min(1, gain * contactReviewGain);
        long requested = android.os.SystemClock.uptimeMillis();
        int stream = contactPool.play(sample, volume, volume, 1, 0, 1);
        if (stream == 0) return false;
        // Keep every potentially active stream represented in the bounded ownership map.
        if (contactStreams.size() == MAX_CONTACT_STREAMS) {
            var oldest = contactStreams.keySet().iterator();
            contactPool.stop(oldest.next());
            oldest.remove();
        }
        contactStreams.put(stream, owner);
        traceStart(source, gain, 1, android.os.SystemClock.uptimeMillis() - requested);
        return true;
    }

    void selectBeeAudio(View board) {
        if (beeBoard != board) {
            releaseBeeAudio(beeBoard);
            beeBoard = board;
        }
        prepareBeeContacts();
    }

    private void prepareBeeContacts() {
        if (!soundsEnabled() || beeBoard == null || !beeBoard.isAttachedToWindow()) return;
        for (String group : BEE_GROUPS) {
            JSONArray cues = groups.optJSONArray(group);
            if (cues == null) continue;
            for (int index = 0; index < cues.length(); index++) {
                JSONObject cue = cues.optJSONObject(index);
                if (cue == null) continue;
                String source = cue.optString("source");
                if (("poof".equals(group) || source.startsWith(BEE_AUDIO)) && !preparedContacts.containsKey(source)) {
                    prepareContact(source, (float) cue.optDouble("gain", 1), beeBoard);
                }
            }
        }
    }

    void releaseBeeAudio(View board) {
        if (board == null || beeBoard != board) return;
        beeBoard = null;
        for (var entry : new ArrayList<>(preparedContacts.entrySet())) {
            if (entry.getValue().board == board) retireContact(entry.getKey(), entry.getValue());
        }
    }

    void prepareBoardEntry(View board) {
        releaseBoardEntry(boardEntryOwner);
        boardEntryOwner = board;
        prepareBoardEntryContacts();
    }

    private void prepareBoardEntryContacts() {
        if (!soundsEnabled() || boardEntryOwner == null || !boardEntryOwner.isAttachedToWindow()
                || !boardEntryContacts.isEmpty()) return;
        JSONArray cues = groups.optJSONArray("boardEnter");
        if (cues == null) return;
        for (int index = 0; index < cues.length(); index++) {
            JSONObject cue = cues.optJSONObject(index);
            if (cue != null) prepareContact(boardEntryContacts, cue.optString("source"),
                    (float) cue.optDouble("gain", 1), boardEntryOwner);
        }
    }

    void playBoardEntry(View board, double duration) {
        if (boardEntryOwner != board) return;
        boardEntryOwner = null;
        if (Log.isLoggable(TAG, Log.DEBUG)) Log.d(TAG, "Board entry animation started");
        for (var entry : new ArrayList<>(boardEntryContacts.entrySet())) {
            String source = entry.getKey();
            Contact contact = entry.getValue();
            if (!soundsEnabled() || !contact.ready || duration <= 0) {
                retireContact(boardEntryContacts, source, contact);
                continue;
            }
            if (!makeVoiceRoom()) {
                retireContact(boardEntryContacts, source, contact);
                continue;
            }
            boardEntryContacts.remove(source);
            MediaPlayer player = contact.player;
            voices.put(player, board);
            player.setOnErrorListener((failed, what, extra) -> {
                retire(player);
                return true;
            });
            player.setOnCompletionListener(this::retire);
            try {
                player.start();
                traceStart(source, contact.gain, 1, 0);
                limitVoice(player, contact.gain, duration, Math.min(.05, duration));
            } catch (IllegalStateException unavailable) {
                retire(player);
            }
        }
    }

    void releaseBoardEntry(View board) {
        if (board == null || board != boardEntryOwner) return;
        boardEntryOwner = null;
        for (var entry : new ArrayList<>(boardEntryContacts.entrySet())) {
            retireContact(boardEntryContacts, entry.getKey(), entry.getValue());
        }
    }

    void prepareWildContact(View board, String... contactGroups) {
        String selection = String.join("/", contactGroups);
        if (selection.equals(selectedWildGroup) && board == selectedWildBoard
                && (!selectedWildContacts.isEmpty() || !selectedWildRepeats.isEmpty())) return;
        releaseWildContact(null);
        if (!soundsEnabled() || contactGroups.length == 0 || !board.isAttachedToWindow()) return;
        selectedWildBoard = board;
        selectedWildGroup = selection;
        for (String group : contactGroups) {
            JSONArray list = groups.optJSONArray(group);
            if (list == null) continue;
            for (int i = 0; i < list.length(); i++) {
                JSONObject cue = list.optJSONObject(i);
                if (cue == null) continue;
                String source = cue.optString("source");
                if (source.isEmpty()) continue;
                float gain = (float) cue.optDouble("gain", 1);
                if (!selectedWildContacts.containsKey(source)) {
                    if (selectedWildContacts.size() < 8) prepareContact(selectedWildContacts, source, gain, board);
                } else if (selectedWildRepeats.size() < 4 && !selectedWildRepeats.containsKey(source)
                        && ("magnetPull".equals(group) || "bottleForce".equals(group) || "honeyForce".equals(group))) {
                    prepareContact(selectedWildRepeats, source, gain, board);
                }
            }
        }
    }

    private void releaseWildContact(Object owner) {
        if (owner != null && selectedWildBoard != owner) return;
        selectedWildBoard = null;
        selectedWildGroup = null;
        for (var entry : new ArrayList<>(selectedWildContacts.entrySet())) {
            retireContact(selectedWildContacts, entry.getKey(), entry.getValue());
        }
        for (var entry : new ArrayList<>(selectedWildRepeats.entrySet())) {
            retireContact(selectedWildRepeats, entry.getKey(), entry.getValue());
        }
    }

    void resetWildContact(View board) {
        releaseWildContact(board);
    }

    private Contact readyWildContact(View owner, String source) {
        Contact contact = selectedWildContacts.get(source);
        if (contact != null && contact.ready && contact.board == owner) return contact;
        Contact repeat = selectedWildRepeats.get(source);
        return repeat != null && repeat.ready && repeat.board == owner ? repeat : null;
    }

    private void prepareContact(String source, float gain, View board) {
        prepareContact(preparedContacts, source, gain, board);
    }

    void prepareTntBonusImpacts(View board, java.util.List<String> sequence, OrdinaryBoardSound barrelSound) {
        releaseTntBonusImpacts(null);
        if (!soundsEnabled() || !board.isAttachedToWindow()) return;
        for (int slot = 0; slot < sequence.size(); slot++) {
            JSONArray cues = groups.optJSONArray(sequence.get(slot));
            JSONObject cue = cues == null ? null : cues.optJSONObject(0);
            if (cue == null) continue;
            String source = cue.optString("source");
            float gain = (float) cue.optDouble("gain", 1);
            prepareContact(tntBonusContacts, source, gain, board);
            if (barrelSound != null && slot == sequence.size() - 1) {
                barrelSound.prepareBarrelRepeat(ROOT + source, source, gain);
            }
        }
    }

    private void releaseTntBonusImpacts(Object owner) {
        for (var entry : new ArrayList<>(tntBonusContacts.entrySet())) {
            if (owner == null || entry.getValue().board == owner) {
                retireContact(tntBonusContacts, entry.getKey(), entry.getValue());
            }
        }
    }

    private void prepareContact(Map<String, Contact> contacts, String source, float gain, View board) {
        try {
            MediaPlayer player = open(context, source, EFFECTS);
            Contact contact = new Contact(player, gain, board);
            contacts.put(source, contact);
            player.setOnErrorListener((failed, what, extra) -> {
                retireContact(contacts, source, contact);
                return true;
            });
            player.setOnPreparedListener(ready -> {
                if (contacts.get(source) != contact) return;
                ready.setVolume(gain, gain);
                contact.ready = true;
            });
            player.prepareAsync();
        } catch (IOException | RuntimeException failure) {
            Contact contact = contacts.get(source);
            if (contact != null) retireContact(contacts, source, contact);
        }
    }

    private void retireContact(String source, Contact contact) {
        retireContact(preparedContacts, source, contact);
    }

    private void retireContact(Map<String, Contact> contacts, String source, Contact contact) {
        if (contacts.remove(source, contact)) contact.player.release();
    }

    private void playPreparedModalWhoosh(View owner) {
        if (!soundsEnabled()) return;
        JSONArray bank = groups.optJSONArray("modalWhoosh");
        JSONObject cue = bank == null ? null : bank.optJSONObject(0);
        if (cue != null && playPreparedContact(owner, cue.optString("source"),
                (float) cue.optDouble("gain", 1))) return;
        play(owner, "modalWhoosh");
    }

    private boolean playPreparedContact(View owner, String source, float gain) {
        if (playContactSample(owner, source, gain)) return true;
        Contact contact = preparedContacts.get(source);
        if (contact == null) contact = tntBonusContacts.get(source);
        if (contact == null || !contact.ready || gain != contact.gain || !owner.isAttachedToWindow()
                || contact.board != null && contact.board != owner) return false;
        MediaPlayer player = contact.player;
        try {
            if (player.isPlaying()) return false;
            player.start();
            traceStart(source, contact.gain, 1, 0);
            return true;
        } catch (IllegalStateException notReady) {
            return false;
        }
    }

    int choose(String key, int count) {
        if (count < 2) return 0;
        Integer last = lastChoices.get(key);
        int next = ThreadLocalRandom.current().nextInt(last == null ? count : count - 1);
        if (last != null && next >= last) next++;
        lastChoices.put(key, next);
        return next;
    }

    void play(View owner, String group) {
        play(owner, group, null);
    }

    void play(View owner, String group, String excludedVoice) {
        play(owner, group, excludedVoice, 0);
    }

    void play(View owner, String group, String excludedVoicePrefix, double contactDelay) {
        play(owner, group, excludedVoicePrefix, contactDelay, Double.NaN, 1);
    }

    void prepareResultContacts(View owner, boolean clean, boolean nextRound, boolean animated) {
        if (nextRound) {
            prepareWildContact(owner, animated ? new String[]{"boardExit", "arcadeVictory"}
                    : new String[]{"arcadeVictory"});
        } else if (clean) {
            prepareWildContact(owner, animated
                    ? new String[]{"boardExit", "cleanSax", "cleanApplause", "cleanCount"}
                    : new String[]{"cleanSax"});
        } else {
            prepareWildContact(owner, animated ? new String[]{"boardExit", "failSax"}
                    : new String[]{"failSax"});
        }
    }

    void playBoardExit(View owner, double duration) {
        if (Log.isLoggable(TAG, Log.DEBUG)) Log.d(TAG, "Board exit animation started");
        play(owner, "boardExit", null, 0, duration, 1);
    }

    void playResultCounter(View owner, String group, double duration) {
        play(owner, group, null, 0, duration, 1.25f);
    }

    private void play(View owner, String group, String excludedVoicePrefix, double contactDelay,
                      double duration, float rateScale) {
        play(owner, group, excludedVoicePrefix, contactDelay, duration, rateScale, null);
    }

    private void play(View owner, String group, String excludedVoicePrefix, double contactDelay,
                      double duration, float rateScale, KantaFade kantaFade) {
        if (!soundsEnabled()) return;
        // NativeGameplayAudioOwner maps CTA activation to the navigation click pair.
        boolean activation = "cta".equals(group);
        JSONArray list = groups.optJSONArray(activation ? "tab" : group);
        if (list == null) return;
        boolean navigationContact = activation || "cardTap".equals(group) || "back".equals(group);
        Object tail = switch (group) {
            case "arcadeVictory" -> arcadeCelebration;
            case "newCardReveal" -> rewardReveal;
            default -> group.startsWith("roundWon") ? roundWon
                    : group.startsWith("arcadeIslandDog") || group.startsWith("arcadeThumbDog")
                    || group.startsWith("arcadeThumbSmile") ? arcadeCharacter : null;
        };
        if (tail == roundWon && tutorialScene != null) return;
        if (tail == roundWon) stopSpeech();
        if (tail != null) stopOwner(tail);
        // Victory admits from the prepared result view, then its tail token owns playback.
        View scope = navigationContact || tail != null && tail != arcadeCelebration ? navigationSurface(owner) : owner;
        Object token = tail == null ? scope : tail;
        for (int index = 0; index < list.length(); index++) {
            JSONObject cue = list.optJSONObject(index);
            if (cue == null || excludedVoicePrefix != null
                    && cue.optString("voice").startsWith(excludedVoicePrefix)) continue;
            String source = cue.optString("source");
            double delay = contactDelay + cue.optDouble("delay", 0);
            float gain = (float) cue.optDouble("gain", 1), rate = (float) cue.optDouble("rate", 1) * rateScale;
            double stopAfter = Double.isFinite(duration) ? duration : cue.optDouble("stopAfter");
            KantaFade capture = "kantaWalking".equals(group) || "kanta-merge6-bibis".equals(cue.optString("voice"))
                    ? kantaFade : null;
            if (capture == null && tail == null && delay == 0 && rate == 1 && !Double.isFinite(stopAfter)
                    && playPreparedContact(scope, source, gain)) continue;
            admit(scope, token, source, gain, rate, delay, stopAfter,
                    cue.optDouble("fadeOut", 0), EFFECTS, "cleanSax".equals(group) || "failSax".equals(group),
                    null, capture);
        }
    }

    void playCoconutLoop(View owner, Object token, String source, float gain, double activeSeconds) {
        admit(owner, token, source, gain, 1, 0, activeSeconds + .25, .25, EFFECTS,
                false, null, null, true);
    }

    void playBloobBallBarrelLayer(View owner, String group) {
        if (!soundsEnabled()) return;
        JSONArray list = groups.optJSONArray(group);
        if (list == null) return;
        for (int index = 0; index < list.length(); index++) {
            JSONObject cue = list.optJSONObject(index);
            if (cue == null) continue;
            String voice = cue.optString("voice");
            if ("barrel-merge6-tnt3".equals(voice)) continue;
            float gain = "regular-merge6-boom".equals(voice) ? .5f : (float) cue.optDouble("gain", 1) * .5f;
            admit(owner, owner, cue.optString("source"), gain, (float) cue.optDouble("rate", 1),
                    cue.optDouble("delay", 0), cue.optDouble("stopAfter"), cue.optDouble("fadeOut", 0), EFFECTS);
        }
    }

    void studioLogoClip(View owner, String path, float gain, float rate, double delay, double duration, double fade) {
        admit(owner, owner, path, gain, rate, delay, duration, fade, EFFECTS);
    }

    void clip(View owner, String path, float gain, double delay) {
        admit(owner, owner, path, gain, 1, delay, Double.NaN, 0, EFFECTS);
    }

    void studioIntro(View owner, String character) {
        speak(owner, "intro-" + character);
        String effect = switch (character) {
            case "lik-gitara" -> "guitar" + (choose("intro-guitar", 2) + 1);
            case "lik-laptop" -> "chair";
            case "lik-board" -> "kokcice";
            case "lik-slikanje" -> "camera";
            case "lik-cvijet" -> "watering";
            case "lik-speceraj" -> "paperbag";
            case "lik-game" -> "gamer";
            default -> null;
        };
        String root = "assets/sound/logo transitions/";
        if (effect != null) {
            float gain = character.equals("lik-game") ? .6f : character.equals("lik-gitara") ? .2973f : .42f;
            clip(owner, root + effect + ".wav", gain, 0);
        }
        if (character.equals("lik-game")) clip(owner, root + "gemer2.wav", .42f, 0);
        if (character.equals("lik-kauc")) {
            clip(owner, root + "sleepy2.wav", .336f, .5);
            clip(owner, root + "sleepy1.wav", .336f, 1.94);
        }
    }

    boolean canPlaySounds() { return soundsEnabled(); }

    void stageSpeech(View owner, int stars) {
        if (!soundsEnabled()) return;
        String scene = "journey-stage-open";
        JSONArray pool = speech.optJSONArray(scene);
        if (pool == null || pool.length() == 0) return;
        ArrayList<String> choices = new ArrayList<>();
        boolean favorHint = stars == 1 && ThreadLocalRandom.current().nextInt(10) < 6;
        for (int index = 0; index < pool.length(); index++) {
            String source = pool.optString(index);
            if (stars == 1 && favorHint != speechPolicyContains("stageHints", source)) continue;
            if (stars == 3 && speechPolicyContains("stageIncompleteOnly", source)) continue;
            choices.add(source);
        }
        if (choices.isEmpty()) return;
        String history = stars == 1 ? favorHint ? "-one-star-hint" : "-one-star-other"
                : stars == 3 ? "-filtered" : "";
        String source = choices.get(choose(scene + history, choices.size()));
        startSpeech(owner, source, speechGain(source, false), 0);
    }

    private boolean speechPolicyContains(String group, String source) {
        JSONArray entries = speechPolicy.optJSONArray(group);
        if (entries == null) return false;
        for (int index = 0; index < entries.length(); index++) {
            if (source.equals(entries.optString(index))) return true;
        }
        return false;
    }

    private float speechGain(String source, boolean dieDetail) {
        double base = speechPolicyContains("fullGain", source) ? 1
                : speechPolicyContains("boosted", source) ? .72 * Math.pow(10, .1) : .72;
        return (float) Math.min(1, base * (dieDetail ? speechPolicy.optDouble("detailScale", 1.1780944281) : 1));
    }

    private View navigationSurface(View owner) {
        return owner.getContext() instanceof MainActivity activity ? activity.navigationAudioSurface() : owner;
    }

    private SpeechLine selectSpeech(String scene) {
        JSONArray choices = speech.optJSONArray(scene);
        if (choices == null || choices.length() == 0) return null;
        String source = choices.optString(choose(scene, choices.length()));
        return new SpeechLine(source, speechGain(source, scene.startsWith("dice-detail")),
                scene.startsWith("intro-") ? 1 : 0);
    }

    void speak(View owner, String scene) {
        if (!soundsEnabled() || !owner.isAttachedToWindow() || tutorialScene != null) return;
        SpeechLine line = selectSpeech(scene);
        if (line == null) return;
        if (scene.startsWith("reward-")) {
            playRewardSpeech(navigationSurface(owner), line, scene.equals("reward-interim"));
            return;
        }
        // iOS explicitly retires intro and arena-paper previews at their local exit.
        boolean scoped = scene.startsWith("intro-") || scene.startsWith("arena-modal-");
        startSpeech(scoped ? owner : navigationSurface(owner), line.source(), line.gain(), line.delay());
    }

    private void startSpeech(View owner, String source, float gain, double delay) {
        if (tutorialScene != null) return;
        stopSpeech();
        stopOwner(roundWon);
        stopOwner(arcadeCharacter);
        speechOwner = owner;
        admit(owner, speechVoice, source, gain, 1, delay, Double.NaN, 0, SPEECH);
    }

    void tutorialVoice(View owner, String scene) {
        if (!soundsEnabled() || !owner.isAttachedToWindow() || scene.equals(tutorialScene)
                || tutorialQueue.size() >= 10) return;
        if (tutorialScene == null || TUTORIAL_BARK.equals(tutorialScene)) {
            stopSpeech();
            stopOwner(roundWon);
            stopOwner(arcadeCharacter);
        }
        tutorialQueue.add(scene);
        drainTutorial(navigationSurface(owner));
    }

    private void drainTutorial(View scope) {
        if (tutorialScene != null || tutorialQueue.isEmpty() || !soundsEnabled()) return;
        String scene = tutorialQueue.iterator().next();
        tutorialScene = scene;
        tutorialQueue.remove(scene);
        speechOwner = scope;
        admitWithOutcome(scope, speechVoice, "tutorial-speech/tutorial-" + scene + ".wav",
                .754f, 1, 0, Double.NaN, 0, SPEECH, false, ended -> {
                    tutorialScene = null;
                    if (ended && tutorialQueue.isEmpty() && scope.isAttachedToWindow()
                            && soundsEnabled()) playTutorialBark(scope, scene);
                    drainTutorial(scope);
                }, null, false);
    }

    private void playTutorialBark(View scope, String scene) {
        switch (scene) {
            case "objective", "special-bar", "delivery", "completion" -> {
                JSONArray cues = groups.optJSONArray("modalNala" + (3 + choose("nala-tutorial-bark", 2)));
                if (cues == null) return;
                JSONObject cue = cues.optJSONObject(0);
                if (cue == null) return;
                tutorialScene = TUTORIAL_BARK;
                speechOwner = scope;
                admit(scope, speechVoice, cue.optString("source"), (float) cue.optDouble("gain", .42),
                        (float) cue.optDouble("rate", 1), 0, Double.NaN, 0, SPEECH, false,
                        () -> tutorialScene = null);
            }
            default -> { }
        }
    }

    private void playRewardSpeech(View scope, SpeechLine line, boolean interim) {
        if (!interim && interimRewardSpeaking) {
            if (queuedRewardSpeech == null) queuedRewardSpeech = line;
            return;
        }
        stopOwner(rewardSpeech);
        queuedRewardSpeech = null;
        if (tutorialScene == null) stopSpeech();
        startRewardLine(scope, line, interim);
    }

    private void startRewardLine(View scope, SpeechLine line, boolean interim) {
        interimRewardSpeaking = interim;
        admit(scope, rewardSpeech, line.source(), line.gain(), 1, line.delay(), Double.NaN, 0, SPEECH,
                false, () -> {
                    interimRewardSpeaking = false;
                    SpeechLine next = queuedRewardSpeech;
                    queuedRewardSpeech = null;
                    if (next != null) startRewardLine(scope, next, false);
                });
    }

    void stopArcadeCelebration() {
        stopOwner(arcadeCelebration);
    }

    private void admit(View owner, Object token, String source, float gain, float rate, double delay,
                       double stopAfter, double fade, AudioAttributes attributes) {
        admit(owner, token, source, gain, rate, delay, stopAfter, fade, attributes, false);
    }

    private void admit(View owner, Object token, String source, float gain, float rate, double delay,
                       double stopAfter, double fade, AudioAttributes attributes, boolean resultSax) {
        admit(owner, token, source, gain, rate, delay, stopAfter, fade, attributes, resultSax, null);
    }

    private void admit(View owner, Object token, String source, float gain, float rate, double delay,
                       double stopAfter, double fade, AudioAttributes attributes, boolean resultSax, Runnable completion) {
        admit(owner, token, source, gain, rate, delay, stopAfter, fade, attributes, resultSax, completion, null);
    }

    private void admit(View owner, Object token, String source, float gain, float rate, double delay,
                       double stopAfter, double fade, AudioAttributes attributes, boolean resultSax,
                       Runnable completion, KantaFade capture) {
        admit(owner, token, source, gain, rate, delay, stopAfter, fade, attributes, resultSax,
                completion, capture, false);
    }

    private void admit(View owner, Object token, String source, float gain, float rate, double delay,
                       double stopAfter, double fade, AudioAttributes attributes, boolean resultSax,
                       Runnable completion, KantaFade capture, boolean looping) {
        admitWithOutcome(owner, token, source, gain, rate, delay, stopAfter, fade, attributes,
                resultSax, completion == null ? null : ended -> completion.run(), capture, looping);
    }

    private void admitWithOutcome(View owner, Object token, String source, float gain, float rate,
                                  double delay, double stopAfter, double fade, AudioAttributes attributes,
                                  boolean resultSax, java.util.function.Consumer<Boolean> completion,
                                  KantaFade capture, boolean looping) {
        if (!soundsEnabled() || source.isEmpty()) return;
        long scheduled = android.os.SystemClock.uptimeMillis() + Math.round(delay * 1000);
        // Prepare shortly before a scheduled contact and bound preparation as part of the voice count.
        Runnable prepareCue = () -> {
            if (!soundsEnabled() || !owner.isAttachedToWindow() || capture != null && capture.fraction == 1) return;
            StudioIntroView studio = owner instanceof StudioIntroView intro ? intro : null;
            if (studio == null && !makeVoiceRoom()) {
                if (completion != null) completion.accept(false);
                return;
            }
            Contact selected = readyWildContact(owner, source);
            boolean prewarmed = selected != null;
            java.util.function.Consumer<MediaPlayer> attach = player -> {
                if (prewarmed && !selectedWildContacts.remove(source, selected)) {
                    selectedWildRepeats.remove(source, selected);
                }
                voices.put(player, token);
                if (studio != null) studioVoices.put(player, studio);
                player.setOnErrorListener((failed, what, extra) -> {
                    Log.w(TAG, "Cue playback error " + what + "/" + extra + ": " + source);
                    finishPlayback(player, token, completion, false);
                    return true;
                });
                player.setOnCompletionListener(ended -> {
                    if (Log.isLoggable(TAG, Log.DEBUG)) Log.d(TAG, "Completed cue: " + source);
                    finishPlayback(player, token, completion, true);
                });
                Runnable startCue = () -> {
                    if (!voices.containsKey(player)) return;
                    long deadline = source.startsWith(BEE_AUDIO) ? 1000 : 350;
                    if (!soundsEnabled() || !owner.isAttachedToWindow()
                            || android.os.SystemClock.uptimeMillis() - scheduled > deadline
                            || capture != null && capture.fraction == 1) {
                        finishPlayback(player, token, completion, false);
                        return;
                    }
                    try {
                        float volume = capture == null ? gain : gain * (1 - capture.fraction);
                        player.setVolume(volume, volume);
                        if (rate != 1) player.setPlaybackParams(new PlaybackParams().setSpeed(rate).setPitch(rate));
                        if (looping) player.setLooping(true);
                        player.start();
                        if (capture != null) capture.captured.put(player, gain);
                        if (resultSax) {
                            Runnable release = music.beginResultSax();
                            if (release != null) resultSaxReleases.put(player, release);
                        }
                        traceStart(source, gain, rate, android.os.SystemClock.uptimeMillis() - scheduled);
                        if (Double.isFinite(stopAfter)) limitVoice(player, gain, stopAfter, fade);
                    } catch (RuntimeException failure) {
                        Log.w(TAG, "Unable to start authored cue: " + source, failure);
                        finishPlayback(player, token, completion, false);
                    }
                };
                if (prewarmed || studio != null) {
                    if (delay == 0 || android.os.SystemClock.uptimeMillis() >= scheduled) startCue.run();
                    else clock.postAtTime(startCue, player, scheduled);
                    return;
                }
                player.setOnPreparedListener(ready -> {
                    if (android.os.SystemClock.uptimeMillis() >= scheduled) startCue.run();
                    else clock.postAtTime(startCue, player, scheduled);
                });
                try { player.prepareAsync(); }
                catch (RuntimeException failure) {
                    Log.w(TAG, "Unable to prepare authored cue: " + source, failure);
                    finishPlayback(player, token, completion, false);
                }
            };
            if (prewarmed) {
                attach.accept(selected.player);
            } else if (studio != null) {
                int generation = studio.audioGeneration();
                int effects = effectGeneration;
                studio.prepareAudio(generation, () -> {
                    MediaPlayer loaded = prepareStudioCue(source, attributes);
                    // This delivery must run even after cancellation to release an
                    // already-opened player for a retired or suspended intro.
                    context.getMainExecutor().execute(() -> {
                        if (!soundsEnabled() || effectGeneration != effects || !studio.admitsAudio(generation)) {
                            if (loaded != null) studio.releaseAudio(loaded);
                        } else if (loaded != null && makeVoiceRoom()) {
                            attach.accept(loaded);
                        } else {
                            if (loaded != null) studio.releaseAudio(loaded);
                            if (completion != null) completion.accept(false);
                        }
                    });
                });
            } else {
                MediaPlayer loaded = openCue(source, attributes);
                if (loaded != null) attach.accept(loaded);
                else if (completion != null) completion.accept(false);
            }
        };
        if (delay == 0 && readyWildContact(owner, source) != null) {
            prepareCue.run();
        } else {
            int preparationLead = owner instanceof StudioIntroView ? 240 : 160;
            clock.postAtTime(prepareCue, token, Math.max(android.os.SystemClock.uptimeMillis(), scheduled - preparationLead));
        }
    }

    private MediaPlayer prepareStudioCue(String source, AudioAttributes attributes) {
        MediaPlayer player = openCue(source, attributes);
        if (player == null) return null;
        try {
            player.prepare();
            return player;
        } catch (IOException | RuntimeException failure) {
            Log.w(TAG, "Unable to prepare studio cue: " + source, failure);
            player.release();
            return null;
        }
    }

    private MediaPlayer openCue(String source, AudioAttributes attributes) {
        try {
            return open(context, source, attributes);
        } catch (IOException | RuntimeException failure) {
            Log.w(TAG, "Unavailable authored cue: " + source, failure);
            return null;
        }
    }

    private boolean makeVoiceRoom() {
        if (voices.size() < MAX_VOICES) return true;
        for (var entry : voices.entrySet()) {
            if (entry.getValue() instanceof View) {
                retire(entry.getKey());
                return true;
            }
        }
        return false;
    }

    private void finishPlayback(MediaPlayer player, Object token,
                                java.util.function.Consumer<Boolean> completion, boolean ended) {
        if (!voices.containsKey(player)) return;
        retire(player);
        if (token == speechVoice) speechOwner = null;
        if (completion != null) completion.accept(ended);
    }

    private void limitVoice(MediaPlayer player, float gain, double duration, double fade) {
        long started = android.os.SystemClock.uptimeMillis();
        int steps = fade > 0 ? 5 : 0;
        for (int step = 1; step <= steps; step++) {
            float layer = gain * (1 - step / 6f);
            clock.postAtTime(() -> {
                if (voices.containsKey(player)) player.setVolume(layer, layer);
            }, player, started + Math.round((Math.max(0, duration - fade) + fade * step / 6) * 1000));
        }
        clock.postAtTime(() -> retire(player), player, started + Math.round(duration * 1000));
    }

    private static void traceStart(String source, float gain, float rate, long lateness) {
        if (Log.isLoggable(TAG, Log.DEBUG)) {
            Log.d(TAG, "Started cue: " + source + " gain=" + gain + " rate=" + rate + " latenessMs=" + lateness);
        }
    }

    void stopOwner(Object owner) {
        releaseWildContact(owner);
        if (!tntBonusContacts.isEmpty()) releaseTntBonusImpacts(owner);
        if (owner == speechOwner) stopSpeech();
        if (owner == beeBoard) releaseBeeAudio(beeBoard);
        if (owner == boardEntryOwner) releaseBoardEntry(boardEntryOwner);
        clock.removeCallbacksAndMessages(owner);
        if (contactPool != null) {
            var streams = contactStreams.entrySet().iterator();
            while (streams.hasNext()) {
                var stream = streams.next();
                if (stream.getValue() == owner) {
                    contactPool.stop(stream.getKey());
                    streams.remove();
                }
            }
        }
        for (var entry : new ArrayList<>(voices.entrySet())) {
            if (entry.getValue() == owner) retire(entry.getKey());
        }
    }

    void stopSpeech() {
        tutorialScene = null;
        tutorialQueue.clear();
        speechOwner = null;
        stopOwner(speechVoice);
    }

    private void retire(MediaPlayer player) {
        if (voices.remove(player) == null) return;
        clock.removeCallbacksAndMessages(player);
        StudioIntroView studio = studioVoices.remove(player);
        if (studio != null) studio.releaseAudio(player);
        else player.release();
        Runnable release = resultSaxReleases.remove(player);
        if (release != null) release.run();
    }

    private void stopEffects() {
        effectGeneration++;
        releaseWildContact(null);
        releaseTntBonusImpacts(null);
        tutorialScene = null;
        tutorialQueue.clear();
        queuedRewardSpeech = null;
        interimRewardSpeaking = false;
        speechOwner = null;
        clock.removeCallbacksAndMessages(null);
        SoundPool retiredContacts = contactPool;
        contactPool = null;
        contactSamples.clear();
        readyContactSamples.clear();
        contactStreams.clear();
        if (retiredContacts != null) retiredContacts.release();
        for (MediaPlayer player : new ArrayList<>(voices.keySet())) retire(player);
        for (var entry : new ArrayList<>(preparedContacts.entrySet())) retireContact(entry.getKey(), entry.getValue());
        for (var entry : new ArrayList<>(boardEntryContacts.entrySet())) {
            retireContact(boardEntryContacts, entry.getKey(), entry.getValue());
        }
    }

    void close() {
        setForeground(false);
        closed = true;
        preferences.unregisterOnSharedPreferenceChangeListener(preferenceListener);
        music.close();
        ambience.close();
    }
}
