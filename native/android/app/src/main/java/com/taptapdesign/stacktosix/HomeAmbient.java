package com.taptapdesign.stacktosix;

import android.animation.Animator;
import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;
import android.view.animation.LinearInterpolator;
import android.view.animation.PathInterpolator;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Canvas counterpart of NativeHomeBreeze. Home's existing idle clock advances the active flights. */
final class HomeAmbient {
    private static final int LEAF = 0, BALLOON = 1, DIE = 2;
    static final int REAR = 0, MIDDLE = 1, STAGE = 2, FRONT = 3;
    private static final int[][] DRAWABLES = {
        {R.drawable.home_ambient_leaf_1, R.drawable.home_ambient_leaf_2, R.drawable.home_ambient_leaf_3,
                R.drawable.home_ambient_leaf_4, R.drawable.home_ambient_leaf_5, R.drawable.home_ambient_leaf_6,
                R.drawable.home_ambient_flower_1, R.drawable.home_ambient_flower_2, R.drawable.home_ambient_flower_3},
        {R.drawable.home_ambient_balloon_yellow, R.drawable.home_ambient_balloon_orange,
                R.drawable.home_ambient_balloon_green, R.drawable.home_ambient_balloon_pink},
        {R.drawable.ordinary_tile}
    };
    private static final float[] TIMES = {0, .055f, .15f, .33f, .54f, .75f, 1};
    private static final float[] ALPHA_TIMES = {0, .025f, .40f, .86f, 1};
    private static final float[] ALPHA_VALUES = {0, .82f, .82f, .65f, 0};
    private static final int[][] PIP_MAP = {{4}, {0, 8}, {0, 4, 8}, {0, 2, 6, 8}, {0, 2, 4, 6, 8}, {0, 2, 3, 5, 6, 8}};
    private static final PathInterpolator ENTER = new PathInterpolator(.175f, .885f, .32f, 1.275f);
    private static final ColorMatrixColorFilter DIE_COLOR = new ColorMatrixColorFilter(new float[]{
        .2126f, .7152f, .0722f, 0, 37,
        .2126f, .7152f, .0722f, 0, -5,
        .2126f, .7152f, .0722f, 0, -60,
        0, 0, 0, 1, 0
    });

    private final Plane[] planes = new Plane[4];
    private final Bitmap[][] images = new Bitmap[3][];
    private final Flight[] slots = new Flight[3];
    private final List<Departure> departures = new ArrayList<>();
    private final Random random = new Random();
    private final float density;
    private final float[] originY = new float[3];
    private final Pose pose = new Pose(), before = new Pose(), after = new Pose();
    private boolean tablet, prepared;
    private float width, height, slide, balloonMaximum;
    private int selected, dieCycle;
    private long idleTime = -1;

    HomeAmbient(Context context) {
        density = context.getResources().getDisplayMetrics().density;
        for (int depth = 0; depth < planes.length; depth++) planes[depth] = new Plane(context, depth);
    }

    View plane(int depth) { return planes[depth]; }

    void geometry(int widthPx, int heightPx, boolean tablet, float leafY, float balloonY, float diceY,
                  float balloonHeroWidth) {
        if (widthPx <= 0 || heightPx <= 0) return;
        float w = widthPx / density, h = heightPx / density;
        boolean resized = w != width || h != height || this.tablet != tablet;
        width = w;
        height = h;
        this.tablet = tablet;
        originY[LEAF] = leafY / density;
        originY[BALLOON] = balloonY / density;
        originY[DIE] = diceY / density;
        balloonMaximum = Math.max(40, Math.min(180, balloonHeroWidth / density * .23f));
        if (resized && prepared) beginSelection();
    }

    void select(int page) {
        if (page == selected) return;
        if (prepared) drainFlights();
        selected = page;
        if (prepared) beginSelection();
    }

    void placeSlide(float position) {
        if (slide == position) return;
        slide = position;
        if (prepared) invalidatePlanes();
    }

    void startIdle() {
        prepare();
        for (Plane plane : planes) {
            plane.setScaleX(1);
            plane.setScaleY(1);
        }
        idleTime = -1;
    }

    void idle(long elapsed) {
        if (!prepared) prepare();
        if (!prepared) return;
        if (idleTime >= 0) advance(Math.max(0, elapsed - idleTime) / 1000f);
        idleTime = elapsed;
    }

