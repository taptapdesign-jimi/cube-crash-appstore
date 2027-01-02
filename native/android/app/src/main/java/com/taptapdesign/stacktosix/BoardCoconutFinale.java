package com.taptapdesign.stacktosix;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;

/** Palm pose sequence and analytic wall bounces from NativeCoconutFinaleMotion. */
final class BoardCoconutFinale {
    private static final String COCONUT = "assets/shop/coconut/coconut.png";
    // NativeBoardScene.coconutFinaleBodySize in units of one 128-unit board die.
    private static final double BODY_TO_BOARD_DIE = 166.4 / 128 * 371 / 640;
    private static final double[] STARTS = {.07, .16, .25, .34, .43, 2.16, 2.28, 2.40};
    static final List<String> ASSETS = assets();
    private record Flight(double x, double y, double vx, double vy, double size, double delay,
                          double topAge, double exitAge, double spin, double artworkWidth) {}
    private record Contact(double time, int body, boolean top, double spinKick) {}
    private final Flight[] flights = new Flight[16];
    private final List<Contact> contacts = new ArrayList<>();
    private final android.graphics.Rect palmSource = new android.graphics.Rect();
    private double firstFlight = Double.POSITIVE_INFINITY;
    private double lastFlight;
    private final double width, height;
    private final RectF ink = new RectF();
    final double duration;

    private static List<String> assets() {
        List<String> result = new ArrayList<>();
        for (int i = 1; i <= 8; i++) result.add("assets/shop/coconut/palm" + i + "@2x.png");
        result.add(COCONUT);
        return List.copyOf(result);
    }

    BoardCoconutFinale(double width, double height, double boardDieSide, Random random) {
        this.width = width;
        this.height = height;
        double end = 2.97;
        for (int i = 0; i < flights.length; i++) {
            double variation = .8 + random.nextDouble() * .4;
            double size = boardDieSide * BODY_TO_BOARD_DIE * variation;
            double radius = size * .75;
            double artworkWidth = size;
            double delay = .25 + i % 8 * .14 + random.nextDouble() * .035;
            double x = Math.min(width - radius, Math.max(radius, width / 2 + (random.nextDouble() - .5) * 110));
            double y = height / 2 + (random.nextDouble() - .5) * 70;
            double angle = i < 8 ? random.nextDouble() * Math.PI * 2
                    : -Math.PI * (.18 + i % 3 * .32 + (random.nextDouble() - .5) * .10);
            double speed = 550 + random.nextDouble() * 500;
            double vx = Math.cos(angle) * speed, vy = Math.sin(angle) * speed;
            // Keep the existing retirement padding independent of the visible image.
            double exitPadding = size * (i < 5 ? 640.0 / 371 : 1) * .85;
            double discriminant = vy * vy - 1800 * (y - radius);
            double topAge = vy < 0 && discriminant > 0 ? (-vy - Math.sqrt(discriminant)) / 900 : Double.POSITIVE_INFINITY;
            double reflected = -(vy + 900 * topAge);
            double age = Double.isFinite(topAge)
                    ? topAge + (-reflected + Math.sqrt(reflected * reflected + 1800 * (height + exitPadding - radius))) / 900
                    : (-vy + Math.sqrt(vy * vy + 1800 * (height + exitPadding - y))) / 900;
            if (Double.isFinite(topAge)) contacts.add(new Contact(delay + topAge, i, true,
                    (random.nextDouble() - .5) * 18));
            double spin = (random.nextDouble() < .5 ? -1 : 1) * (8 + speed / 60 + random.nextDouble() * 10);
            flights[i] = new Flight(x, y, vx, vy, size, delay, topAge, age, spin, artworkWidth);
            double span = Math.max(1, width - 2 * radius);
            if (vx != 0) {
                double crossing = vx > 0 ? span : 0;
                for (double hit = (crossing - (x - radius)) / vx; hit < age;
                        hit = (crossing - (x - radius)) / vx) {
                    if (hit > 0) contacts.add(new Contact(delay + hit, i, false, (random.nextDouble() - .5) * 18));
                    crossing += Math.copySign(span, vx);
                }
            }
            firstFlight = Math.min(firstFlight, delay);
            lastFlight = Math.max(lastFlight, delay + age);
            end = Math.max(end, delay + age + .3);
        }
        contacts.sort(java.util.Comparator.comparingDouble(Contact::time));
        duration = end;
    }

