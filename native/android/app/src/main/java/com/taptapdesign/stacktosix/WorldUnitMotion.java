package com.taptapdesign.stacktosix;

import android.animation.ValueAnimator;
import android.graphics.Rect;
import android.view.View;
import android.view.animation.LinearInterpolator;
import android.view.animation.PathInterpolator;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONObject;

/** Moves one release Unit across its globally sorted artwork planes. */
final class WorldUnitMotion {
    // NativeHUDTapMotion's six authored poses over the interim card's 400ms exit.
    private static final float[] CONTACT_PHASE = {0, 10f/58, 22f/58, 34f/58, 46f/58, 1};
    private static final float[] CONTACT_X = {1, 1.16f, 0.88f, 1.08f, 0.97f, 1};
    private static final float[] CONTACT_Y = {1, 0.82f, 1.14f, 0.92f, 1.03f, 1};
    private static final float[] CONTACT_OFFSET = {0, 3, -7, 1, -2, 0};
    private static final PathInterpolator CONTACT_EASE = new PathInterpolator(0.42f, 0, 0.58f, 1);
    final Rect frame;
    final Rect visualBounds;
    final String id;
    final double explicitDelay;
    final boolean interimCard;
    private final List<Layer> layers = new ArrayList<>();
    private Layer mainArt;
    private Layer cardArt;
    private View idleHit;
    private int cloudCount;
    private float entryScale = 1;
    private float entryShift;
    private float entryOpacity = 1;
    private float cardIdleY;
    private float cardLandingY;
    private float cardBaseRotation;
    private static final double STAR_BOUNCE_SECONDS = .4 / (.8 * .7 * .7 * .9);
    private final java.util.List<StarBounce> stars = new java.util.ArrayList<>();

    private static final class StarBounce {
        final View art;
        double start = -1;

        StarBounce(View art) { this.art = art; }

        void paint(double elapsed, float lift, float scale) {
            if (start < 0) schedule(elapsed, .2, 1.8);
            float phase = (float) ((elapsed - start) / STAR_BOUNCE_SECONDS);
            if (phase >= 1) {
                schedule(elapsed, 1.1, 4);
                phase = 0;
            }
            phase = Math.max(0, phase);
            art.setTranslationY(lift + ReleaseMotion.contactOffset(phase) * scale);
            art.setScaleX(ReleaseMotion.contactScaleX(phase, 1.3f));
            art.setScaleY(ReleaseMotion.contactScaleY(phase, 1.3f));
        }

        void reset() {
            if (start < 0) return;
            start = -1;
            art.setScaleX(1);
            art.setScaleY(1);
        }

        private void schedule(double elapsed, double minimum, double maximum) {
            start = elapsed + java.util.concurrent.ThreadLocalRandom.current().nextDouble(minimum, maximum);
        }
    }

    WorldUnitMotion(Rect frame, String id, double explicitDelay, boolean interimCard) {
        this.frame = frame;
        this.visualBounds = new Rect(frame);
        this.id = id;
        this.explicitDelay = explicitDelay;
        this.interimCard = interimCard;
    }

    private record Layer(View view, float centerX, float centerY, int height,
                         float opacity, boolean card, boolean cloud, int cloudIndex, BeamIdle beam) {}
    private record CloudPose(float scale, float x, float y, float alpha) {}

    /** Shared Swift map snapshot track, sampled by the existing visible Unit clock. */
    static final class BeamIdle {
        private final double[] times;
        private final float[] opacities;
        private final double duration, phase;
        private double start = -1;
        private float exitOpacity;

        private BeamIdle(double[] times, float[] opacities, double duration, double phase) {
            this.times = times;
            this.opacities = opacities;
            this.duration = duration;
            this.phase = phase;
        }

        static BeamIdle from(JSONObject value) {
            if (value == null) return null;
            JSONArray points = value.optJSONArray("points");
            double duration = value.optDouble("duration"), phase = value.optDouble("phase");
            if (points == null || points.length() < 2 || points.length() > 64
                    || !Double.isFinite(duration) || duration <= 0 || duration >= 120
                    || !Double.isFinite(phase) || phase < 0 || phase > duration) return null;
            double[] times = new double[points.length()];
            float[] opacities = new float[points.length()];
            for (int i = 0; i < times.length; i++) {
                JSONObject point = points.optJSONObject(i);
                if (point == null) return null;
                double time = point.optDouble("time"), opacity = point.optDouble("opacity");
                if (!Double.isFinite(time) || time < 0 || time > duration
                        || i > 0 && time <= times[i - 1]
                        || !Double.isFinite(opacity) || opacity < 0 || opacity > 1) return null;
                times[i] = time;
                opacities[i] = (float) opacity;
            }
            if (times[0] != 0 || times[times.length - 1] != duration) return null;
            return new BeamIdle(times, opacities, duration, phase);
        }

