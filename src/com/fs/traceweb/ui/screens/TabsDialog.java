package com.fs.traceweb.ui.screens;

import android.app.Activity;
import android.graphics.Color;
import android.graphics.Typeface;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import com.fs.traceweb.app.AppContainer;
import com.fs.traceweb.security.SecurityUtils;
import com.fs.traceweb.tabs.BrowserTab;
import com.fs.traceweb.ui.components.UiComponents;

import java.util.List;

public class TabsDialog {
    public interface Actions {
        void onSelectTab(int index);
        void onNewTab(boolean isPrivate);
        void onDuplicateTab(int index);
        void onCloseTab(int index);
        void onTabCustomized(BrowserTab tab);
    }

    public static void show(Activity activity, AppContainer app, List<BrowserTab> tabs, int activeIdx, Actions actions) {
        UiComponents.CustomDialog dlg = new UiComponents.CustomDialog(
                activity, app.theme, "Tabs (" + tabs.size() + ")", "Tap any tab to open or customize");
        dlg.setMaxHeight(activity, 0.80f);

        for (int i = 0; i < tabs.size(); i++) {
            final int idx = i;
            BrowserTab t = tabs.get(i);
            boolean active = (i == activeIdx);
            int tabColor = t.getAccentColor();

            LinearLayout card = new LinearLayout(activity);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setBackground(app.theme.rounded(
                    app.theme.inputBg(),
                    active ? tabColor : app.theme.border(),
                    12
            ));
            card.setPadding(app.theme.dp(12), app.theme.dp(10), app.theme.dp(12), app.theme.dp(10));
            LinearLayout.LayoutParams cLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            cLp.setMargins(0, 0, 0, app.theme.dp(9));

            // Top row: color dot + display name + badges
            LinearLayout top = new LinearLayout(activity);
            top.setOrientation(LinearLayout.HORIZONTAL);
            top.setGravity(Gravity.CENTER_VERTICAL);

            View dot = new View(activity);
            dot.setBackground(app.theme.pillDrawable(tabColor));
            LinearLayout.LayoutParams dotLp = new LinearLayout.LayoutParams(app.theme.dp(10), app.theme.dp(10));
            dotLp.setMargins(0, 0, app.theme.dp(8), 0);
            top.addView(dot, dotLp);

            TextView titleTv = new TextView(activity);
            titleTv.setText(t.getDisplayName() + (t.isLoading ? "  (" + t.progress + "%)" : ""));
            titleTv.setTextColor(app.theme.textPrimary());
            titleTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, app.theme.sp(13));
            titleTv.setTypeface(null, active ? Typeface.BOLD : Typeface.NORMAL);
            titleTv.setSingleLine(true);
            top.addView(titleTv, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            if (t.pinned) {
                top.addView(UiComponents.badge(activity, app.theme, "PIN", app.theme.bgSecondary(), app.theme.accent()));
            }
            if (t.isPrivate) {
                TextView priv = UiComponents.badge(activity, app.theme, "PRIV", app.theme.secondaryAccent(), Color.WHITE);
                LinearLayout.LayoutParams pLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                pLp.setMargins(app.theme.dp(4), 0, 0, 0);
                top.addView(priv, pLp);
            }
            TextView grp = UiComponents.badge(activity, app.theme, t.groupTag, app.theme.bgSecondary(), tabColor);
            LinearLayout.LayoutParams gLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            gLp.setMargins(app.theme.dp(4), 0, 0, 0);
            top.addView(grp, gLp);

            String domain = SecurityUtils.extractDomain(t.url);
            TextView sub = UiComponents.subtext(activity, app.theme,
                    (domain.isEmpty() ? t.url : domain) + (t.desktopMode ? " • Desktop" : " • Mobile") + (t.autoRecord ? " • Auto-REC" : ""));
            sub.setSingleLine(true);
            sub.setPadding(0, app.theme.dp(3), 0, app.theme.dp(8));

            // Custom action buttons row
            LinearLayout btnRow = new LinearLayout(activity);
            btnRow.setOrientation(LinearLayout.HORIZONTAL);

            Button openBtn = active
                    ? UiComponents.primaryButton(activity, app.theme, "Active")
                    : UiComponents.secondaryButton(activity, app.theme, "Open");
            Button editBtn = UiComponents.secondaryButton(activity, app.theme, "Customize");
            Button dupBtn = UiComponents.secondaryButton(activity, app.theme, "Copy");
            Button closeBtn = UiComponents.dangerButton(activity, app.theme, "Close");

            openBtn.setOnClickListener(v -> { dlg.dismiss(); actions.onSelectTab(idx); });
            editBtn.setOnClickListener(v -> showCustomizeTab(activity, app, t, () -> {
                actions.onTabCustomized(t);
                dlg.dismiss();
                show(activity, app, tabs, activeIdx, actions);
            }));
            dupBtn.setOnClickListener(v -> { dlg.dismiss(); actions.onDuplicateTab(idx); });
            closeBtn.setOnClickListener(v -> { dlg.dismiss(); actions.onCloseTab(idx); });

            LinearLayout.LayoutParams bLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            bLp.setMargins(0, 0, app.theme.dp(5), 0);
            btnRow.addView(openBtn, bLp);
            btnRow.addView(editBtn, bLp);
            btnRow.addView(dupBtn, bLp);
            btnRow.addView(closeBtn, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            card.addView(top);
            card.addView(sub);
            card.addView(btnRow);
            card.setOnClickListener(v -> { dlg.dismiss(); actions.onSelectTab(idx); });
            dlg.body.addView(card, cLp);
        }

        dlg.addSecondaryButton(activity, "+ Private", v -> { dlg.dismiss(); actions.onNewTab(true); });
        dlg.addPrimaryButton(activity, "+ New Tab", v -> { dlg.dismiss(); actions.onNewTab(false); });
        dlg.show();
    }

    public static void showCustomizeTab(Activity activity, AppContainer app, BrowserTab tab, Runnable onSaved) {
        UiComponents.CustomDialog dlg = new UiComponents.CustomDialog(
                activity, app.theme, "Customize Tab", "Label, color, group, UA & recording");

        TextView l1 = UiComponents.subtext(activity, app.theme, "Custom Tab Name:");
        l1.setPadding(0, 0, 0, app.theme.dp(4));
        EditText etLabel = UiComponents.styledInput(activity, app.theme, tab.title, tab.customLabel);
        dlg.body.addView(l1);
        dlg.body.addView(etLabel);

        TextView l2 = UiComponents.subtext(activity, app.theme, "Group / Tag (e.g. General, API, Debug, Work):");
        l2.setPadding(0, app.theme.dp(10), 0, app.theme.dp(4));
        EditText etGroup = UiComponents.styledInput(activity, app.theme, "General", tab.groupTag);
        dlg.body.addView(l2);
        dlg.body.addView(etGroup);

        TextView l3 = UiComponents.subtext(activity, app.theme, "Tab Accent Color:");
        l3.setPadding(0, app.theme.dp(10), 0, app.theme.dp(6));
        dlg.body.addView(l3);

        final int[] chosenColor = {tab.colorIndex};
        HorizontalScrollView hs = new HorizontalScrollView(activity);
        hs.setHorizontalScrollBarEnabled(false);
        LinearLayout colorRow = new LinearLayout(activity);
        Button[] cBtns = new Button[BrowserTab.COLOR_NAMES.length];
        for (int i = 0; i < BrowserTab.COLOR_NAMES.length; i++) {
            final int ci = i;
            Button cb = new Button(activity);
            cb.setText(BrowserTab.COLOR_NAMES[i]);
            cb.setAllCaps(false);
            cb.setStateListAnimator(null);
            cb.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
            cb.setTextColor(Color.WHITE);
            cb.setBackground(UiComponents.pressable(app.theme, BrowserTab.COLOR_VALUES[i], ci == chosenColor[0] ? Color.WHITE : Color.TRANSPARENT, 99));
            cb.setPadding(app.theme.dp(10), app.theme.dp(5), app.theme.dp(10), app.theme.dp(5));
            cb.setMinimumHeight(app.theme.dp(30));
            cb.setOnClickListener(v -> {
                chosenColor[0] = ci;
                for (int j = 0; j < cBtns.length; j++) {
                    cBtns[j].setBackground(UiComponents.pressable(app.theme, BrowserTab.COLOR_VALUES[j], j == ci ? Color.WHITE : Color.TRANSPARENT, 99));
                }
            });
            cBtns[i] = cb;
            LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            cp.setMargins(0, 0, app.theme.dp(6), 0);
            colorRow.addView(cb, cp);
        }
        hs.addView(colorRow);
        LinearLayout.LayoutParams hsLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        hsLp.setMargins(0, 0, 0, app.theme.dp(10));
        dlg.body.addView(hs, hsLp);

        UiComponents.CustomToggleRow tDesktop = new UiComponents.CustomToggleRow(activity, app.theme, "Desktop Mode for This Tab", tab.desktopMode);
        UiComponents.CustomToggleRow tPin = new UiComponents.CustomToggleRow(activity, app.theme, "Pin Tab", tab.pinned);
        UiComponents.CustomToggleRow tAutoRec = new UiComponents.CustomToggleRow(activity, app.theme, "Auto-Start Recording on Load", tab.autoRecord);
        dlg.body.addView(tDesktop.view);
        dlg.body.addView(tPin.view);
        dlg.body.addView(tAutoRec.view);

        dlg.addSecondaryButton(activity, "Cancel", v -> dlg.dismiss());
        dlg.addPrimaryButton(activity, "Save Tab", v -> {
            tab.customLabel = etLabel.getText().toString().trim();
            tab.groupTag = etGroup.getText().toString().trim();
            if (tab.groupTag.isEmpty()) tab.groupTag = "General";
            tab.colorIndex = chosenColor[0];
            tab.desktopMode = tDesktop.isChecked();
            tab.pinned = tPin.isChecked();
            tab.autoRecord = tAutoRec.isChecked();
            tab.webView.getSettings().setUserAgentString(tab.desktopMode
                    ? "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36"
                    : null);
            dlg.dismiss();
            Toast.makeText(activity, "Tab customized!", Toast.LENGTH_SHORT).show();
            if (onSaved != null) onSaved.run();
        });
        dlg.show();
    }
}