    void draw(Canvas canvas, Paint paint, Map<String, Bitmap> images, double time) {
        drawPalms(canvas, paint, images, time - .2, -1);
        Bitmap art = images.get(COCONUT);
        for (int body = 0; art != null && body < flights.length; body++) {
            Flight flight = flights[body];
            double age = time - flight.delay();
            if (age < 0 || age >= flight.exitAge()) continue;
            double radius = flight.size() * .75, span = Math.max(1, width - 2 * radius);
            double raw = flight.x() - radius + flight.vx() * age;
            double cycle = ((raw % (2 * span)) + 2 * span) % (2 * span);
            double x = radius + Math.min(cycle, 2 * span - cycle);
            double y = flight.y() + flight.vy() * age + 450 * age * age;
            if (age >= flight.topAge()) {
                double reflectedAge = age - flight.topAge();
                y = radius - (flight.vy() + 900 * flight.topAge()) * reflectedAge + 450 * reflectedAge * reflectedAge;
            }
            int saved = canvas.save();
            canvas.translate((float) x, (float) y);
            double angle = flight.spin() * age, latest = Double.NEGATIVE_INFINITY;
            boolean top = false;
            for (Contact contact : contacts) {
                if (contact.time() > time) break;
                if (contact.body() != body) continue;
                angle += (time - contact.time()) * contact.spinKick();
                latest = contact.time();
                top = contact.top();
            }
            double hitAge = time - latest;
            double wave = hitAge < .025 ? .5 * BoardCoreFinaleMotion.sine(hitAge / .025)
                    : hitAge < .075 ? .5 - .65 * BoardCoreFinaleMotion.sine((hitAge - .025) / .05)
                    : hitAge < .16 ? -.15 * (1 - BoardCoreFinaleMotion.sine((hitAge - .075) / .085)) : 0;
            float squash = (float) (top ? wave : -wave);
            canvas.scale(1 + squash, 1 - squash);
            canvas.rotate((float) angle);
            drawImage(canvas, paint, art, flight.artworkWidth(), 1);
            canvas.restoreToCount(saved);
        }
        drawPalms(canvas, paint, images, time, 1);
    }

    void sampleAudio(android.view.View board, Object token, double previous, double time) {
        AndroidGameAudio audio = AndroidGameAudio.from(board);
        if (audio == null) return;
        String folder = "assets/sound/Wild and special kockice/coconut/";
        if (previous < .07 && time >= .07) {
            audio.playCoconutLoop(board, token, folder + "coconut shards.wav", .51f, 2.9);
        }
        if (previous < firstFlight && time >= firstFlight) {
            double remaining = Math.max(.05, lastFlight - time);
            audio.playCoconutLoop(board, token, folder + "coconut1.wav", .30f, remaining);
            audio.playCoconutLoop(board, token, folder + "coconut2.wav", .30f, remaining);
        }
        for (Contact contact : contacts) {
            if (contact.time() > time) break;
            if (contact.time() > previous) audio.clip(board, "assets/sound/mini explozije/mini2.mp3", .15f, 0);
        }
    }

    void translateImpact(Canvas canvas, double time, double density) {
        double x = 0, y = 0;
        for (Contact contact : contacts) {
            double age = time - contact.time();
            if (age < 0) break;
            if (age >= .18) continue;
            double p = age / .18;
            double wave = Math.sin(p * Math.PI * 6) * (1 - p) * (1 - p) * 4.5;
            if (contact.top()) {
                x += wave * .25;
                y += wave;
            } else {
                Flight flight = flights[contact.body()];
                long wall = Math.round((flight.x() - flight.size() * .75
                        + flight.vx() * (contact.time() - flight.delay())) / Math.max(1, width - flight.size() * 1.5));
                x += wall % 2 == 0 ? wave : -wave;
                y += wave * .25;
            }
        }
        canvas.translate((float) (Math.max(-8, Math.min(8, x)) * density),
                (float) (Math.max(-8, Math.min(8, y)) * density));
    }