    Animator route(boolean enter) {
        if (enter) prepare();
        int duration = enter ? 695 : 516;
        ValueAnimator track = ValueAnimator.ofFloat(0, duration);
        track.setInterpolator(new LinearInterpolator());
        track.setDuration(duration);
        if (enter) resetRouteScale(0, 0);
        float[] previous = {0};
        track.addUpdateListener(frame -> {
            float ms = (float) frame.getAnimatedValue();
            if (enter) {
                if (!prepared) prepare();
                if (prepared) advance((ms - previous[0]) / 1000f);
                float scale = ENTER.getInterpolation(clamp((ms - 45) / 650));
                resetRouteScale(scale, scale);
            } else if (ms < 180) {
                float t = ms / 180;
                resetRouteScale(1 + .18f * t * t * t, 1 + .15f * t * t * t);
            } else {
                float t = clamp((ms - 180) / 336);
                float rest = 1 - t * t * (2.7f * t - 1.7f);
                resetRouteScale(1.18f * rest, 1.15f * rest);
            }
            previous[0] = ms;
        });
        return track;
    }

    private void resetRouteScale(float x, float y) {
        for (Plane plane : planes) {
            plane.setScaleX(x);
            plane.setScaleY(y);
        }
    }

    void retire() {
        prepared = false;
        departures.clear();
        java.util.Arrays.fill(slots, null);
        java.util.Arrays.fill(images, null);
        dieCycle = 0;
        idleTime = -1;
    }

    private void prepare() {
        if (prepared || !ValueAnimator.areAnimatorsEnabled() || width <= 0 || height <= 0) return;
        for (int family = 0; family < images.length; family++) {
            images[family] = new Bitmap[DRAWABLES[family].length];
            BitmapFactory.Options decode = new BitmapFactory.Options();
            decode.inSampleSize = family == DIE ? 8 : family == BALLOON && balloonMaximum * density < 280 ? 2 : 1;
            for (int i = 0; i < images[family].length; i++) {
                images[family][i] = BitmapFactory.decodeResource(planes[0].getResources(), DRAWABLES[family][i], decode);
            }
        }
        prepared = true;
        beginSelection();
    }

    private void beginSelection() {
        java.util.Arrays.fill(slots, null);
        int count = selected == LEAF ? 3 : selected == BALLOON ? 2 : 1;
        for (int i = 0; i < count; i++) {
            Flight flight = new Flight(selected, i, 0);
            if (i == 0 && selected != DIE) {
                // Native retries only the first entry candidate until its first paint is on-screen.
                for (int retry = 0; retry < 8; retry++) {
                    if ((selected != LEAF || flight.y <= 0 || retry == 7) && flight.seekVisibleStart()) break;
                    if (retry < 7) flight = new Flight(selected, i, 0);
                }
            } else if (i > 0) {
                flight.age = selected == LEAF ? -((i - 1) * .55f + between(.45f, .75f)) : -between(1.2f, 1.8f);
            }
            slots[i] = flight;
        }
        admitExtraDie();
        invalidatePlanes();
    }

    private void admitExtraDie() {
        if (selected != DIE) return;
        int cycle = dieCycle;
        dieCycle = (dieCycle + 1) % 5;
        if (cycle == 0 && slots[1] == null) slots[1] = new Flight(DIE, 1, -slots[0].duration * .35f - .36f);
    }

    private void advance(float delta) {
        if (delta <= 0) return;
        for (int i = 0; i < slots.length; i++) {
            Flight flight = slots[i];
            if (flight == null) continue;
            flight.age += delta;
            if (flight.age < flight.duration) continue;
            slots[i] = i == 0 || selected != DIE ? new Flight(selected, i, 0) : null;
            if (i == 0) admitExtraDie();
        }
        for (int index = departures.size() - 1; index >= 0; index--) {
            Departure departure = departures.get(index);
            departure.age += delta;
            if (departure.age >= departure.duration) departures.remove(index);
        }
        invalidatePlanes();
    }

    private void drainFlights() {
        for (Flight flight : slots) {
            if (flight == null || flight.age < 0) continue;
            flight.sample(flight.age, pose);
            if (pose.alpha <= .01f) continue;
            if (departures.size() == 12) departures.remove(0);
            departures.add(new Departure(flight, pose));
        }
    }

    private void invalidatePlanes() {
        for (Plane plane : planes) plane.invalidate();
    }

