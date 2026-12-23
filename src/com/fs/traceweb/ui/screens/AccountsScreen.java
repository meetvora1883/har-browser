package com.fs.traceweb.ui.screens;

import android.app.Activity;
import android.graphics.Color;
import android.graphics.Typeface;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.ViewGroup;
import android.webkit.CookieManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import com.fs.traceweb.app.AppContainer;
import com.fs.traceweb.data.AccountManager;
import com.fs.traceweb.ui.components.UiComponents;

import java.util.List;

public class AccountsScreen {
    public static final String GOOGLE_SIGN_IN_URL = "https://accounts.google.com/AddSession";
    public static final String GOOGLE_ACCOUNT_URL = "https://myaccount.google.com/";

    public interface Callbacks {
        void onOpenUrl(String url);
        void onAccountChanged();
    }

    public static void show(Activity activity, AppContainer app, Callbacks cb) {
        List<AccountManager.GoogleAccount> list = app.accounts.getAccounts();
        AccountManager.GoogleAccount active = app.accounts.getActiveAccount();

        UiComponents.CustomDialog dlg = new UiComponents.CustomDialog(
                activity, app.theme, "Google Accounts", "Saved profiles & browser sign-in");
        dlg.setMaxHeight(activity, 0.82f);

        // Active account highlight card
        if (active != null) {
            LinearLayout activeCard = new LinearLayout(activity);
            activeCard.setOrientation(LinearLayout.HORIZONTAL);
            activeCard.setGravity(Gravity.CENTER_VERTICAL);
            activeCard.setBackground(app.theme.rounded(app.theme.inputBg(), active.getColor(), 14));
            activeCard.setPadding(app.theme.dp(12), app.theme.dp(12), app.theme.dp(12), app.theme.dp(12));
            LinearLayout.LayoutParams acLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            acLp.setMargins(0, 0, 0, app.theme.dp(12));

            TextView avatar = new TextView(activity);
            avatar.setText(active.getInitial());
            avatar.setTextColor(Color.WHITE);
            avatar.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
            avatar.setTypeface(null, Typeface.BOLD);
            avatar.setGravity(Gravity.CENTER);
            avatar.setBackground(app.theme.pillDrawable(active.getColor()));
            LinearLayout.LayoutParams avLp = new LinearLayout.LayoutParams(app.theme.dp(42), app.theme.dp(42));
            avLp.setMargins(0, 0, app.theme.dp(12), 0);
            activeCard.addView(avatar, avLp);

            LinearLayout info = new LinearLayout(activity);
            info.setOrientation(LinearLayout.VERTICAL);
            TextView nameTv = new TextView(activity);
            nameTv.setText(active.displayName);
            nameTv.setTextColor(app.theme.textPrimary());
            nameTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, app.theme.sp(14));
            nameTv.setTypeface(null, Typeface.BOLD);
            TextView emailTv = UiComponents.subtext(activity, app.theme, active.email + "\nActive Profile");
            info.addView(nameTv);
            info.addView(emailTv);
            activeCard.addView(info, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            Button manageBtn = UiComponents.secondaryButton(activity, app.theme, "Manage");
            manageBtn.setOnClickListener(v -> {
                dlg.dismiss();
                cb.onOpenUrl(GOOGLE_ACCOUNT_URL);
            });
            activeCard.addView(manageBtn);
            dlg.body.addView(activeCard, acLp);
        } else {
            dlg.setMessage(activity, "No Google ID saved yet. Add your Google email to keep your profile handy like Chrome, and sign in directly on accounts.google.com (passwords are never stored by TraceWeb Pro).");
        }

        // Saved accounts list
        if (!list.isEmpty()) {
            dlg.body.addView(UiComponents.heading(activity, app.theme, "Saved Google IDs (" + list.size() + ")"));
            for (AccountManager.GoogleAccount acc : list) {
                LinearLayout row = new LinearLayout(activity);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setBackground(UiComponents.pressable(app.theme, app.theme.inputBg(),
                        acc.active ? acc.getColor() : app.theme.border(), 12));
                row.setPadding(app.theme.dp(10), app.theme.dp(10), app.theme.dp(10), app.theme.dp(10));
                LinearLayout.LayoutParams rLp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                rLp.setMargins(0, 0, 0, app.theme.dp(8));

                TextView av = new TextView(activity);
                av.setText(acc.getInitial());
                av.setTextColor(Color.WHITE);
                av.setTypeface(null, Typeface.BOLD);
                av.setGravity(Gravity.CENTER);
                av.setBackground(app.theme.pillDrawable(acc.getColor()));
                LinearLayout.LayoutParams avLp = new LinearLayout.LayoutParams(app.theme.dp(34), app.theme.dp(34));
                avLp.setMargins(0, 0, app.theme.dp(10), 0);
                row.addView(av, avLp);

                LinearLayout col = new LinearLayout(activity);
                col.setOrientation(LinearLayout.VERTICAL);
                TextView nTv = new TextView(activity);
                nTv.setText(acc.displayName + (acc.active ? "  ●" : ""));
                nTv.setTextColor(app.theme.textPrimary());
                nTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, app.theme.sp(13));
                nTv.setTypeface(null, acc.active ? Typeface.BOLD : Typeface.NORMAL);
                col.addView(nTv);
                col.addView(UiComponents.subtext(activity, app.theme, acc.email));
                row.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

                row.setOnClickListener(v -> showAccountActions(activity, app, acc, () -> {
                    dlg.dismiss();
                    cb.onAccountChanged();
                    show(activity, app, cb);
                }, cb));
                dlg.body.addView(row, rLp);
            }
        }

