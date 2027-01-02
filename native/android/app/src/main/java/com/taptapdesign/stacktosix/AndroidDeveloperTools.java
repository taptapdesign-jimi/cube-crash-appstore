package com.taptapdesign.stacktosix;

import android.app.AlertDialog;
import android.app.Dialog;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ProgressBar;
import android.widget.Toast;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.FutureTask;
import java.util.function.Consumer;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Debug-only pickers and preview resources owned by the Settings activity. */
final class AndroidDeveloperTools {
    record MergePreview(Path directory, int board, String choice) {
        void dispose() { deletePreview(directory); }
    }

    private final MainActivity activity;
    private final String saveDirectory;
    private final Consumer<MergePreview> showMerge;
    private Dialog active;

    AndroidDeveloperTools(MainActivity activity, String saveDirectory, Consumer<MergePreview> showMerge) {
        this.activity = activity;
        this.saveDirectory = saveDirectory;
        this.showMerge = showMerge;
    }

    void pickCardVisibility(boolean show) {
        if (!BuildConfig.DEBUG || active != null) return;
        String[] stages = new String[30];
        String[] worlds = {"Forest", "Beach", "Area 55"};
        for (int i = 0; i < stages.length; i++) {
            stages[i] = String.format(java.util.Locale.ROOT, "%s %02d", worlds[i / 10], i % 10 + 1);
        }
        boolean[] selected = new boolean[stages.length];
        AlertDialog picker = new AlertDialog.Builder(activity)
                .setTitle(show ? R.string.dev_show : R.string.dev_hide)
                .setMultiChoiceItems(stages, selected, (dialog, index, checked) -> selected[index] = checked)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(android.R.string.ok, (dialog, which) -> {
                    JSONArray boards = new JSONArray();
                    for (int i = 0; i < selected.length; i++) if (selected[i]) boards.put(i + 1);
                    if (boards.length() == 0) return;
                    try {
                        request(show ? "show" : "hide", new JSONObject().put("boards", boards));
                    } catch (JSONException failure) { showError(); }
                }).create();
        presentPicker(picker);
    }

    void pickLastMerge() {
        if (!BuildConfig.DEBUG || active != null) return;
        try {
            JSONArray choices = request("lastMergeChoices", new JSONObject()).getJSONArray("choices");
            String[] labels = new String[choices.length()];
            String[] values = new String[choices.length()];
            for (int i = 0; i < choices.length(); i++) {
                JSONObject choice = choices.getJSONObject(i);
                labels[i] = choice.getString("label");
                values[i] = choice.getString("id");
            }
            int[] selection = {0};
            AlertDialog picker = new AlertDialog.Builder(activity)
                    .setTitle(R.string.dev_last_merge)
                    .setSingleChoiceItems(labels, 0, (dialog, index) -> selection[0] = index)
                    .setNegativeButton(android.R.string.cancel, null)
                    .setPositiveButton(android.R.string.ok, (dialog, which) -> {
                        MergePreview preview = seedMerge(values[selection[0]], 0);
                        if (preview != null) showMerge.accept(preview);
                    }).create();
            presentPicker(picker);
        } catch (JSONException failure) { showError(); }
    }

    MergePreview seedMerge(String choice, int board) {
        Path directory = null;
        try {
            directory = Files.createTempDirectory(activity.getCacheDir().toPath(), "last-merge-");
            JSONObject input = new JSONObject().put("choice", choice).put("previewDirectory", directory.toString())
                    .put("tablet", activity.getResources().getConfiguration().smallestScreenWidthDp >= 600);
            if (board != 0) input.put("board", board);
            return new MergePreview(directory, request("lastMerge", input).getInt("board"), choice);
        } catch (IOException | JSONException failure) {
            if (directory != null) deletePreview(directory);
            showError();
            return null;
        }
    }