    private float between(float min, float max) { return min + random.nextFloat() * (max - min); }
    private static float clamp(float value) { return Math.min(1, Math.max(0, value)); }
    private static float sin(double radians) { return (float) Math.sin(radians); }
    private static float cos(double radians) { return (float) Math.cos(radians); }

    private final class Flight {
        final int family, depth, resource, value;
        final float side, duration, spin, phase, x, y;
        final float leafLifetime, flutter, vx, vy, gravity;
        final float[] xControl, yControl;
        final boolean solidBalloon;
        float age;

        Flight(int family, int index, float age) {
            this.family = family;
            this.age = age;
            boolean stageBorn = family == BALLOON && random.nextFloat() < .4f;
            boolean foreground = family == LEAF && index == 2 && random.nextFloat() < .4f
                    || family == BALLOON && !stageBorn && random.nextBoolean();
            boolean rear = family == LEAF ? !foreground && random.nextBoolean() : family == DIE && index == 0;
            depth = stageBorn || family == DIE && random.nextFloat() < .10f ? STAGE : foreground ? FRONT : rear ? REAR : MIDDLE;
            solidBalloon = stageBorn || foreground;
            boolean left = family == BALLOON ? index == 1 : random.nextBoolean();
            int direction = left ? -1 : 1;
            value = 1 + random.nextInt(6);
            float nominalDuration;
            if (family == LEAF) {
                resource = index == 2 ? 6 + random.nextInt(3) : random.nextInt(6);
                side = between(20, 60) * (tablet ? 1 : .5f) * (index == 2 ? between(1, 1.5f) : 1);
                nominalDuration = between(2.4f, 3.6f) / 1.6f;
                phase = (float) Math.toRadians(random.nextInt(4) * 90 + between(18, 72));
                spin = between(260, 500) * (random.nextBoolean() ? 1 : -1);
            } else if (family == BALLOON) {
                int candidate = random.nextInt(4);
                for (int attempt = 0; attempt < 4; attempt++) {
                    if (!balloonColorInFlight(candidate)) break;
                    candidate = (candidate + 1) % 4;
                }
                resource = candidate;
                side = balloonMaximum * (solidBalloon ? 1 : between(.40f, .95f));
                nominalDuration = between(6, 9);
                phase = between(0, 2 * (float) Math.PI);
                spin = -direction * .12f;
            } else {
                resource = 0;
                side = between(20, tablet ? 60 : 30);
                nominalDuration = between(2.6f, 3.8f);
                phase = between(0, 2 * (float) Math.PI);
                spin = (float) Math.toRadians(-direction * between(180, 460));
            }
            boolean fromSky = family == LEAF && random.nextFloat() >= .33f;
            if (family == BALLOON && !stageBorn || fromSky) {
                x = side / 2 + random.nextFloat() * Math.max(0, width - side);
                y = fromSky ? -side - 12 : height + side + 20;
            } else {
                x = width / 2 + (family == LEAF ? between(-.08f, .08f) * width : between(-8, 8));
                y = originY[family] + (family == LEAF ? 0 : between(-6, 6));
            }
            if (family == LEAF) {
                float rise = y >= 0 ? nominalDuration * between(.22f, .52f) : 0;
                leafLifetime = rise + (nominalDuration - rise) / .80f;
                duration = leafLifetime / .70f;
                float angle = between(0, 2 * (float) Math.PI);
                float scatter = width * between(.476f, 1.190f);
                vx = cos(angle) * scatter / leafLifetime;
                vy = sin(angle) * scatter / leafLifetime - between(90, 126);
                gravity = Math.max(320, 2 * (Math.max(120, height - y + 110) - vy * leafLifetime)
                        / (leafLifetime * leafLifetime));
                flutter = between(0, 2 * (float) Math.PI);
                xControl = yControl = null;
            } else {
                leafLifetime = flutter = 0;
                duration = nominalDuration;
                if (family == DIE) {
                    vx = direction * width * between(.30f, .85f) / duration;
                    vy = -(380 + y * .45f + sin(phase) * 110);
                    gravity = 2 * (height + side - y - vy * duration) / (duration * duration);
                    xControl = yControl = null;
                } else {
                    vx = vy = gravity = 0;
                    float spread = direction * width * between(.24f, .37f);
                    xControl = new float[]{0, spread * .48f, spread, spread * between(.35f, .70f),
                            -spread * between(.45f, .80f), spread * 1.15f, direction * width * .80f};
                    float travel = y + side;
                    yControl = new float[]{0, -travel * .15f, -travel * .32f, -travel * .45f,
                            -travel * .62f, -travel * .78f, -travel};
                }
            }
        }