        float restOpacity() { return opacities[0]; }

        void paint(View view, double elapsed) {
            if (start < 0) start = elapsed;
            double local = (elapsed - start + phase) % duration;
            int segment = 0;
            while (segment < times.length - 2 && local >= times[segment + 1]) segment++;
            float progress = (float) ((local - times[segment]) / (times[segment + 1] - times[segment]));
            view.setAlpha(interpolate(opacities, segment, CONTACT_EASE.getInterpolation(progress)));
        }
    }


    void add(View view, int x, int y, int width, int height, String role) {
        add(view, x, y, width, height, role, null);
    }

    void add(View view, int x, int y, int width, int height, String role, BeamIdle beam) {
        Layer layer = new Layer(view, x + width / 2f, y + height / 2f, height,
                view.getAlpha(), role.equals("card"), role.equals("cloud"),
                role.equals("cloud") ? cloudCount++ : 0, beam);
        layers.add(layer);
        if (role.equals("earned-star")) stars.add(new StarBounce(view));
        visualBounds.union(x, y, x + width, y + height);
        if (role.equals("island")) {
            mainArt = layer;
        }
        if (layer.card()) {
            cardArt = layer;
            cardBaseRotation = view.getRotation();
        }
    }

    void setIdleHit(View button) {
        idleHit = button;
    }

    boolean cardIsVisible() {
        return cardArt != null && cardArt.view().getAlpha() > 0;
    }

    private static float wave(double elapsed, double speed, double phase, float amplitude) {
        double onset = Math.min(1, elapsed * speed / Math.PI);
        double envelope = onset * onset * onset * (onset * (onset * 6 - 15) + 10);
        return (float) (Math.sin(elapsed * speed + phase) * amplitude * envelope);
    }

    void paintIdle(int index, double elapsed, float scale, boolean starsActive) {
        double speed = 2 * Math.PI / (index <= 2 ? 3.15 : 3.15 + index % 3 * .28);
        double phase = index <= 2 ? 0 : index * .47;
        float y = wave(elapsed, speed, phase, (index == 0 ? -7 : 7) * scale);
        for (Layer layer : layers) {
            float cloudX = layer.cloud()
                    ? wave(elapsed, speed * .62, index * .47 + layer.cloudIndex(), 20 * scale) : 0;
            float lift = index == 0 && layer.cloud() ? wave(elapsed, speed, .47, 14 * scale) : y;
            layer.view().setTranslationX(cloudX);
            if (layer == cardArt) {
                cardIdleY = lift;
                lift += cardLandingY;
            }
            layer.view().setTranslationY(lift);
            if (layer.beam() != null) layer.beam().paint(layer.view(), elapsed);
        }
        if (idleHit != null) idleHit.setTranslationY(y);
        if (starsActive) {
            for (StarBounce star : stars) star.paint(elapsed, y, scale);
        } else {
            resetStars();
        }
    }

    void resetStars() {
        for (StarBounce star : stars) star.reset();
    }

    void resetIdle() {
        resetIdle(false, false);
    }

    void resetIdle(boolean keepCloudPose, boolean keepBeamPose) {
        resetStars();
        cardIdleY = 0;
        for (Layer layer : layers) {
            if (layer.beam() != null) {
                layer.beam().start = -1;
                if (!keepBeamPose) layer.view().setAlpha(layer.opacity());
            }
            if (keepCloudPose && layer.cloud()) continue;
            layer.view().setTranslationX(0);
            layer.view().setTranslationY(layer == cardArt ? cardLandingY : 0);
        }
        if (idleHit != null) idleHit.setTranslationY(0);
    }

    void paintCardLanding(JourneyStageCardMotion.Landing pose, float scale) {
        if (cardArt == null) return;
        cardLandingY = pose.y() * scale;
        View card = cardArt.view();
        card.setTranslationY(cardIdleY + cardLandingY);
        card.setScaleX(pose.scaleX());
        card.setScaleY(pose.scaleY());
        card.setRotation(cardBaseRotation + pose.tilt());
    }