    void previewNewCard() {
        if (!BuildConfig.DEBUG || active != null) return;
        try {
            JSONObject reward = request("reward", new JSONObject());
            String asset = reward.getString("art");
            String path = asset.startsWith("./") ? asset.substring(2) : asset;
            String name = reward.getString("name");
            int board = reward.getInt("board");
            int stars = reward.getInt("stars");
            RewardDialog dialog = new RewardDialog();
            FrameLayout content = new FrameLayout(activity);
            content.setBackgroundColor(0xfff4eee8);
            int size = Math.round(44 * activity.getResources().getDisplayMetrics().density);
            ProgressBar loading = new ProgressBar(activity);
            content.addView(loading, new FrameLayout.LayoutParams(size, size, Gravity.CENTER));
            Button close = new Button(activity);
            close.setText(R.string.dev_close_preview);
            close.setSoundEffectsEnabled(false);
            close.setOnClickListener(v -> {
                if (active != dialog || !dialog.isShowing()) return;
                AndroidGameAudio.modalClose(content);
                dialog.dismiss();
            });
            content.addView(close, new FrameLayout.LayoutParams(-2, -2, Gravity.TOP | Gravity.END));
            dialog.setContentView(content);
            FutureTask<Void> artwork = new FutureTask<>(() -> {
                Bitmap bitmap = decodeCard(path);
                if (bitmap == null && path.endsWith("@2x.png")) bitmap = decodeCard(path.replace("@2x.png", ".png"));
                Bitmap prepared = bitmap;
                if (prepared != null) prepared.prepareToDraw();
                JourneyMagicCard.Source interim = prepared == null ? null : JourneyMagicCard.prepare(activity);
                if (Thread.currentThread().isInterrupted()) return null;
                content.post(() -> {
                    if (active != dialog || !dialog.isShowing()) return;
                    if (prepared == null) {
                        dialog.dismiss();
                        showError();
                        return;
                    }
                    content.removeView(loading);
                    JourneyResultView preview = new JourneyResultView(activity, false, false, false, false,
                            board, 0, 0, 0, 0, stars, false, prepared, name, "", "",
                            dialog::dismiss, dialog::dismiss, dialog::dismiss, () -> true,
                            ignored -> {}, 0, 0, null, () -> false);
                    preview.setInterimArtwork(interim);
                    dialog.preview = preview;
                    content.addView(preview, 0, new FrameLayout.LayoutParams(-1, -1));
                    dialog.resumePreview();
                });
                return null;
            });
            active = dialog;
            dialog.setOnDismissListener(ignored -> {
                artwork.cancel(true);
                if (dialog.preview != null) dialog.preview.dispose();
                if (active == dialog) active = null;
                activity.refreshDialogAudioFocus();
            });
            dialog.show();
            new Thread(artwork, "developer-reward-artwork").start();
        } catch (JSONException failure) { showError(); }
    }

    void dispose() {
        if (active != null) active.dismiss();
    }

    private void presentPicker(AlertDialog picker) {
        active = picker;
        picker.setOnDismissListener(ignored -> {
            if (active == picker) active = null;
        });
        picker.show();
    }

    private JSONObject request(String operation, JSONObject input) throws JSONException {
        if (!BuildConfig.DEBUG) throw new JSONException("Developer commands are disabled");
        String response = NativeWorldLayout.developerCommand(saveDirectory, input.put("operation", operation).toString());
        if (response == null) throw new JSONException("Developer command failed: " + operation);
        return new JSONObject(response);
    }

    private Bitmap decodeCard(String path) {
        try (InputStream input = activity.getAssets().open(path)) {
            return BitmapFactory.decodeStream(input);
        } catch (IOException failure) { return null; }
    }

    private void showError() {
        Toast.makeText(activity, R.string.dev_action_failed, Toast.LENGTH_SHORT).show();
    }

    private static void deletePreview(Path directory) {
        try (var files = Files.list(directory)) {
            for (Path file : files.toArray(Path[]::new)) Files.deleteIfExists(file);
            Files.deleteIfExists(directory);
        } catch (IOException failure) {
            android.util.Log.w("StackToSixDEV", "Could not remove temporary merge profile", failure);
        }
    }

    boolean hasFocusedReward() {
        return active instanceof RewardDialog reward && reward.focused;
    }

    private final class RewardDialog extends Dialog {
        JourneyResultView preview;
        boolean focused;
        private boolean started;

        RewardDialog() {
            super(activity, android.R.style.Theme_Material_Light_NoActionBar_Fullscreen);
            android.view.Window window = getWindow();
            if (window != null) window.setBackgroundDrawableResource(R.color.app_paper_base);
        }

        void resumePreview() {
            if (preview == null || !focused || active != this) return;
            if (started) preview.setActive(true);
            else {
                started = true;
                preview.startDeveloperReward(this::dismiss);
            }
        }

        @Override public void onWindowFocusChanged(boolean focused) {
            super.onWindowFocusChanged(focused);
            this.focused = focused;
            activity.refreshDialogAudioFocus();
            if (focused) resumePreview();
            else if (preview != null) preview.setActive(false);
        }
    }
}