        boolean seekVisibleStart() {
            float top = family == LEAF ? height * .10f : side * .25f;
            float bottom = family == LEAF ? height * .40f : height - side * .25f;
            for (int i = 4; i <= 65; i++) {
                float candidate = duration * i / 100f;
                sample(candidate, pose);
                if (pose.alpha >= .25f && pose.x >= side * .25f && pose.x <= width - side * .25f
                        && pose.y >= top && pose.y <= bottom) {
                    age = candidate;
                    return true;
                }
            }
            return false;
        }

        void sample(float seconds, Pose out) {
            float p = clamp(seconds / duration);
            out.scaleX = out.scaleY = 1;
            out.skew = 0;
            if (family == LEAF) {
                float t = leafLifetime * p;
                out.x = x + vx * t - sin(flutter) * 18 + sin(t * 8.5f + flutter) * (18 + 28 * p);
                out.y = y + vy * t + gravity * t * t / 2 - cos(flutter) * 14
                        + cos(t * 10.5f + flutter) * (14 + 19 * p);
                out.angle = (float) Math.toDegrees(phase) + spin * t + (sin(t * 11 + flutter) - sin(flutter)) * 16;
                float flutterScale = sin(t * 12 + flutter);
                out.scaleX = .96f + flutterScale * .07f;
                out.scaleY = 1.01f - flutterScale * .06f;
                out.skew = (float) Math.tan(Math.toRadians(sin(t * 13 + flutter) * 9));
                out.alpha = .82f * clamp(t / .07f) * clamp((1 - p) / .28f);
            } else if (family == DIE) {
                out.x = x + vx * seconds;
                out.y = y + vy * seconds + gravity * seconds * seconds / 2;
                out.angle = (float) Math.toDegrees(spin * p);
                out.alpha = linear(p, ALPHA_TIMES, ALPHA_VALUES);
            } else {
                int index = segment(p, TIMES);
                out.x = x + spline(p, index, xControl);
                out.y = y + spline(p, index, yControl);
                out.angle = (float) Math.toDegrees(spin * p + sin(p * 8 * Math.PI + phase) * .12f);
                if (!solidBalloon) out.scaleX = out.scaleY = .94f + .06f * (.5f + .5f * sin(p * 6 * Math.PI + phase));
                out.alpha = linear(p, ALPHA_TIMES, ALPHA_VALUES);
            }
        }
    }

    private boolean balloonColorInFlight(int resource) {
        for (Flight flight : slots) {
            if (flight != null && flight.family == BALLOON && flight.resource == resource) return true;
        }
        return false;
    }

    private static int segment(float p, float[] times) {
        int i = 0;
        while (i < times.length - 2 && p > times[i + 1]) i++;
        return i;
    }

    private static float linear(float p, float[] times, float[] values) {
        int i = segment(p, times);
        float t = (p - times[i]) / (times[i + 1] - times[i]);
        return values[i] + (values[i + 1] - values[i]) * t;
    }

    private static float spline(float p, int i, float[] values) {
        float interval = TIMES[i + 1] - TIMES[i];
        float t = (p - TIMES[i]) / interval;
        float t2 = t * t, t3 = t2 * t;
        return values[i] * (2 * t3 - 3 * t2 + 1) + tangent(i, values) * interval * (t3 - 2 * t2 + t)
                + values[i + 1] * (-2 * t3 + 3 * t2) + tangent(i + 1, values) * interval * (t3 - t2);
    }

    private static float tangent(int i, float[] values) {
        if (i == 0) return 0;
        int hi = Math.min(6, i + 1);
        return (values[hi] - values[i - 1]) / (TIMES[hi] - TIMES[i - 1]);
    }

    private static final class Pose {
        float x, y, angle, scaleX, scaleY, skew, alpha;

        void copy(Pose p) {
            x = p.x;
            y = p.y;
            angle = p.angle;
            scaleX = p.scaleX;
            scaleY = p.scaleY;
            skew = p.skew;
            alpha = p.alpha;
        }
    }

    private final class Departure {
        final Flight flight;
        final Pose start = new Pose();
        final float velocityX, velocityY, gravity, duration, angularVelocity;
        float age;