    void resetCardLanding() {
        paintCardLanding(new JourneyStageCardMotion.Landing(1, 1, 0, 0), 1);
    }

    // JimiNativeWorldMotion.enterOffsets uses the complete list before viewport admission.
    static long[] enterDelays(List<WorldUnitMotion> units, boolean reduced) {
        double[] seconds = new double[units.size()];
        List<Integer> order = new ArrayList<>();
        for (int i = 1; i < units.size(); i++) {
            int hash = 0x811c9dc5;
            String id = units.get(i).id;
            for (int c = 0; c < id.length(); c++) {
                hash = (hash ^ id.charAt(c)) * 0x01000193;
            }
            seconds[i] = reduced ? Math.min(0.06, i * 0.006)
                    : 0.035 + Integer.toUnsignedLong(hash) / 4294967295.0 * 0.185;
            order.add(i);
        }
        order.sort(Comparator.comparingDouble(i -> seconds[i]));
        if (!reduced) {
            for (int rank = 1; rank < order.size(); rank++) {
                if (seconds[order.get(rank)] - seconds[order.get(rank - 1)] < 1 / 60.0) {
                    for (int j = 0; j < order.size(); j++) {
                        seconds[order.get(j)] = 0.035 + j * 0.185 / (order.size() - 1);
                    }
                    break;
                }
            }
        }
        long[] delays = new long[units.size()];
        for (int i = 0; i < units.size(); i++) {
            double explicit = units.get(i).explicitDelay;
            delays[i] = Math.round(1000 * (Double.isNaN(explicit) ? seconds[i] : explicit))
                    + (reduced ? 0 : 80);
        }
        return delays;
    }

    ValueAnimator animate(boolean enter, boolean reduced, boolean main, long delay, float density,
                          boolean interrupted) {
        int duration = enter ? (reduced ? 200 : 560) : (reduced ? 160 : main ? 671 : 480);
        if (!reduced) duration = Math.max(duration,
                (enter ? 560 : 480) + 100 + 14 * Math.max(0, cloudCount - 1));
        ValueAnimator track = ValueAnimator.ofFloat(0, duration);
        track.setInterpolator(new LinearInterpolator());
        track.setDuration(duration);
        track.setStartDelay(delay);
        CloudPose[] outgoingClouds = !enter && !reduced ? new CloudPose[cloudCount] : null;
        if (outgoingClouds != null) {
            for (Layer layer : layers) {
                if (!layer.cloud()) continue;
                View view = layer.view();
                outgoingClouds[layer.cloudIndex()] = new CloudPose(view.getScaleX(), view.getTranslationX(),
                        view.getTranslationY(), view.getAlpha());
            }
        }
        if (!enter && !interrupted) {
            for (Layer layer : layers) {
                if (layer.beam() != null) layer.beam().exitOpacity = layer.view().getAlpha();
            }
        }
        apply(0, enter, reduced, main, density, interrupted, outgoingClouds);
        track.addUpdateListener(animation ->
                apply((float) animation.getAnimatedValue(), enter, reduced, main, density, interrupted, outgoingClouds));
        return track;
    }