    private void drawPalms(Canvas canvas, Paint paint, Map<String, Bitmap> images, double time, int direction) {
        if (time < .07 || time >= 2.77) return;
        double damping = 1 - smooth((time - 2.10) / .67);
        double wave = Math.sin(time * Math.PI * 2 / .24) * damping;
        double breath = Math.sin(time * Math.PI * 2 / .41) * damping;
        double size = 1.5 * (direction < 0 ? 1.10 : 1)
                * (.75 + .25 * ForestDragMotion.backOut((float) ((time - .07) / .24), 2))
                * (1 - smooth((time - 2.40) / .37));
        int saved = canvas.save();
        canvas.translate((float) (width / 2 + 9 * wave * direction), (float) (height / 2 + 3 * breath));
        canvas.rotate((float) Math.toDegrees(direction * palmAngle(time)));
        canvas.scale((float) (1 + .09 * breath), (float) (1 - .09 * breath));
        canvas.translate((float) (Math.sin(time * Math.PI * 2 / .17) * 6 * damping * direction), 0);
        for (int i = 0; i < STARTS.length; i++) {
            double fadeIn = i == 0 ? 1 : smooth((time - STARTS[i]) / .08);
            double fadeOut = i == STARTS.length - 1 ? 1 : 1 - smooth((time - STARTS[i + 1]) / .08);
            Bitmap art = images.get(ASSETS.get(i));
            if (art != null && fadeIn * fadeOut > 0) {
                drawBentPalm(canvas, paint, art, size, fadeIn * fadeOut, time, damping);
            }
        }
        canvas.restoreToCount(saved);
    }

    private void drawBentPalm(Canvas canvas, Paint paint, Bitmap art, double scale, double alpha,
                              double time, double damping) {
        int pixelWidth = art.getWidth(), pixelHeight = art.getHeight();
        float halfWidth = (float) (pixelWidth * .25 * scale);
        float height = (float) (pixelHeight * .5 * scale);
        paint.setAlpha((int) Math.round(255 * alpha));
        for (int band = 0; band < 64; band++) {
            double row = band / 64.0;
            double end = Math.min(1, row + 1.0 / 64 + .004);
            float offset = (float) (Math.sin(time * Math.PI * 2 / .58 + band / 63.0 * 3.2)
                    * 6 * Math.sin(Math.PI * band / 63.0) * damping);
            palmSource.set(0, (int) (row * pixelHeight), pixelWidth, (int) Math.ceil(end * pixelHeight));
            ink.set(offset - halfWidth, (float) (row - .5) * height,
                    offset + halfWidth, (float) (end - .5) * height);
            canvas.drawBitmap(art, palmSource, ink, paint);
        }
        paint.setAlpha(255);
    }

    private void drawImage(Canvas canvas, Paint paint, Bitmap art, double width, double alpha) {
        if (width <= 0 || alpha <= 0) return;
        float halfW = (float) width / 2, halfH = halfW * art.getHeight() / art.getWidth();
        ink.set(-halfW, -halfH, halfW, halfH);
        paint.setAlpha((int) Math.round(255 * alpha));
        canvas.drawBitmap(art, null, ink, paint);
        paint.setAlpha(255);
    }

    private static double palmAngle(double time) {
        if (time < 2.16) return Math.PI / 4 * Math.sin(time * Math.PI * 2 / .72);
        double p = (time - 2.16) / .61;
        double initial = Math.PI / 4 * Math.sin(2.16 * Math.PI * 2 / .72);
        double velocity = Math.min(0, Math.PI / 4 * (2 * Math.PI / .72) * Math.cos(2.16 * Math.PI * 2 / .72));
        return (2 * p * p * p - 3 * p * p + 1) * initial + (p * p * p - 2 * p * p + p) * .61 * velocity
                + (-2 * p * p * p + 3 * p * p) * (-Math.PI / 2);
    }

    private static double smooth(double value) {
        double p = BoardCoreFinaleMotion.clamp(value);
        return p * p * (3 - 2 * p);
    }
}
