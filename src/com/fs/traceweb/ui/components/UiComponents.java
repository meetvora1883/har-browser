package com.fs.traceweb.ui.components;

import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.fs.traceweb.har.HarAnalyzer;
import com.fs.traceweb.theme.ThemeManager;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

public final class UiComponents {
    private UiComponents() {}

    public interface OnItemClick {
        void onClick(int index);
    }

    public static RippleDrawable pressable(ThemeManager theme, int fillColor, int strokeColor, int radiusDp) {
        GradientDrawable base = theme.rounded(fillColor, strokeColor, radiusDp);
        int rippleColor = theme.isDark() ? Color.argb(65, 255, 255, 255) : Color.argb(40, 15, 23, 42);
        return new RippleDrawable(ColorStateList.valueOf(rippleColor), base, base);
    }

    public static LinearLayout card(Context ctx, ThemeManager theme) {
        LinearLayout ll = new LinearLayout(ctx);
        ll.setOrientation(LinearLayout.VERTICAL);
        ll.setBackground(theme.cardDrawable());
        int p = theme.dp(14);
        ll.setPadding(p, p, p, p);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, 0, 0, theme.dp(12));
        ll.setLayoutParams(lp);
        return ll;
    }

    public static TextView heading(Context ctx, ThemeManager theme, String text) {
        TextView tv = new TextView(ctx);
        tv.setText(text);
        tv.setTextColor(theme.textPrimary());
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, theme.sp(15));
        tv.setTypeface(null, Typeface.BOLD);
        tv.setPadding(0, 0, 0, theme.dp(8));
        return tv;
    }

    public static TextView subtext(Context ctx, ThemeManager theme, String text) {
        TextView tv = new TextView(ctx);
        tv.setText(text);
        tv.setTextColor(theme.textSecondary());
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, theme.sp(12));
        return tv;
    }

    public static TextView badge(Context ctx, ThemeManager theme, String text, int bgColor, int fgColor) {
        TextView tv = new TextView(ctx);
        tv.setText(text);
        tv.setTextColor(fgColor);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, theme.sp(11));
        tv.setTypeface(null, Typeface.BOLD);
        tv.setBackground(theme.pillDrawable(bgColor));
        tv.setPadding(theme.dp(9), theme.dp(4), theme.dp(9), theme.dp(4));
        return tv;
    }

    public static Button primaryButton(Context ctx, ThemeManager theme, String text) {
        Button b = new Button(ctx);
        b.setText(text);
        b.setAllCaps(false);
        b.setStateListAnimator(null);
        b.setTextColor(Color.parseColor("#090E19"));
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, theme.sp(13));
        b.setTypeface(null, Typeface.BOLD);
        b.setBackground(pressable(theme, theme.accent(), Color.TRANSPARENT, 10));
        b.setPadding(theme.dp(12), theme.dp(8), theme.dp(12), theme.dp(8));
        b.setMinimumHeight(theme.dp(38));
        b.setMinHeight(theme.dp(38));
        return b;
    }

    public static Button secondaryButton(Context ctx, ThemeManager theme, String text) {
        Button b = new Button(ctx);
        b.setText(text);
        b.setAllCaps(false);
        b.setStateListAnimator(null);
        b.setTextColor(theme.textPrimary());
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, theme.sp(12));
        b.setBackground(pressable(theme, theme.bgSecondary(), theme.border(), 10));
        b.setPadding(theme.dp(10), theme.dp(7), theme.dp(10), theme.dp(7));
        b.setMinimumHeight(theme.dp(36));
        b.setMinHeight(theme.dp(36));
        return b;
    }

    public static Button dangerButton(Context ctx, ThemeManager theme, String text) {
        Button b = new Button(ctx);
        b.setText(text);
        b.setAllCaps(false);
        b.setStateListAnimator(null);
        b.setTextColor(Color.WHITE);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, theme.sp(12));
        b.setTypeface(null, Typeface.BOLD);
        b.setBackground(pressable(theme, theme.error(), Color.TRANSPARENT, 10));
        b.setPadding(theme.dp(10), theme.dp(7), theme.dp(10), theme.dp(7));
        b.setMinimumHeight(theme.dp(36));
        b.setMinHeight(theme.dp(36));
        return b;
    }

    public static Button accentChip(Context ctx, ThemeManager theme, String text, boolean active) {
        Button b = new Button(ctx);
        b.setText(text);
        b.setAllCaps(false);
        b.setStateListAnimator(null);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, theme.sp(12));
        b.setTypeface(null, active ? Typeface.BOLD : Typeface.NORMAL);
        b.setTextColor(active ? Color.parseColor("#090E19") : theme.textPrimary());
        b.setBackground(pressable(theme, active ? theme.accent() : theme.inputBg(), active ? theme.accent() : theme.border(), 99));
        b.setPadding(theme.dp(12), theme.dp(5), theme.dp(12), theme.dp(5));
        b.setMinimumHeight(theme.dp(32));
        b.setMinHeight(theme.dp(32));
        return b;
    }

    public static EditText styledInput(Context ctx, ThemeManager theme, String hint, String value) {
        EditText et = new EditText(ctx);
        if (hint != null) et.setHint(hint);
        if (value != null) et.setText(value);
        et.setTextColor(theme.textPrimary());
        et.setHintTextColor(theme.textSecondary());
        et.setTextSize(TypedValue.COMPLEX_UNIT_SP, theme.sp(13));
        et.setBackground(theme.inputDrawable());
        et.setPadding(theme.dp(12), theme.dp(10), theme.dp(12), theme.dp(10));
        et.setSingleLine(true);
        return et;
    }

    /**
     * Custom rounded toggle row replacing default Android CheckBox styling.
     */
    public static class CustomToggleRow {
        public final LinearLayout view;
        private boolean checked;
        private final View track;
        private final TextView stateBadge;
        private final ThemeManager theme;

        public CustomToggleRow(Context ctx, ThemeManager theme, String label, boolean initial) {
            this.theme = theme;
            this.checked = initial;

            view = new LinearLayout(ctx);
            view.setOrientation(LinearLayout.HORIZONTAL);
            view.setGravity(Gravity.CENTER_VERTICAL);
            view.setBackground(pressable(theme, theme.inputBg(), theme.border(), 10));
            view.setPadding(theme.dp(12), theme.dp(10), theme.dp(12), theme.dp(10));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.setMargins(0, 0, 0, theme.dp(8));
            view.setLayoutParams(lp);

            TextView tv = new TextView(ctx);
            tv.setText(label);
            tv.setTextColor(theme.textPrimary());
            tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, theme.sp(13));
            view.addView(tv, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            track = new View(ctx);
            LinearLayout.LayoutParams trLp = new LinearLayout.LayoutParams(theme.dp(10), theme.dp(10));
            trLp.setMargins(0, 0, theme.dp(6), 0);
            view.addView(track, trLp);

            stateBadge = new TextView(ctx);
            stateBadge.setTextSize(TypedValue.COMPLEX_UNIT_SP, theme.sp(11));
            stateBadge.setTypeface(null, Typeface.BOLD);
            stateBadge.setPadding(theme.dp(8), theme.dp(3), theme.dp(8), theme.dp(3));
            view.addView(stateBadge);

            render();
            view.setOnClickListener(v -> {
                checked = !checked;
                render();
            });
        }

        private void render() {
            track.setBackground(theme.pillDrawable(checked ? theme.success() : theme.textSecondary()));
            stateBadge.setText(checked ? "ON" : "OFF");
            stateBadge.setTextColor(checked ? Color.parseColor("#090E19") : theme.textSecondary());
            stateBadge.setBackground(theme.pillDrawable(checked ? theme.success() : theme.bgSecondary()));
        }

        public boolean isChecked() { return checked; }
    }

    /**
     * Fully custom TraceWeb Pro modal dialog (replaces default Android AlertDialog).
     */
    public static class CustomDialog {
        public final Dialog dialog;
        public final LinearLayout body;
        public final LinearLayout footer;
        private final ThemeManager theme;

        public CustomDialog(Activity activity, ThemeManager theme, String title, String subtitle) {
            this.theme = theme;
            dialog = new Dialog(activity);
            dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
            dialog.setCancelable(true);

            LinearLayout shell = new LinearLayout(activity);
            shell.setOrientation(LinearLayout.VERTICAL);
            shell.setBackground(theme.rounded(theme.cardBg(), theme.border(), 18));
            shell.setPadding(theme.dp(16), theme.dp(14), theme.dp(16), theme.dp(14));

            // Header bar with accent pill + title + custom close X button
            LinearLayout header = new LinearLayout(activity);
            header.setOrientation(LinearLayout.HORIZONTAL);
            header.setGravity(Gravity.CENTER_VERTICAL);
            header.setPadding(0, 0, 0, theme.dp(10));

            View accentBar = new View(activity);
            accentBar.setBackground(theme.pillDrawable(theme.accent()));
            LinearLayout.LayoutParams abLp = new LinearLayout.LayoutParams(theme.dp(4), theme.dp(22));
            abLp.setMargins(0, 0, theme.dp(10), 0);
            header.addView(accentBar, abLp);

            LinearLayout titleCol = new LinearLayout(activity);
            titleCol.setOrientation(LinearLayout.VERTICAL);
            TextView tvTitle = new TextView(activity);
            tvTitle.setText(title);
            tvTitle.setTextColor(theme.textPrimary());
            tvTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, theme.sp(16));
            tvTitle.setTypeface(null, Typeface.BOLD);
            titleCol.addView(tvTitle);
            if (subtitle != null && !subtitle.isEmpty()) {
                TextView tvSub = subtext(activity, theme, subtitle);
                titleCol.addView(tvSub);
            }
            header.addView(titleCol, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            Button closeBtn = new Button(activity);
            closeBtn.setText("✕");
            closeBtn.setAllCaps(false);
            closeBtn.setStateListAnimator(null);
            closeBtn.setTextColor(theme.textSecondary());
            closeBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
            closeBtn.setBackground(pressable(theme, theme.bgSecondary(), theme.border(), 99));
            closeBtn.setPadding(0, 0, 0, 0);
            LinearLayout.LayoutParams cbLp = new LinearLayout.LayoutParams(theme.dp(32), theme.dp(32));
            closeBtn.setOnClickListener(v -> dialog.dismiss());
            header.addView(closeBtn, cbLp);

            View divider = new View(activity);
            divider.setBackgroundColor(theme.border());
            LinearLayout.LayoutParams dvLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, theme.dpRaw(1));
            dvLp.setMargins(0, 0, 0, theme.dp(10));

            body = new LinearLayout(activity);
            body.setOrientation(LinearLayout.VERTICAL);

            ScrollView sv = new ScrollView(activity);
            sv.setFillViewport(true);
            sv.addView(body);

            footer = new LinearLayout(activity);
            footer.setOrientation(LinearLayout.HORIZONTAL);
            footer.setGravity(Gravity.END);
            footer.setPadding(0, theme.dp(12), 0, 0);
            footer.setVisibility(View.GONE);

            shell.addView(header);
            shell.addView(divider, dvLp);
            shell.addView(sv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
            shell.addView(footer, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

            dialog.setContentView(shell);
            Window w = dialog.getWindow();
            if (w != null) {
                w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
                int screenW = activity.getResources().getDisplayMetrics().widthPixels;
                int screenH = activity.getResources().getDisplayMetrics().heightPixels;
                w.setLayout((int) (screenW * 0.94f), WindowManager.LayoutParams.WRAP_CONTENT);
                shell.setMinimumHeight(0);
                // Cap dialog height nicely
                sv.getLayoutParams().height = ViewGroup.LayoutParams.WRAP_CONTENT;
                w.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
                w.setDimAmount(0.65f);
            }
        }

        public CustomDialog setMessage(Context ctx, String msg) {
            TextView tv = new TextView(ctx);
            tv.setText(msg);
            tv.setTextColor(theme.textSecondary());
            tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, theme.sp(13));
            tv.setPadding(0, 0, 0, theme.dp(8));
            body.addView(tv);
            return this;
        }

        public CustomDialog setContent(View v) {
            body.addView(v);
            return this;
        }

        public CustomDialog addPrimaryButton(Context ctx, String label, View.OnClickListener onClick) {
            footer.setVisibility(View.VISIBLE);
            Button b = primaryButton(ctx, theme, label);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.setMargins(theme.dp(8), 0, 0, 0);
            b.setOnClickListener(v -> {
                if (onClick != null) onClick.onClick(v);
            });
            footer.addView(b, lp);
            return this;
        }

        public CustomDialog addSecondaryButton(Context ctx, String label, View.OnClickListener onClick) {
            footer.setVisibility(View.VISIBLE);
            Button b = secondaryButton(ctx, theme, label);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.setMargins(theme.dp(8), 0, 0, 0);
            b.setOnClickListener(v -> {
                if (onClick != null) onClick.onClick(v);
            });
            footer.addView(b, lp);
            return this;
        }

        public CustomDialog addDangerButton(Context ctx, String label, View.OnClickListener onClick) {
            footer.setVisibility(View.VISIBLE);
            Button b = dangerButton(ctx, theme, label);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.setMargins(theme.dp(8), 0, 0, 0);
            b.setOnClickListener(v -> {
                if (onClick != null) onClick.onClick(v);
            });
            footer.addView(b, lp);
            return this;
        }

        public CustomDialog setMaxHeight(Activity activity, float heightFraction) {
            Window w = dialog.getWindow();
            if (w != null) {
                int h = (int) (activity.getResources().getDisplayMetrics().heightPixels * heightFraction);
                int sw = (int) (activity.getResources().getDisplayMetrics().widthPixels * 0.94f);
                w.setLayout(sw, h);
            }
            return this;
        }

        public CustomDialog setCancelableFlag(boolean flag) {
            dialog.setCancelable(flag);
            return this;
        }

        public void show() {
            dialog.show();
        }

        public void dismiss() {
            if (dialog.isShowing()) dialog.dismiss();
        }
    }

    /**
     * Custom rounded action sheet / item list dialog.
     */
    public static CustomDialog showMenuSheet(Activity activity, ThemeManager theme, String title, String subtitle, String[] items, OnItemClick listener) {
        CustomDialog dlg = new CustomDialog(activity, theme, title, subtitle);
        for (int i = 0; i < items.length; i++) {
            final int idx = i;
            TextView row = new TextView(activity);
            row.setText(items[i]);
            row.setTextColor(theme.textPrimary());
            row.setTextSize(TypedValue.COMPLEX_UNIT_SP, theme.sp(13));
            row.setBackground(pressable(theme, theme.inputBg(), theme.border(), 10));
            row.setPadding(theme.dp(14), theme.dp(12), theme.dp(14), theme.dp(12));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.setMargins(0, 0, 0, theme.dp(7));
            row.setOnClickListener(v -> {
                dlg.dismiss();
                if (listener != null) listener.onClick(idx);
            });
            dlg.body.addView(row, lp);
        }
        dlg.show();
        return dlg;
    }

    public static void showConfirm(Activity activity, ThemeManager theme, String title, String msg, String confirmLabel, boolean isDanger, Runnable onConfirm) {
        CustomDialog dlg = new CustomDialog(activity, theme, title, null);
        dlg.setMessage(activity, msg);
        dlg.addSecondaryButton(activity, "Cancel", v -> dlg.dismiss());
        if (isDanger) {
            dlg.addDangerButton(activity, confirmLabel, v -> {
                dlg.dismiss();
                if (onConfirm != null) onConfirm.run();
            });
        } else {
            dlg.addPrimaryButton(activity, confirmLabel, v -> {
                dlg.dismiss();
                if (onConfirm != null) onConfirm.run();
            });
        }
        dlg.show();
    }

    public static LinearLayout statTile(Context ctx, ThemeManager theme, String label, String value, int valueColor) {
        LinearLayout ll = new LinearLayout(ctx);
        ll.setOrientation(LinearLayout.VERTICAL);
        ll.setBackground(theme.rounded(theme.inputBg(), theme.border(), 10));
        ll.setPadding(theme.dp(10), theme.dp(8), theme.dp(10), theme.dp(8));

        TextView k = new TextView(ctx);
        k.setText(label);
        k.setTextColor(theme.textSecondary());
        k.setTextSize(TypedValue.COMPLEX_UNIT_SP, theme.sp(10));

        TextView v = new TextView(ctx);
        v.setText(value);
        v.setTextColor(valueColor);
        v.setTextSize(TypedValue.COMPLEX_UNIT_SP, theme.sp(15));
        v.setTypeface(null, Typeface.BOLD);
        v.setPadding(0, theme.dp(2), 0, 0);

        ll.addView(k);
        ll.addView(v);
        return ll;
    }

    public static LinearLayout statRow(Context ctx, ThemeManager theme, LinearLayout left, LinearLayout right) {
        LinearLayout row = new LinearLayout(ctx);
        row.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams lp1 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        lp1.setMargins(0, 0, theme.dp(6), theme.dp(8));
        LinearLayout.LayoutParams lp2 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        lp2.setMargins(theme.dp(6), 0, 0, theme.dp(8));
        row.addView(left, lp1);
        row.addView(right, lp2);
        return row;
    }

    public static class BarChartView extends View {
        private final ThemeManager theme;
        private final List<Map.Entry<String, Integer>> items = new ArrayList<>();
        private final Paint paintBar = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint paintBg = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint paintText = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint paintVal = new Paint(Paint.ANTI_ALIAS_FLAG);
        private int maxVal = 1;

        public BarChartView(Context ctx, ThemeManager theme, Map<String, Integer> data, int barColor) {
            super(ctx);
            this.theme = theme;
            if (data != null) {
                items.addAll(data.entrySet());
                Collections.sort(items, (a, b) -> Integer.compare(b.getValue(), a.getValue()));
                if (items.size() > 8) items.subList(8, items.size()).clear();
                for (Map.Entry<String, Integer> e : items) {
                    if (e.getValue() > maxVal) maxVal = e.getValue();
                }
            }
            paintBar.setColor(barColor);
            paintBg.setColor(theme.inputBg());
            paintText.setColor(theme.textPrimary());
            paintText.setTextSize(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, 11, getResources().getDisplayMetrics()));
            paintVal.setColor(theme.textSecondary());
            paintVal.setTextSize(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, 11, getResources().getDisplayMetrics()));
            paintVal.setTextAlign(Paint.Align.RIGHT);
        }

        @Override
        protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
            int rowH = theme.dpRaw(26);
            int h = Math.max(rowH, items.size() * rowH + theme.dpRaw(8));
            setMeasuredDimension(MeasureSpec.getSize(widthMeasureSpec), h);
        }

        @Override
        protected void onDraw(Canvas canvas) {
            if (items.isEmpty()) {
                canvas.drawText("No data yet", theme.dpRaw(4), theme.dpRaw(18), paintVal);
                return;
            }
            int w = getWidth();
            int rowH = theme.dpRaw(26);
            int barLeft = (int) (w * 0.34f);
            int barRight = w - theme.dpRaw(44);
            int barW = Math.max(20, barRight - barLeft);

            for (int i = 0; i < items.size(); i++) {
                Map.Entry<String, Integer> e = items.get(i);
                int y = i * rowH;
                String label = e.getKey().length() > 18 ? e.getKey().substring(0, 17) + "…" : e.getKey();
                canvas.drawText(label, 0, y + theme.dpRaw(16), paintText);
                canvas.drawRoundRect(new RectF(barLeft, y + theme.dpRaw(6), barRight, y + theme.dpRaw(18)), 6, 6, paintBg);
                float frac = Math.max(0.03f, e.getValue() / (float) maxVal);
                canvas.drawRoundRect(new RectF(barLeft, y + theme.dpRaw(6), barLeft + barW * frac, y + theme.dpRaw(18)), 6, 6, paintBar);
                canvas.drawText(String.valueOf(e.getValue()), w - theme.dpRaw(2), y + theme.dpRaw(16), paintVal);
            }
        }
    }

    public static class WaterfallView extends View {
        private final ThemeManager theme;
        private final List<HarAnalyzer.AnalyzedEntry> entries;
        private final long maxEnd;
        private final Paint paintText = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint paintBar = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint paintTrack = new Paint(Paint.ANTI_ALIAS_FLAG);

        public WaterfallView(Context ctx, ThemeManager theme, List<HarAnalyzer.AnalyzedEntry> list) {
            super(ctx);
            this.theme = theme;
            this.entries = list.size() > 40 ? list.subList(0, 40) : list;
            long end = 1;
            for (HarAnalyzer.AnalyzedEntry ae : this.entries) {
                long e = ae.startOffsetMs + Math.max(10, ae.durationMs);
                if (e > end) end = e;
            }
            this.maxEnd = end;
            paintText.setColor(theme.textPrimary());
            paintText.setTextSize(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, 10, getResources().getDisplayMetrics()));
            paintTrack.setColor(theme.inputBg());
        }

        @Override
        protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
            int rowH = theme.dpRaw(22);
            int h = Math.max(rowH, entries.size() * rowH + theme.dpRaw(8));
            setMeasuredDimension(MeasureSpec.getSize(widthMeasureSpec), h);
        }

        @Override
        protected void onDraw(Canvas canvas) {
            int w = getWidth();
            int rowH = theme.dpRaw(22);
            int left = (int) (w * 0.35f);
            int trackW = Math.max(40, w - left - theme.dpRaw(8));

            for (int i = 0; i < entries.size(); i++) {
                HarAnalyzer.AnalyzedEntry ae = entries.get(i);
                int y = i * rowH;
                String name = ae.domain.isEmpty() ? ae.url : ae.domain;
                if (name.length() > 16) name = name.substring(0, 15) + "…";
                canvas.drawText(ae.status + " " + name, 0, y + theme.dpRaw(14), paintText);
                canvas.drawRoundRect(new RectF(left, y + theme.dpRaw(5), left + trackW, y + theme.dpRaw(15)), 4, 4, paintTrack);

                float x1 = left + (ae.startOffsetMs / (float) maxEnd) * trackW;
                float bw = Math.max(theme.dpRaw(4), (Math.max(10, ae.durationMs) / (float) maxEnd) * trackW);
                float x2 = Math.min(left + trackW, x1 + bw);
                paintBar.setColor(theme.statusColor(ae.status));
                canvas.drawRoundRect(new RectF(x1, y + theme.dpRaw(5), x2, y + theme.dpRaw(15)), 4, 4, paintBar);
            }
        }
    }
}