    private void apply(float ms, boolean enter, boolean reduced, boolean main, float density,
                       boolean interrupted, CloudPose[] outgoingClouds) {
        float t = Math.min(1, ms / (enter ? (reduced ? 200 : 560) : (reduced ? 160 : 480)));
        float eased = enter ? (reduced ? 1 - (1 - t) * (1 - t) : 1 - backIn(1 - t, 1.8f))
                : (reduced ? t * t : backIn(t, 1.25f));
        float hidden = enter ? 1 - eased : eased;
        float scale = 1 - (reduced ? 0.04f : 0.35f) * hidden;
        float shift = hidden * (reduced ? 8 : enter ? 30 : 28) * density;
        float opacity = Math.max(0, Math.min(1, 1 - hidden));
        if (enter) {
            entryScale = scale;
            entryShift = shift;
            entryOpacity = opacity;
        } else if (interrupted) {
            scale += (entryScale - 1) * (1 - eased);
            shift += entryShift * (1 - eased);
            opacity = entryOpacity * Math.min(1, opacity);
        }
        if (idleHit != null) {
            idleHit.setScaleX(scale);
            idleHit.setScaleY(scale);
            idleHit.setTranslationY(shift);
        }
        for (Layer layer : layers) {
            View view = layer.view();
            if (!reduced && layer.cloud()) {
                float phase = Math.max(0, Math.min(1,
                        (ms - 100 - 14 * layer.cloudIndex()) / (enter ? 560f : 480f)));
                float concealed = ReleaseMotion.cloudHidden(phase, enter);
                CloudPose start = enter ? null : outgoingClouds[layer.cloudIndex()];
                float origin = enter ? 1 : start.scale();
                float cloudScale = origin + (.65f - origin) * concealed;
                float y = enter ? 0 : start.y();
                view.setScaleX(cloudScale);
                view.setScaleY(cloudScale);
                view.setTranslationX(enter ? 0 : start.x() * (1 - concealed));
                view.setTranslationY(y + ((enter ? 30 : 28) * density - y) * concealed);
                view.setAlpha((enter ? layer.opacity() : start.alpha()) * Math.max(0, Math.min(1, 1 - concealed)));
                continue;
            }
            if (!enter && !reduced && main && (interrupted || layer == mainArt)) {
                // Largest island anticipates for 234ms, then collapses around its 54% anchor.
                float anticipation = Math.min(1, ms / 234f);
                anticipation = anticipation * anticipation * anticipation;
                float collapse = backIn(Math.max(0, Math.min(1, (ms - 234) / 436.8f)), 1.7f);
                float startScale = interrupted ? entryScale : 1;
                float sx = (startScale + (1.18f - startScale) * anticipation) * (1 - collapse);
                float sy = (startScale + (1.15f - startScale) * anticipation) * (1 - collapse);
                float dx = interrupted ? layer.centerX() - frame.exactCenterX() : 0;
                float dy = interrupted ? layer.centerY() - frame.exactCenterY() : 0;
                float anchor = (interrupted ? frame.height() : layer.height()) * 0.04f;
                // A changed exit pivot must produce the exact pre-interruption paint at t=0.
                float anchoredShift = anchor * (1 - sy);
                if (interrupted) {
                    anchoredShift += (entryShift - anchor * (1 - entryScale)) * (1 - anticipation);
                }
                view.setScaleX(sx);
                view.setScaleY(sy);
                view.setTranslationX(dx * (sx - 1));
                view.setTranslationY(dy * (sy - 1) + anchoredShift + 28 * density * collapse);
                view.setAlpha(layer.opacity() * (interrupted ? entryOpacity : 1));
                continue;
            }
            // The iOS main exit applies the gentle track around each cloud's own center.
            float dx = !enter && main && !interrupted ? 0 : layer.centerX() - frame.exactCenterX();
            float dy = !enter && main && !interrupted ? 0 : layer.centerY() - frame.exactCenterY();
            float nested = !enter && !reduced && layer.card()
                    ? 1 - backIn(Math.min(1, ms / 400), 1.7f) : 1;
            float sx = scale * nested;
            float sy = sx;
            float contactOffset = 0;
            if (!enter && !reduced && interimCard && layer.card()) {
                float phase = Math.min(1, ms / 400);
                int i = 0;
                while (i < CONTACT_PHASE.length - 2 && phase >= CONTACT_PHASE[i + 1]) {
                    i++;
                }
                float mix = CONTACT_EASE.getInterpolation(
                        (phase - CONTACT_PHASE[i]) / (CONTACT_PHASE[i + 1] - CONTACT_PHASE[i]));
                sx *= interpolate(CONTACT_X, i, mix);
                sy *= interpolate(CONTACT_Y, i, mix);
                contactOffset = scale * density * interpolate(CONTACT_OFFSET, i, mix);
            }
            view.setScaleX(sx);
            view.setScaleY(sy);
            view.setTranslationX(dx * (scale - 1));
            view.setTranslationY(dy * (scale - 1) + shift + contactOffset);
            float baseOpacity = !enter && !interrupted && layer.beam() != null
                    ? layer.beam().exitOpacity : layer.opacity();
            view.setAlpha(baseOpacity * opacity);
        }
    }

    private static float interpolate(float[] values, int index, float fraction) {
        return values[index] + fraction * (values[index + 1] - values[index]);
    }

    private static float backIn(float t, float tension) {
        return t * t * ((tension + 1) * t - tension);
    }
}
