package com.fs.traceweb.ui.screens;

import android.app.Activity;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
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
        UiComponents.CustomDialog dlg = new UiComponents.CustomDialog(
                activity, app.theme, "HAR Recordings", "Streaming HAR 1.2 Engine");
        dlg.setMaxHeight(activity, 0.84f);

        HarRecorder rec = app.recorder;
        int statusColor = rec.isRecording() ? app.theme.error() : rec.isPaused() ? app.theme.warning() : app.theme.textSecondary();

        dlg.body.addView(UiComponents.statRow(activity, app.theme,
                UiComponents.statTile(activity, app.theme, "Status", rec.getState().name(), statusColor),
                UiComponents.statTile(activity, app.theme, "Duration", (rec.getRecordingDurationMs() / 1000) + " s", app.theme.accent())));
        dlg.body.addView(UiComponents.statRow(activity, app.theme,
                UiComponents.statTile(activity, app.theme, "Requests (OK/Fail)", rec.getEntryCount() + " (" + rec.getSuccessCount() + "/" + rec.getFailedCount() + ")", app.theme.success()),
                UiComponents.statTile(activity, app.theme, "Data / Avg", StorageManager.formatBytes(rec.getTotalBytesCaptured()) + " / " + rec.getAverageDurationMs() + "ms", app.theme.secondaryAccent())));

        LinearLayout btnRow = new LinearLayout(activity);
        btnRow.setOrientation(LinearLayout.HORIZONTAL);
        Button startStopBtn = UiComponents.primaryButton(activity, app.theme, rec.isRecording() ? "Stop" : "Start");
        Button pauseBtn = UiComponents.secondaryButton(activity, app.theme, rec.isPaused() ? "Resume" : "Pause");
        Button saveBtn = UiComponents.secondaryButton(activity, app.theme, "Save");
        Button clearBtn = UiComponents.dangerButton(activity, app.theme, "Clear");

        startStopBtn.setOnClickListener(v -> {
            dlg.dismiss();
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
            dlg.dismiss();
            show(activity, app, cb);
        });
        saveBtn.setOnClickListener(v -> { dlg.dismiss(); promptSave(activity, app, cb); });
        clearBtn.setOnClickListener(v -> UiComponents.showConfirm(activity, app.theme, "Clear Buffer?", "Clear all currently buffered requests?", "Clear", true, () -> {
            rec.clear();
            cb.onStateChanged();
            dlg.dismiss();
            show(activity, app, cb);
        }));

        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        bp.setMargins(0, 0, app.theme.dp(5), 0);
        btnRow.addView(startStopBtn, bp);
        btnRow.addView(pauseBtn, bp);
        btnRow.addView(saveBtn, bp);
        btnRow.addView(clearBtn, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        dlg.body.addView(btnRow);

        List<File> files = rec.listSavedFiles();
        TextView hdr = UiComponents.heading(activity, app.theme, "Saved HAR Files (" + files.size() + ")");
        hdr.setPadding(0, app.theme.dp(14), 0, app.theme.dp(6));
        dlg.body.addView(hdr);

        if (files.isEmpty()) {
            dlg.body.addView(UiComponents.subtext(activity, app.theme, "No saved HAR files yet."));
        } else {
            for (File f : files) {
                TextView row = new TextView(activity);
                row.setText(f.getName() + "\n" + StorageManager.formatBytes(f.length()));
                row.setTextColor(app.theme.textPrimary());
                row.setBackground(UiComponents.pressable(app.theme, app.theme.inputBg(), app.theme.border(), 10));
                row.setPadding(app.theme.dp(12), app.theme.dp(10), app.theme.dp(12), app.theme.dp(10));
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                lp.setMargins(0, 0, 0, app.theme.dp(7));
                row.setOnClickListener(v -> showFileActions(activity, app, f, cb));
                dlg.body.addView(row, lp);
            }
        }
        dlg.show();
    }

    public static void promptSave(Activity activity, AppContainer app, Callbacks cb) {
        String ts = new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(new Date());
        String def = app.settings.getHarDefaultPrefix() + "_" + ts + ".har";
        UiComponents.CustomDialog dlg = new UiComponents.CustomDialog(
                activity, app.theme, "Save HAR File", "Enter custom filename");
        dlg.setMessage(activity, "Captured " + app.recorder.getEntryCount() + " requests (" + StorageManager.formatBytes(app.recorder.getTotalBytesCaptured()) + ")");
        EditText et = UiComponents.styledInput(activity, app.theme, "capture.har", def);
        dlg.body.addView(et);
        dlg.addSecondaryButton(activity, "Cancel", v -> dlg.dismiss());
        dlg.addPrimaryButton(activity, "Save HAR", v -> {
            dlg.dismiss();
            saveWithProgress(activity, app, et.getText().toString(), cb);
        });
        dlg.show();
    }

    private static void saveWithProgress(Activity activity, AppContainer app, String name, Callbacks cb) {
        UiComponents.CustomDialog dlg = new UiComponents.CustomDialog(
                activity, app.theme, "Saving HAR File", "Streaming directly to disk");
        dlg.setCancelableFlag(false);
        TextView tv = UiComponents.subtext(activity, app.theme, "Saving... 0%");
        ProgressBar pb = new ProgressBar(activity, null, android.R.attr.progressBarStyleHorizontal);
        pb.setMax(100);
        dlg.body.addView(tv);
        dlg.body.addView(pb);
        dlg.show();

        app.runBg(() -> {
            try {
                File out = app.recorder.saveToHarFile(name, (pct, done, tot) ->
                        app.runOnUi(() -> {
                            pb.setProgress(pct);
                            tv.setText("Saving: " + pct + "% (" + StorageManager.formatBytes(done) + " / " + StorageManager.formatBytes(tot) + ")");
                        }));
                app.runOnUi(() -> {
                    dlg.dismiss();
                    UiComponents.CustomDialog doneDlg = new UiComponents.CustomDialog(activity, app.theme, "HAR Saved", out.getName());
                    doneDlg.setMessage(activity, "Size: " + StorageManager.formatBytes(out.length()));
                    doneDlg.addSecondaryButton(activity, "Analyze", v -> { doneDlg.dismiss(); AnalyzerScreen.analyzeAndShow(activity, app, out, cb::shareFile); });
                    doneDlg.addPrimaryButton(activity, "Share", v -> { doneDlg.dismiss(); cb.shareFile(out, "application/json"); });
                    doneDlg.show();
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
        UiComponents.showMenuSheet(activity, app.theme, f.getName(), StorageManager.formatBytes(f.length()), acts, idx -> {
            if (idx == 0) {
                AnalyzerScreen.analyzeAndShow(activity, app, f, cb::shareFile);
            } else if (idx == 1) {
                cb.shareFile(f, "application/json");
            } else if (idx == 2) {
                UiComponents.CustomDialog rd = new UiComponents.CustomDialog(activity, app.theme, "Rename HAR", null);
                EditText et = UiComponents.styledInput(activity, app.theme, "new_name.har", f.getName());
                rd.body.addView(et);
                rd.addSecondaryButton(activity, "Cancel", v -> rd.dismiss());
                rd.addPrimaryButton(activity, "Rename", v -> {
                    File r = app.recorder.renameFile(f, et.getText().toString());
                    Toast.makeText(activity, r != null ? "Renamed to " + r.getName() : "Rename failed", Toast.LENGTH_SHORT).show();
                    rd.dismiss();
                });
                rd.show();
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
                UiComponents.showConfirm(activity, app.theme, "Delete HAR?", "Delete " + f.getName() + " permanently?", "Delete", true, () -> {
                    f.delete();
                    Toast.makeText(activity, "Deleted " + f.getName(), Toast.LENGTH_SHORT).show();
                });
            }
        });
    }
}
