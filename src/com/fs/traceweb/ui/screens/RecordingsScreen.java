package com.fs.traceweb.ui.screens;

import android.app.Activity;
import android.app.AlertDialog;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import com.fs.traceweb.app.AppContainer;
import com.fs.traceweb.har.HarRecorder;
import com.fs.traceweb.storage.StorageManager;
import com.fs.traceweb.ui.components.UiComponents;

import java.io.File;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class RecordingsScreen {
    public interface Callbacks {
        void onStateChanged();
        void shareFile(File f, String mime);
    }

    public static void show(Activity activity, AppContainer app, Callbacks cb) {
        ScrollView sv = new ScrollView(activity);
        sv.setBackgroundColor(app.theme.bg());
        LinearLayout root = new LinearLayout(activity);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(app.theme.dp(12), app.theme.dp(12), app.theme.dp(12), app.theme.dp(12));

        // Recording Dashboard Card
        LinearLayout ctrl = UiComponents.card(activity, app.theme);
        ctrl.addView(UiComponents.heading(activity, app.theme, "Recording Dashboard"));
        HarRecorder rec = app.recorder;
        String statusStr = rec.getState().name();
        int statusColor = rec.isRecording() ? app.theme.error() : rec.isPaused() ? app.theme.warning() : app.theme.textSecondary();

        ctrl.addView(UiComponents.statRow(activity, app.theme,
                UiComponents.statTile(activity, app.theme, "Status", statusStr, statusColor),
                UiComponents.statTile(activity, app.theme, "Duration", (rec.getRecordingDurationMs() / 1000) + " s", app.theme.accent())));
        ctrl.addView(UiComponents.statRow(activity, app.theme,
                UiComponents.statTile(activity, app.theme, "Requests (OK/Fail)", rec.getEntryCount() + " (" + rec.getSuccessCount() + "/" + rec.getFailedCount() + ")", app.theme.success()),
                UiComponents.statTile(activity, app.theme, "Data / Avg", StorageManager.formatBytes(rec.getTotalBytesCaptured()) + " / " + rec.getAverageDurationMs() + "ms", app.theme.secondaryAccent())));

        LinearLayout btnRow1 = new LinearLayout(activity);
        btnRow1.setOrientation(LinearLayout.HORIZONTAL);
        Button startStopBtn = UiComponents.primaryButton(activity, app.theme, rec.isRecording() ? "Stop" : "Start");
        Button pauseBtn = UiComponents.secondaryButton(activity, app.theme, rec.isPaused() ? "Resume" : "Pause");
        Button saveBtn = UiComponents.secondaryButton(activity, app.theme, "Save HAR");
        Button clearBtn = UiComponents.dangerButton(activity, app.theme, "Clear");

        startStopBtn.setOnClickListener(v -> {
            if (rec.isRecording() || rec.isPaused()) {
                rec.stop();
                cb.onStateChanged();
                promptSave(activity, app, cb);
            } else {
                rec.start();
                cb.onStateChanged();
                Toast.makeText(activity, "HAR recording started", Toast.LENGTH_SHORT).show();
            }
        });
        pauseBtn.setOnClickListener(v -> {
            if (rec.isRecording()) rec.pause();
            else if (rec.isPaused()) rec.resume();
            cb.onStateChanged();
        });
        saveBtn.setOnClickListener(v -> promptSave(activity, app, cb));
        clearBtn.setOnClickListener(v -> {
            rec.clear();
            cb.onStateChanged();
            Toast.makeText(activity, "Cleared buffer", Toast.LENGTH_SHORT).show();
        });

        btnRow1.addView(startStopBtn, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        btnRow1.addView(pauseBtn, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        btnRow1.addView(saveBtn, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        btnRow1.addView(clearBtn, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        ctrl.addView(btnRow1);
        root.addView(ctrl);

        // Saved HAR Files Card
        LinearLayout listCard = UiComponents.card(activity, app.theme);
        List<File> files = rec.listSavedFiles();
        listCard.addView(UiComponents.heading(activity, app.theme, "Saved HAR Files (" + files.size() + ")"));
        if (files.isEmpty()) {
            listCard.addView(UiComponents.subtext(activity, app.theme, "No saved HAR files yet."));
        } else {
            for (File f : files) {
                TextView tv = new TextView(activity);
                tv.setText(f.getName() + "\n" + StorageManager.formatBytes(f.length()));
                tv.setTextColor(app.theme.textPrimary());
                tv.setBackground(app.theme.rounded(app.theme.inputBg(), app.theme.border(), 8));
                tv.setPadding(app.theme.dp(10), app.theme.dp(8), app.theme.dp(10), app.theme.dp(8));
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                lp.setMargins(0, 0, 0, app.theme.dp(6));
                tv.setOnClickListener(v -> showFileActions(activity, app, f, cb));
                listCard.addView(tv, lp);
            }
        }
        root.addView(listCard);

        sv.addView(root);
        new AlertDialog.Builder(activity)
                .setTitle("HAR Recordings")
                .setView(sv)
                .setNegativeButton("Close", null)
                .show();
    }

    public static void promptSave(Activity activity, AppContainer app, Callbacks cb) {
        String ts = new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(new Date());
        String def = app.settings.getHarDefaultPrefix() + "_" + ts + ".har";
        EditText et = new EditText(activity);
        et.setText(def);
        et.setSingleLine(true);

        new AlertDialog.Builder(activity)
                .setTitle("Save HAR File Name")
                .setMessage("Captured " + app.recorder.getEntryCount() + " requests (" + StorageManager.formatBytes(app.recorder.getTotalBytesCaptured()) + ")")
                .setView(et)
                .setPositiveButton("Save", (d, w) -> saveWithProgress(activity, app, et.getText().toString(), cb))
                .setNegativeButton("Cancel", null)
                .show();
    }

    private static void saveWithProgress(Activity activity, AppContainer app, String name, Callbacks cb) {
        LinearLayout box = new LinearLayout(activity);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(app.theme.dp(18), app.theme.dp(12), app.theme.dp(18), app.theme.dp(12));
        TextView tv = UiComponents.subtext(activity, app.theme, "Saving HAR... 0%");
        ProgressBar pb = new ProgressBar(activity, null, android.R.attr.progressBarStyleHorizontal);
        pb.setMax(100);
        box.addView(tv);
        box.addView(pb);

        AlertDialog dlg = new AlertDialog.Builder(activity)
                .setTitle("Saving HAR")
                .setView(box)
                .setCancelable(false)
                .show();

        app.runBg(() -> {
            try {
                File out = app.recorder.saveToHarFile(name, (pct, done, tot) ->
                        app.runOnUi(() -> {
                            pb.setProgress(pct);
                            tv.setText("Saving: " + pct + "% (" + StorageManager.formatBytes(done) + " / " + StorageManager.formatBytes(tot) + ")");
                        }));
                app.runOnUi(() -> {
                    dlg.dismiss();
                    new AlertDialog.Builder(activity)
                            .setTitle("HAR Saved")
                            .setMessage(out.getName() + " (" + StorageManager.formatBytes(out.length()) + ")")
                            .setPositiveButton("Share / Export", (d, w) -> cb.shareFile(out, "application/json"))
                            .setNeutralButton("Analyze", (d, w) -> AnalyzerScreen.analyzeAndShow(activity, app, out, cb::shareFile))
                            .setNegativeButton("Done", null)
                            .show();
                });
            } catch (Exception e) {
                app.runOnUi(() -> {
                    dlg.dismiss();
                    Toast.makeText(activity, "Save failed: " + e.getMessage(), Toast.LENGTH_LONG).show();
                });
            }
        });
    }

    private static void showFileActions(Activity activity, AppContainer app, File f, Callbacks cb) {
        String[] acts = {"Analyze (Charts & Waterfall)", "Share / Export", "Rename", "Duplicate", "Delete"};
        new AlertDialog.Builder(activity)
                .setTitle(f.getName())
                .setItems(acts, (d, idx) -> {
                    if (idx == 0) {
                        AnalyzerScreen.analyzeAndShow(activity, app, f, cb::shareFile);
                    } else if (idx == 1) {
                        cb.shareFile(f, "application/json");
                    } else if (idx == 2) {
                        EditText et = new EditText(activity);
                        et.setText(f.getName());
                        new AlertDialog.Builder(activity)
                                .setTitle("Rename HAR")
                                .setView(et)
                                .setPositiveButton("Rename", (d2, w) -> {
                                    File r = app.recorder.renameFile(f, et.getText().toString());
                                    Toast.makeText(activity, r != null ? "Renamed to " + r.getName() : "Rename failed", Toast.LENGTH_SHORT).show();
                                })
                                .setNegativeButton("Cancel", null)
                                .show();
                    } else if (idx == 3) {
                        app.runBg(() -> {
                            try {
                                File copy = app.recorder.duplicateFile(f);
                                app.runOnUi(() -> Toast.makeText(activity, "Duplicated: " + copy.getName(), Toast.LENGTH_SHORT).show());
                            } catch (Exception e) {
                                app.runOnUi(() -> Toast.makeText(activity, "Duplicate failed: " + e.getMessage(), Toast.LENGTH_LONG).show());
                            }
                        });
                    } else if (idx == 4) {
                        f.delete();
                        Toast.makeText(activity, "Deleted " + f.getName(), Toast.LENGTH_SHORT).show();
                    }
                })
                .show();
    }
}
