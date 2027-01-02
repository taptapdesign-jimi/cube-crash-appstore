package com.taptapdesign.stacktosix;

import android.content.Context;
import android.os.Build;
import android.os.SystemClock;
import android.os.VibrationAttributes;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.os.VibratorManager;
import android.view.HapticFeedbackConstants;
import android.view.View;

import java.util.ArrayDeque;
import java.util.EnumMap;

final class AndroidHaptics {
    enum Style {
        SELECTION(16, 105, HapticFeedbackConstants.CONTEXT_CLICK),
        LIGHT(19, 120, HapticFeedbackConstants.CLOCK_TICK),
        STACK(21, 130, HapticFeedbackConstants.CLOCK_TICK),
        MEDIUM(31, 160, HapticFeedbackConstants.CONFIRM),
        HEAVY(43, 195, HapticFeedbackConstants.LONG_PRESS),
        ERROR(76, 165, HapticFeedbackConstants.REJECT);

        final int durationMs;
        final int amplitude;
        final int platformEffect;

        Style(int durationMs, int amplitude, int platformEffect) {
            this.durationMs = durationMs;
            this.amplitude = amplitude;
            this.platformEffect = platformEffect;
        }
    }

    private AndroidHaptics() {}

    static void contact(View view) {
        play(view, Style.LIGHT, HapticFeedbackConstants.CONTEXT_CLICK, false, false);
    }

    static void merge(View view, boolean mergeSix) {
        // A committed ordinary stack has its own light contact, just as on iOS.
        emit(view, mergeSix ? Style.MEDIUM : Style.STACK);
    }

    static void emit(View view, Style style) {
        play(view, style, platformEffect(style), false, false);
    }

    static void impact(View view, Style style, boolean protectedImpact) {
        play(view, style, platformEffect(style), true, !protectedImpact);
    }

    private static int platformEffect(Style style) {
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.R
                && (style == Style.MEDIUM || style == Style.ERROR)
                ? HapticFeedbackConstants.LONG_PRESS : style.platformEffect;
    }

    private static void play(View view, Style style, int fallback, boolean timed, boolean governed) {
        Context context = view.getContext();
        if (!view.isAttachedToWindow() || !view.hasWindowFocus() || !view.isHapticFeedbackEnabled()
                || !context.getSharedPreferences("settings", Context.MODE_PRIVATE)
                        .getBoolean(ReleaseSettingsView.HAPTICS, true)) return;

        Governor governor = context instanceof MainActivity activity ? activity.hapticGovernor() : null;
        long now = SystemClock.uptimeMillis();
        boolean samsung = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                && "samsung".equalsIgnoreCase(Build.MANUFACTURER);
        if (governor != null) {
            if (timed && samsung && governor.wouldInterruptStronger(style, now)) return;
            if (governed && !governor.admit(style, now)) return;
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && samsung
                && playSamsungPulse(context, style)) {
            if (governor != null) governor.started(style, now);
            return;
        }
        view.performHapticFeedback(fallback);
    }

    @android.annotation.TargetApi(Build.VERSION_CODES.TIRAMISU)
    private static boolean playSamsungPulse(Context context, Style style) {
        VibratorManager manager = context.getSystemService(VibratorManager.class);
        if (manager == null) return false;

        Vibrator vibrator = manager.getDefaultVibrator();
        if (!vibrator.hasVibrator()) return false;

        int amplitude = vibrator.hasAmplitudeControl() ? style.amplitude : VibrationEffect.DEFAULT_AMPLITUDE;
        VibrationEffect pulse = style == Style.ERROR
                ? VibrationEffect.createWaveform(new long[]{18, 30, 28}, new int[]{amplitude, 0, amplitude}, -1)
                : VibrationEffect.createOneShot(style.durationMs, amplitude);
        vibrator.vibrate(pulse, VibrationAttributes.createForUsage(VibrationAttributes.USAGE_TOUCH));
        return true;
    }

    // Protected contacts bypass the same burst budget as the iOS runtime.
    static final class Governor {
        private final ArrayDeque<Long> impacts = new ArrayDeque<>();
        private final ArrayDeque<Long> lights = new ArrayDeque<>();
        private final EnumMap<Style, Long> lastByStyle = new EnumMap<>(Style.class);
        private long lastImpact = -10_000;
        private long activeUntil;
        private Style active;

        boolean admit(Style style, long now) {
            long previous = lastByStyle.getOrDefault(style, -10_000L);
            if (style == Style.SELECTION || style == Style.ERROR) {
                if (now - previous < (style == Style.SELECTION ? 180 : 260)) return false;
                lastByStyle.put(style, now);
                return true;
            }
            while (!impacts.isEmpty() && impacts.peekFirst() <= now - 10_000) impacts.removeFirst();
            while (!lights.isEmpty() && lights.peekFirst() <= now - 10_000) lights.removeFirst();

            int gap = switch (style) {
                case HEAVY -> 110;
                case LIGHT -> 180;
                default -> 140;
            };
            int sameStyleGap = switch (style) {
                case HEAVY -> 140;
                case LIGHT -> 220;
                default -> 180;
            };
            if (now - lastImpact < gap || now - previous < sameStyleGap
                    || impacts.size() >= 10 || (style == Style.LIGHT && lights.size() >= 6)) return false;
            int recent = 0;
            for (long contact : impacts) {
                if (contact > now - 2_000) recent++;
            }
            if (recent >= 5) return false;

            impacts.addLast(now);
            if (style == Style.LIGHT) lights.addLast(now);
            lastByStyle.put(style, now);
            lastImpact = now;
            return true;
        }

        boolean wouldInterruptStronger(Style style, long now) {
            return now < activeUntil && active != null && style.compareTo(active) < 0;
        }

        void started(Style style, long now) {
            active = style;
            activeUntil = now + style.durationMs;
        }

        void reset() {
            impacts.clear();
            lights.clear();
            lastByStyle.clear();
            lastImpact = -10_000;
            activeUntil = 0;
            active = null;
        }
    }
}
