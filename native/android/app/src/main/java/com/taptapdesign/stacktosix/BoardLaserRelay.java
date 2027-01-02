package com.taptapdesign.stacktosix;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import java.util.ArrayList;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONException;

/** Paints the captured Swift crossfire on the board's impact clock. */
final class BoardLaserRelay {
    private static final float ENTRY = 325;
    private static final float FLIGHT = 95;

    record Art(Bitmap[] gun, Bitmap leftBeam, Bitmap rightBeam) {
        boolean ready() {
            if (leftBeam == null || rightBeam == null) return false;
            for (Bitmap frame : gun) if (frame == null) return false;
            return true;
        }

        void prepareToDraw() {
            for (Bitmap frame : gun) frame.prepareToDraw();
            leftBeam.prepareToDraw();
            rightBeam.prepareToDraw();
        }
    }

    private record Pose(boolean left, float x, float y, float aim, float scale, float width,
                        float offscreen, float targetX, float targetY) {}

    private final Art art;
    private final List<Pose> poses = new ArrayList<>(4);
    private final Paint ink = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final RectF bounds = new RectF();
    private final float density;

    BoardLaserRelay(Art art, JSONArray layout, float density) throws JSONException {
        this.art = art;
        this.density = density;
        for (int i = 0; i < layout.length(); i++) {
            JSONArray p = layout.getJSONArray(i);
            poses.add(new Pose(p.getInt(0) == 1, (float) p.getDouble(1), (float) p.getDouble(2),
                    (float) p.getDouble(3), (float) p.getDouble(4), (float) p.getDouble(5),
                    (float) p.getDouble(6), (float) p.getDouble(7), (float) p.getDouble(8)));
        }
    }

    void paint(Canvas canvas, float elapsed, List<Float> impacts, int nextImpact) {
        int save = canvas.save();
        canvas.scale(density, density);
        for (int i = 0; i < Math.min(poses.size(), impacts.size() + 1); i++) {
            boolean hit = i < impacts.size();
            float contact = hit ? impacts.get(i) : nextImpact;
            float entry = i == 0 ? 20 : impacts.get(i - 1) + 146;
            if (elapsed < entry || elapsed >= contact + 583) continue;
            paintShot(canvas, poses.get(i), elapsed, entry, contact, hit);
        }
        canvas.restoreToCount(save);
    }

    private void paintShot(Canvas canvas, Pose pose, float elapsed, float entry, float contact, boolean hit) {
        float launch = contact - FLIGHT;
        float enter = ForestDragMotion.backOut((elapsed - entry) / ENTRY, 2.35f);
        float exit = ForestDragMotion.unit((elapsed - launch - 405) / 273);
        float falloff = exit * exit * exit;
        float scale = ForestDragMotion.mix(.65f, pose.scale(), enter);
        float x = pose.x() + pose.offscreen() * (1 - enter + falloff);
        float y = pose.y();
        float height = pose.width() * 183 / 200;
        ink.setAlpha(Math.round(255 * ForestDragMotion.unit(enter) * (1 - falloff)));
        if (!hit && elapsed >= launch) {
            paintBeam(canvas, pose, x, y, height, scale, (elapsed - launch) / FLIGHT);
        }
        int frame = gunFrame(elapsed - (launch - (entry == 20 ? ENTRY * .9f : 300)));
        int save = canvas.save();
        canvas.translate(x, y);
        canvas.rotate(pose.left() ? 45 : -8);
        canvas.scale(pose.left() ? -scale : scale, scale);
        canvas.rotate(pose.aim());
        bounds.set(-pose.width() / 2, -height / 2, pose.width() / 2, height / 2);
        canvas.drawBitmap(art.gun()[frame], null, bounds, ink);
        canvas.restoreToCount(save);
    }

    private static int gunFrame(float time) {
        if (time < 283.333f) return Math.max(0, Math.min(4, (int) (time / 60)));
        if (time < 360) return 5;
        return Math.max(0, 4 - (int) ((time - 360) / 60));
    }

    private void paintBeam(Canvas canvas, Pose pose, float centerX, float centerY,
                           float height, float scale, float progress) {
        double aim = Math.toRadians(pose.aim());
        double x = -.26 * pose.width() + .5;
        double y = -.18 * height + .5;
        double aimedX = x * Math.cos(aim) - y * Math.sin(aim);
        double aimedY = x * Math.sin(aim) + y * Math.cos(aim);
        double orientation = Math.toRadians(pose.left() ? 45 : -8);
        if (pose.left()) aimedX = -aimedX;
        float muzzleX = centerX + (float) (aimedX * Math.cos(orientation) - aimedY * Math.sin(orientation)) * scale;
        float muzzleY = centerY + (float) (aimedX * Math.sin(orientation) + aimedY * Math.cos(orientation)) * scale;
        float dx = pose.targetX() - muzzleX, dy = pose.targetY() - muzzleY;
        float rawX = pose.left() ? 280.5f : -294.5f, rawY = pose.left() ? 188.5f : -170;
        float relative = (float) (Math.hypot(dx, dy) / Math.hypot(rawX, rawY));
        float travel = .06f + .94f * ForestDragMotion.cubicOut(progress);
        float originX = pose.left() ? 60 : 360, originY = pose.left() ? 157 : 313;
        int save = canvas.save();
        canvas.translate(muzzleX, muzzleY);
        canvas.rotate((float) Math.toDegrees(Math.atan2(dy, dx)));
        canvas.scale(relative * travel, relative * 2.34f);
        canvas.rotate((float) -Math.toDegrees(Math.atan2(rawY, rawX)));
        bounds.set(-originX, -originY, (pose.left() ? 439 : 430) - originX, (pose.left() ? 495 : 496) - originY);
        canvas.drawBitmap(pose.left() ? art.leftBeam() : art.rightBeam(), null, bounds, ink);
        canvas.restoreToCount(save);
    }
}