        dlg.addSecondaryButton(activity, "Sign In Google", v -> {
            dlg.dismiss();
            cb.onOpenUrl(GOOGLE_SIGN_IN_URL);
        });
        dlg.addPrimaryButton(activity, "+ Add Google ID", v -> {
            dlg.dismiss();
            showAddDialog(activity, app, cb);
        });
        dlg.show();
    }

    private static void showAddDialog(Activity activity, AppContainer app, Callbacks cb) {
        UiComponents.CustomDialog dlg = new UiComponents.CustomDialog(
                activity, app.theme, "Add Google ID", "Saved locally • No password stored");

        dlg.body.addView(UiComponents.subtext(activity, app.theme, "Google Email / ID:"));
        EditText etEmail = UiComponents.styledInput(activity, app.theme, "name@gmail.com", "");
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, app.theme.dp(4), 0, app.theme.dp(10));
        dlg.body.addView(etEmail, lp);

        dlg.body.addView(UiComponents.subtext(activity, app.theme, "Display Name (optional):"));
        EditText etName = UiComponents.styledInput(activity, app.theme, "e.g. Meet Patel", "");
        dlg.body.addView(etName, lp);

        dlg.body.addView(UiComponents.subtext(activity, app.theme, "Profile Color:"));
        final int[] colorIdx = {0};
        HorizontalScrollView hs = new HorizontalScrollView(activity);
        hs.setHorizontalScrollBarEnabled(false);
        LinearLayout cRow = new LinearLayout(activity);
        cRow.setPadding(0, app.theme.dp(6), 0, app.theme.dp(10));
        Button[] cBtns = new Button[AccountManager.AVATAR_COLORS.length];
        for (int i = 0; i < AccountManager.AVATAR_COLORS.length; i++) {
            final int ci = i;
            Button b = new Button(activity);
            b.setText("●");
            b.setStateListAnimator(null);
            b.setTextColor(Color.WHITE);
            b.setBackground(UiComponents.pressable(app.theme, AccountManager.AVATAR_COLORS[i], ci == 0 ? Color.WHITE : Color.TRANSPARENT, 99));
            b.setMinimumWidth(app.theme.dp(34));
            b.setMinWidth(app.theme.dp(34));
            b.setMinimumHeight(app.theme.dp(34));
            b.setMinHeight(app.theme.dp(34));
            b.setOnClickListener(v -> {
                colorIdx[0] = ci;
                for (int j = 0; j < cBtns.length; j++) {
                    cBtns[j].setBackground(UiComponents.pressable(app.theme, AccountManager.AVATAR_COLORS[j], j == ci ? Color.WHITE : Color.TRANSPARENT, 99));
                }
            });
            cBtns[i] = b;
            LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(app.theme.dp(36), app.theme.dp(36));
            cp.setMargins(0, 0, app.theme.dp(6), 0);
            cRow.addView(b, cp);
        }
        hs.addView(cRow);
        dlg.body.addView(hs);

        UiComponents.CustomToggleRow tSignIn = new UiComponents.CustomToggleRow(
                activity, app.theme, "Open Google Sign-In after saving", true);
        dlg.body.addView(tSignIn.view);

        dlg.addSecondaryButton(activity, "Cancel", v -> dlg.dismiss());
        dlg.addPrimaryButton(activity, "Save Google ID", v -> {
            String email = etEmail.getText().toString().trim();
            if (email.isEmpty() || !email.contains("@")) {
                Toast.makeText(activity, "Enter a valid Google email ID.", Toast.LENGTH_SHORT).show();
                return;
            }
            app.accounts.addAccount(email, etName.getText().toString().trim(), colorIdx[0]);
            cb.onAccountChanged();
            dlg.dismiss();
            Toast.makeText(activity, "Saved " + email, Toast.LENGTH_SHORT).show();
            if (tSignIn.isChecked()) {
                cb.onOpenUrl(GOOGLE_SIGN_IN_URL + "?Email=" + android.net.Uri.encode(email));
            }
        });
        dlg.show();
    }

    private static void showAccountActions(Activity activity, AppContainer app, AccountManager.GoogleAccount acc, Runnable refresh, Callbacks cb) {
        String[] acts = {
                "Set as Active Profile",
                "Open Google Account",
                "Sign In / Re-authenticate",
                "Edit Name / Color",
                "Sign Out & Clear Google Cookies",
                "Remove Saved ID"
        };
        UiComponents.showMenuSheet(activity, app.theme, acc.displayName, acc.email, acts, idx -> {
            switch (idx) {
                case 0:
                    app.accounts.setActive(acc);
                    Toast.makeText(activity, "Switched to " + acc.displayName, Toast.LENGTH_SHORT).show();
                    refresh.run();
                    break;
                case 1:
                    app.accounts.setActive(acc);
                    cb.onAccountChanged();
                    cb.onOpenUrl(GOOGLE_ACCOUNT_URL);
                    break;
                case 2:
                    app.accounts.setActive(acc);
                    cb.onAccountChanged();
                    cb.onOpenUrl(GOOGLE_SIGN_IN_URL + "?Email=" + android.net.Uri.encode(acc.email));
                    break;
                case 3:
                    showEditDialog(activity, app, acc, refresh);
                    break;
                case 4:
                    UiComponents.showConfirm(activity, app.theme, "Sign Out of Google?",
                            "Clears saved browser cookies so you can sign in cleanly again.", "Sign Out", true, () -> {
                                CookieManager.getInstance().removeAllCookies(null);
                                CookieManager.getInstance().flush();
                                Toast.makeText(activity, "Signed out (cookies cleared)", Toast.LENGTH_SHORT).show();
                                refresh.run();
                            });
                    break;
                case 5:
                    UiComponents.showConfirm(activity, app.theme, "Remove Google ID?",
                            "Remove " + acc.email + " from saved profiles?", "Remove", true, () -> {
                                app.accounts.removeAccount(acc);
                                Toast.makeText(activity, "Removed " + acc.email, Toast.LENGTH_SHORT).show();
                                refresh.run();
                            });
                    break;
            }
        });
    }

    private static void showEditDialog(Activity activity, AppContainer app, AccountManager.GoogleAccount acc, Runnable refresh) {
        UiComponents.CustomDialog dlg = new UiComponents.CustomDialog(activity, app.theme, "Edit Profile", acc.email);
        EditText etName = UiComponents.styledInput(activity, app.theme, "Display Name", acc.displayName);
        dlg.body.addView(etName);
        dlg.addSecondaryButton(activity, "Cancel", v -> dlg.dismiss());
        dlg.addPrimaryButton(activity, "Save", v -> {
            app.accounts.updateAccount(acc, etName.getText().toString().trim(), acc.colorIndex);
            dlg.dismiss();
            refresh.run();
        });
        dlg.show();
    }
}
