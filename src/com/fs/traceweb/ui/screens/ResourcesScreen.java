package com.fs.traceweb.ui.screens;

import android.app.Activity;
import android.net.Uri;
import android.util.TypedValue;
import android.view.ViewGroup;
import android.webkit.WebView;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import com.fs.traceweb.app.AppContainer;
import com.fs.traceweb.har.HarEntryMeta;
import com.fs.traceweb.resources.ResourceManager;
import com.fs.traceweb.storage.StorageManager;
import com.fs.traceweb.ui.components.UiComponents;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public class ResourcesScreen {
    public interface FileSharer {
        void shareFile(File f, String mime);
    }

    public static void show(Activity activity, AppContainer app, WebView webView, FileSharer sharer) {
        String currentUrl = webView != null && webView.getUrl() != null ? webView.getUrl() : "";
        if (webView == null || currentUrl.isEmpty()) {
            showSavedArchives(activity, app, sharer);
            return;
        }
        String js = "(function(){var s={};try{performance.getEntriesByType('resource').forEach(function(e){if(e.name)s[e.name]=1;});}catch(e){}try{document.querySelectorAll('img[src],script[src],link[href],source[src],video[src],audio[src],iframe[src]').forEach(function(el){var u=el.src||el.href;if(u)s[u]=1;});}catch(e){}return JSON.stringify({url:location.href,html:document.documentElement.outerHTML,resources:Object.keys(s)});})();";
        Toast.makeText(activity, "Scanning loaded resources...", Toast.LENGTH_SHORT).show();
        webView.evaluateJavascript(js, value -> {
            try {
                String jsonStr = new org.json.JSONTokener(value).nextValue().toString();
                JSONObject obj = new JSONObject(jsonStr);
                String pageUrl = obj.optString("url", currentUrl);
                String pageHtml = obj.optString("html", "");
                JSONArray arr = obj.optJSONArray("resources");

                LinkedHashSet<String> urls = new LinkedHashSet<>();
                if (arr != null) {
                    for (int i = 0; i < arr.length(); i++) {
                        String u = arr.optString(i, "").trim();
                        if (u.startsWith("http://") || u.startsWith("https://")) urls.add(u);
                    }
                }
                for (HarEntryMeta m : app.recorder.getMetasSnapshot()) {
                    if (m.url != null && m.url.startsWith("http")) urls.add(m.url);
                }
                showOptions(activity, app, pageUrl, pageHtml, new ArrayList<>(urls), webView.getSettings().getUserAgentString(), sharer);
            } catch (Exception e) {
                showSavedArchives(activity, app, sharer);
            }
        });
    }

    private static void showOptions(Activity activity, AppContainer app, String pageUrl, String pageHtml, List<String> urls, String ua, FileSharer sharer) {
        Map<String, Integer> counts = ResourceManager.countByCategory(urls);
        String host = "site";
        try {
            String h = Uri.parse(pageUrl).getHost();
            if (h != null && !h.isEmpty()) host = StorageManager.sanitizeFilename(h, "site");
        } catch (Exception ignored) {}
        String defName = "resources_" + host + "_" + new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(new Date()) + ".zip";

        UiComponents.CustomDialog dlg = new UiComponents.CustomDialog(
                activity, app.theme, "Resource Manager", urls.size() + " loaded resources found");
        dlg.setMaxHeight(activity, 0.84f);
        dlg.setMessage(activity, "Auth-restricted/dynamic files may fail and are logged in _resource_manifest.txt.");

        EditText et = UiComponents.styledInput(activity, app.theme, "archive.zip", defName);
        LinearLayout.LayoutParams etLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        etLp.setMargins(0, 0, 0, app.theme.dp(10));
        dlg.body.addView(et, etLp);

        List<UiComponents.CustomToggleRow> toggles = new ArrayList<>();
        List<String> catKeys = new ArrayList<>();
        for (String cat : ResourceManager.ALL_CATS) {
            UiComponents.CustomToggleRow tr = new UiComponents.CustomToggleRow(activity, app.theme, cat + " (" + counts.get(cat) + ")", true);
            toggles.add(tr);
            catKeys.add(cat);
            dlg.body.addView(tr.view);
        }

        dlg.addSecondaryButton(activity, "Saved ZIPs (" + app.resources.listSavedZips().size() + ")", v -> {
            dlg.dismiss();
            showSavedArchives(activity, app, sharer);
        });
        dlg.addPrimaryButton(activity, "Download & Zip", v -> {
            Set<String> selected = new HashSet<>();
            for (int i = 0; i < toggles.size(); i++) {
                if (toggles.get(i).isChecked()) selected.add(catKeys.get(i));
            }
            dlg.dismiss();
            runZip(activity, app, et.getText().toString(), pageUrl, pageHtml, selected.contains(ResourceManager.CAT_HTML), urls, selected, ua, sharer);
        });
        dlg.show();
    }

    private static void runZip(Activity activity, AppContainer app, String name, String pageUrl, String pageHtml, boolean includeHtml, List<String> urls, Set<String> cats, String ua, FileSharer sharer) {
        UiComponents.CustomDialog dlg = new UiComponents.CustomDialog(
                activity, app.theme, "Saving Resources ZIP", "Streaming into domain folders");
        dlg.setCancelableFlag(false);
        TextView tv = UiComponents.subtext(activity, app.theme, "Downloading... 0%");
        ProgressBar pb = new ProgressBar(activity, null, android.R.attr.progressBarStyleHorizontal);
        pb.setMax(100);
        TextView curTv = UiComponents.subtext(activity, app.theme, "");
        curTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
        dlg.body.addView(tv);
        dlg.body.addView(pb);
        dlg.body.addView(curTv);
        dlg.addDangerButton(activity, "Cancel", v -> app.resources.cancelCurrent());
        dlg.show();

        app.runBg(() -> {
            try {
                ResourceManager.SaveResult res = app.resources.saveToZip(name, pageUrl, pageHtml, includeHtml, urls, cats, ua,
                        (pct, done, total, bytes, cur) -> app.runOnUi(() -> {
                            pb.setProgress(pct);
                            tv.setText(pct + "% (" + done + "/" + total + " • " + StorageManager.formatBytes(bytes) + ")");
                            curTv.setText(cur);
                        }));
                app.runOnUi(() -> {
                    dlg.dismiss();
                    UiComponents.CustomDialog doneDlg = new UiComponents.CustomDialog(
                            activity, app.theme, res.cancelled ? "Export Cancelled" : "Resources Saved", res.zipFile.getName());
                    doneDlg.setMessage(activity, "Saved: " + res.savedCount + "  •  Failed: " + res.failedCount + "\nZIP Size: " + StorageManager.formatBytes(res.zipFile.length()));
                    doneDlg.addSecondaryButton(activity, "Done", v -> doneDlg.dismiss());
                    doneDlg.addPrimaryButton(activity, "Share ZIP", v -> { doneDlg.dismiss(); sharer.shareFile(res.zipFile, "application/zip"); });
                    doneDlg.show();
                });
            } catch (Exception e) {
                app.runOnUi(() -> {
                    dlg.dismiss();
                    Toast.makeText(activity, "Resource save failed: " + e.getMessage(), Toast.LENGTH_LONG).show();
                });
            }
        });
    }

    public static void showSavedArchives(Activity activity, AppContainer app, FileSharer sharer) {
        List<File> zips = app.resources.listSavedZips();
        if (zips.isEmpty()) {
            Toast.makeText(activity, "No saved resource ZIPs yet.", Toast.LENGTH_SHORT).show();
            return;
        }
        String[] labels = new String[zips.size()];
        for (int i = 0; i < zips.size(); i++) labels[i] = zips.get(i).getName() + " (" + StorageManager.formatBytes(zips.get(i).length()) + ")";
        UiComponents.showMenuSheet(activity, app.theme, "Saved Resource ZIPs", null, labels, idx -> {
            File z = zips.get(idx);
            UiComponents.showMenuSheet(activity, app.theme, z.getName(), StorageManager.formatBytes(z.length()), new String[]{"Share / Export ZIP", "Delete"}, w -> {
                if (w == 0) sharer.shareFile(z, "application/zip");
                else UiComponents.showConfirm(activity, app.theme, "Delete ZIP?", "Delete " + z.getName() + "?", "Delete", true, () -> {
                    z.delete();
                    Toast.makeText(activity, "Deleted " + z.getName(), Toast.LENGTH_SHORT).show();
                });
            });
        });
    }
}