        Departure(Flight flight, Pose current) {
            this.flight = flight;
            start.copy(current);
            if (flight.family == BALLOON) {
                duration = flight.duration - flight.age;
                velocityX = velocityY = gravity = angularVelocity = 0;
                return;
            }
            float lo = Math.max(0, flight.age - .001f);
            float hi = Math.min(flight.duration, flight.age + .001f);
            flight.sample(lo, before);
            flight.sample(hi, after);
            velocityX = Math.max(-300, Math.min(300, .35f * (after.x - before.x) / Math.max(.001f, hi - lo)))
                    + between(-140, 140);
            float variation = random.nextFloat();
            velocityY = 90 + variation * 110;
            gravity = Math.max(1800, height * 2.8f) * (.85f + variation * .40f);
            float distance = Math.max(20, height + flight.side * 2 - start.y);
            duration = Math.min(1.3f, Math.max(.2f,
                    ((float) Math.sqrt(velocityY * velocityY + 2 * gravity * distance) - velocityY) / gravity));
            angularVelocity = flight.family == DIE
                    ? (float) Math.toDegrees(Math.signum(flight.spin) * Math.min(3, Math.max(0,
                    Math.toRadians(460) - Math.abs(flight.spin * flight.age / flight.duration)))) / duration
                    : (float) Math.toDegrees(between(-5, 5)) / duration;
        }

        void sample(Pose out) {
            if (flight.family == BALLOON) {
                flight.sample(flight.age + age, out);
                return;
            }
            out.copy(start);
            out.x += velocityX * age;
            out.y += velocityY * age + gravity * age * age / 2;
            out.angle += angularVelocity * age;
            out.alpha *= clamp((1 - age / duration) * 4);
        }
    }

    private final class Plane extends View {
        private final int depth;
        private final RectF target = new RectF();
        private final Paint ink = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);

        Plane(Context context, int depth) {
            super(context);
            this.depth = depth;
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        }

        @Override protected void onSizeChanged(int width, int height, int oldWidth, int oldHeight) {
            setPivotY(height * .54f);
        }

        @Override protected void onDraw(Canvas canvas) {
            if (!prepared || !ValueAnimator.areAnimatorsEnabled()) return;
            int saved = canvas.save();
            canvas.scale(density, density);
            for (int i = 0; i < departures.size(); i++) {
                Departure departure = departures.get(i);
                if (departure.flight.depth != depth) continue;
                departure.sample(pose);
                paint(canvas, departure.flight, pose);
            }
            for (Flight flight : slots) {
                if (flight == null || flight.depth != depth || flight.age < 0) continue;
                flight.sample(flight.age, pose);
                paint(canvas, flight, pose);
            }
            canvas.restoreToCount(saved);
        }

        private void paint(Canvas canvas, Flight flight, Pose pose) {
            if (pose.alpha <= .01f) return;
            Bitmap bitmap = images[flight.family][flight.resource];
            if (bitmap == null) return;
            float side = flight.side * (flight.family == LEAF ? 1.5f : 1);
            float divisor = Math.max(bitmap.getWidth(), bitmap.getHeight());
            float halfWidth = side * bitmap.getWidth() / divisor / 2;
            float halfHeight = side * bitmap.getHeight() / divisor / 2;
            float slideX = (flight.family - slide) * width;
            int saved = canvas.save();
            if (flight.family != BALLOON) canvas.clipRect(slideX, 0, slideX + width, height);
            canvas.translate(slideX + pose.x, pose.y);
            canvas.rotate(pose.angle);
            canvas.skew(pose.skew, 0);
            canvas.scale(pose.scaleX, pose.scaleY);
            target.set(-halfWidth, -halfHeight, halfWidth, halfHeight);
            int alpha = Math.round(pose.alpha * 255);
            ink.setColor(0xffffffff);
            ink.setAlpha(alpha);
            ink.setColorFilter(flight.family == DIE ? DIE_COLOR : null);
            canvas.drawBitmap(bitmap, null, target, ink);
            if (flight.family == DIE) {
                float unit = side / 64;
                ink.setColorFilter(null);
                ink.setColor(0xffd97c3d);
                ink.setAlpha(alpha);
                for (int pip : PIP_MAP[flight.value - 1]) {
                    float x = (pip % 3 - 1) * 15 * unit, y = (pip / 3 - 1) * 15 * unit;
                    canvas.drawRoundRect(x - 3.75f * unit, y - 3.75f * unit, x + 3.75f * unit,
                            y + 3.75f * unit, unit * 2.2f, unit * 2.2f, ink);
                }
            }
            canvas.restoreToCount(saved);
        }
    }
}
