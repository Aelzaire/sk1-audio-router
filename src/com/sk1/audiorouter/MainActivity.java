package com.sk1.audiorouter;

import android.accessibilityservice.AccessibilityServiceInfo;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Color;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.StateListDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.accessibility.AccessibilityManager;
import android.widget.BaseAdapter;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class MainActivity extends Activity {

    private final Handler handler = new Handler(Looper.getMainLooper());
    private TextView statusService, statusRoot, statusOutput, statusApp, statusProfile, statusError;
    private TextView btnEnableService, btnAuto, btnNotices;
    private TextView btnSchedule, btnStart, btnEnd;
    private TextView btnTestOpt, btnTestHdmi, btnTestBoth;
    private TextView tabDay, tabNight, btnDefault, btnCopy, listHint, surroundNote;
    private ListView list;
    private AppAdapter adapter;
    private Boolean rootOk = null;
    private String profile = Router.DAY;

    private final Runnable ticker = new Runnable() {
        @Override public void run() {
            refreshStatus();
            handler.postDelayed(this, 1500);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().getDecorView().setBackgroundColor(Ui.BG);
        profile = Router.activeProfile(this);   // open on the tab that's in effect right now
        setContentView(buildUi());
        loadApps();
        Router.checkRoot((ok, changed, m) -> { rootOk = ok; refreshStatus(); });
        btnEnableService.requestFocus();
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshAll();
        handler.post(ticker);
    }

    @Override
    protected void onPause() {
        handler.removeCallbacks(ticker);
        super.onPause();
    }

    // ---- layout -----------------------------------------------------------

    private View buildUi() {
        boolean wide = getResources().getDisplayMetrics().widthPixels
                > getResources().getDisplayMetrics().heightPixels;

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(wide ? LinearLayout.HORIZONTAL : LinearLayout.VERTICAL);
        root.setPadding(dp(32), dp(24), dp(32), dp(24));
        root.setBackgroundColor(Ui.BG);

        // ---- left: status and settings
        ScrollView leftScroll = new ScrollView(this);
        leftScroll.setFillViewport(true);
        LinearLayout left = Ui.panel(this);
        leftScroll.addView(left);

        left.addView(Ui.text(this, "Audio Router", 28, Ui.TEXT, true));
        TextView sub = Ui.text(this, "Switches between your HDMI and optical outputs based on the app in front.", 14, Ui.MUTED, false);
        sub.setPadding(0, dp(4), 0, dp(8));
        left.addView(sub);

        left.addView(Ui.section(this, "Status"));
        statusService = Ui.text(this, "", 16, Ui.TEXT, false);
        statusRoot = Ui.text(this, "", 16, Ui.TEXT, false);
        statusOutput = Ui.text(this, "", 16, Ui.TEXT, false);
        statusOutput.setCompoundDrawablePadding(dp(10));
        statusApp = Ui.text(this, "", 16, Ui.TEXT, false);
        statusProfile = Ui.text(this, "", 16, Ui.TEXT, false);
        statusError = Ui.text(this, "", 13, Ui.C_BAD, false);
        left.addView(statusService);
        left.addView(statusRoot);
        left.addView(statusOutput);
        left.addView(statusApp);
        left.addView(statusProfile);
        left.addView(statusError);

        btnEnableService = Ui.button(this, "Turn on background service", v -> {
            btnEnableService.setText("Turning on…");
            Router.enableService(this, (ok, c, m) -> {
                btnEnableService.setText("Turn on background service");
                refreshStatus();
            });
        });
        left.addView(btnEnableService);

        left.addView(Ui.section(this, "Settings"));
        btnAuto = Ui.button(this, "", v -> {
            boolean on = !Router.isEnabled(this);
            Router.setEnabled(this, on);
            // When switching off, unmute everything rather than leave something stuck muted.
            if (!on) Router.request(this, Router.BOTH, true, null);
            refreshStatus();
        });
        left.addView(btnAuto);
        btnNotices = Ui.button(this, "", v -> {
            Router.setShowNotices(this, !Router.showNotices(this));
            refreshStatus();
        });
        left.addView(btnNotices);
        left.addView(Ui.button(this, "Outputs, icons & presets…",
                v -> startActivity(new Intent(this, OutputsActivity.class))));
        left.addView(Ui.button(this, "Diagnostics & tools…",
                v -> startActivity(new Intent(this, DiagnosticsActivity.class))));

        left.addView(Ui.section(this, "Night schedule"));
        btnSchedule = Ui.button(this, "", v -> {
            Router.setScheduleOn(this, !Router.scheduleOn(this));
            refreshAll();
        });
        left.addView(btnSchedule);
        btnStart = Ui.button(this, "", v -> pickTime(true));
        btnEnd = Ui.button(this, "", v -> pickTime(false));
        left.addView(btnStart);
        left.addView(btnEnd);

        left.addView(Ui.section(this, "Switch now (test)"));
        btnTestOpt = Ui.button(this, "", v -> manual(Router.OPTICAL));
        btnTestHdmi = Ui.button(this, "", v -> manual(Router.HDMI));
        btnTestBoth = Ui.button(this, "", v -> manual(Router.BOTH));
        left.addView(btnTestOpt);
        left.addView(btnTestHdmi);
        left.addView(btnTestBoth);

        surroundNote = Ui.text(this, "", 13, Ui.MUTED, false);
        surroundNote.setPadding(0, dp(12), 0, 0);
        left.addView(surroundNote);

        // ---- right: app picker
        LinearLayout right = Ui.panel(this);

        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        TextView appsTitle = Ui.text(this, "Apps", 22, Ui.TEXT, true);
        header.addView(appsTitle, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        tabDay = tab("☀️  Day", Router.DAY);
        tabNight = tab("🌙  Night", Router.NIGHT);
        header.addView(tabDay);
        header.addView(tabNight);
        right.addView(header);

        listHint = Ui.text(this, "", 14, Ui.MUTED, false);
        listHint.setPadding(0, dp(6), 0, dp(6));
        right.addView(listHint);

        LinearLayout defRow = new LinearLayout(this);
        defRow.setOrientation(LinearLayout.HORIZONTAL);
        btnDefault = Ui.button(this, "", v -> {
            Router.setDefault(this, profile, Router.nextDefault(Router.getDefault(this, profile)));
            refreshAll();
        });
        btnCopy = Ui.button(this, "Copy Day → Night", v -> confirmCopy());
        LinearLayout.LayoutParams dl = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
        dl.setMargins(0, dp(4), dp(8), dp(4));
        defRow.addView(btnDefault, dl);
        LinearLayout.LayoutParams cl = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cl.setMargins(0, dp(4), 0, dp(4));
        defRow.addView(btnCopy, cl);
        right.addView(defRow);

        list = new ListView(this);
        list.setDivider(null);
        list.setSelector(Ui.focusHighlight(this));
        list.setDrawSelectorOnTop(false);
        list.setItemsCanFocus(false);
        list.setFocusable(true);
        list.setOnItemClickListener((parent, view, position, id) -> {
            AppEntry a = adapter.entry(position);
            Router.setAppMode(this, profile, a.pkg, Router.nextMode(Router.getAppMode(this, profile, a.pkg)));
            adapter.notifyDataSetChanged();
        });
        TextView loading = Ui.text(this, "Loading apps…", 16, Ui.MUTED, false);
        list.setEmptyView(loading);
        right.addView(loading);
        LinearLayout.LayoutParams ll = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1);
        ll.setMargins(0, dp(6), 0, 0);
        right.addView(list, ll);

        if (wide) {
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 2);
            lp.setMargins(0, 0, dp(24), 0);
            root.addView(leftScroll, lp);
            root.addView(right, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 3));
        } else {
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 2);
            lp.setMargins(0, 0, 0, dp(16));
            root.addView(leftScroll, lp);
            root.addView(right, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 3));
        }
        return root;
    }

    private TextView tab(String label, String p) {
        TextView t = Ui.text(this, label, 16, Ui.TEXT, true);
        t.setFocusable(true);
        t.setClickable(true);
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(20), dp(10), dp(20), dp(10));
        t.setOnClickListener(v -> {
            profile = p;
            refreshAll();
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(dp(8), 0, 0, 0);
        t.setLayoutParams(lp);
        return t;
    }

    private void manual(String mode) {
        Router.request(this, mode, true, (ok, changed, m) -> refreshStatus());
    }

    private void confirmCopy() {
        new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle("Copy Day to Night?")
                .setMessage("This replaces every Night choice with the Day choices.")
                .setPositiveButton("Copy", (d, w) -> { Router.copyDayToNight(this); refreshAll(); })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void pickTime(final boolean start) {
        final String[] labels = new String[96];
        int current = start ? Router.nightStart(this) : Router.nightEnd(this);
        int checked = 0;
        for (int i = 0; i < 96; i++) {
            labels[i] = Router.formatTime(i * 15);
            if (i * 15 == current) checked = i;
        }
        new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle(start ? "Night starts at" : "Night ends at")
                .setSingleChoiceItems(labels, checked, (d, which) -> {
                    if (start) Router.setNightStart(this, which * 15);
                    else Router.setNightEnd(this, which * 15);
                    d.dismiss();
                    refreshAll();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    // ---- status -----------------------------------------------------------

    private boolean serviceEnabled() {
        if (RouterService.running) return true;
        try {
            AccessibilityManager am = (AccessibilityManager) getSystemService(Context.ACCESSIBILITY_SERVICE);
            for (AccessibilityServiceInfo info :
                    am.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)) {
                if (info.getId() != null && info.getId().startsWith(getPackageName() + "/")) return true;
            }
        } catch (Exception e) {
        }
        return false;
    }

    private void refreshAll() {
        refreshStatus();
        refreshPicker();
        if (adapter != null) adapter.notifyDataSetChanged();
    }

    private void refreshStatus() {
        boolean svc = serviceEnabled();
        statusService.setText(dot(svc) + "  Background service: " + (svc ? "running" : "off"));
        btnEnableService.setVisibility(svc ? View.GONE : View.VISIBLE);

        String rootText = rootOk == null ? "checking…" : rootOk ? "granted" : "not available";
        statusRoot.setText(dot(rootOk != null && rootOk) + "  Root access: " + rootText);

        String applied = Router.getAppliedMode(this);
        statusOutput.setText("Now playing on:  " + (applied == null ? "—" : Router.label(this, applied)));
        Ui.icon(statusOutput, applied == null ? null : Icons.forMode(this, applied, 22));

        String last = Router.lastPackage;
        statusApp.setText("•  App in front: " + (last == null || last.isEmpty() ? "—" : appName(last)));

        if (Router.scheduleOn(this)) {
            boolean night = Router.isNight(this);
            statusProfile.setText(night
                    ? "🌙  Night profile until " + Router.formatTime(Router.nightEnd(this))
                    : "☀️  Day profile until " + Router.formatTime(Router.nightStart(this)));
        } else {
            statusProfile.setText("☀️  Day profile (night schedule off)");
        }

        String err = Router.lastError;
        if (rootOk != null && !rootOk) {
            err = "Turn on root in Settings → Ugoos Settings → Root, then reopen this app.";
        }
        statusError.setText(err == null ? "" : err);
        statusError.setVisibility(err == null || err.isEmpty() ? View.GONE : View.VISIBLE);

        btnAuto.setText("Auto-switching:  " + (Router.isEnabled(this) ? "On" : "Off"));
        btnNotices.setText("On-screen notice when switching:  " + (Router.showNotices(this) ? "On" : "Off"));
        btnSchedule.setText("Night schedule:  " + (Router.scheduleOn(this) ? "On" : "Off"));
        btnStart.setText("Night starts:  " + Router.formatTime(Router.nightStart(this)));
        btnEnd.setText("Night ends:  " + Router.formatTime(Router.nightEnd(this)));

        btnTestOpt.setText(Router.label(this, Router.OPTICAL) + " only");
        Ui.icon(btnTestOpt, Icons.forMode(this, Router.OPTICAL, 24));
        btnTestHdmi.setText(Router.label(this, Router.HDMI) + " only");
        Ui.icon(btnTestHdmi, Icons.forMode(this, Router.HDMI, 24));
        btnTestBoth.setText(Router.label(this, Router.BOTH));
        Ui.icon(btnTestBoth, Icons.forMode(this, Router.BOTH, 24));

        String s = Router.speakerSurround(this);
        String sName = "0".equals(s) ? "Automatic" : "3".equals(s) ? "Manual" : "2".equals(s) ? "Always" : "value " + s;
        String opt = Router.opticalName(this);
        surroundNote.setText((Router.opticalStereoOnly(this)
                ? opt + " only: HDMI muted, surround set to None so optical gets stereo.\n"
                : opt + " only: HDMI muted.\n")
                + Router.hdmiName(this) + " only: optical muted.  Both: nothing muted.\n"
                + "Normal surround setting: " + sName + ".");
    }

    private void refreshPicker() {
        boolean night = Router.NIGHT.equals(profile);
        styleTab(tabDay, !night);
        styleTab(tabNight, night);
        btnCopy.setVisibility(night ? View.VISIBLE : View.GONE);

        String def = Router.getDefault(this, profile);
        btnDefault.setText("Apps not set here use:  " + Router.label(this, def));
        Ui.icon(btnDefault, Icons.forMode(this, def, 22));

        String cycle = "Default → " + Router.label(this, Router.OPTICAL) + " → "
                + Router.label(this, Router.HDMI) + " → Both";
        String when;
        if (!night) {
            when = Router.scheduleOn(this)
                    ? "Day profile: used from " + Router.formatTime(Router.nightEnd(this)) + " to " + Router.formatTime(Router.nightStart(this)) + "."
                    : "Day profile: used all the time while the night schedule is off.";
        } else {
            when = Router.scheduleOn(this)
                    ? "Night profile: used from " + Router.formatTime(Router.nightStart(this)) + " to " + Router.formatTime(Router.nightEnd(this)) + "."
                    : "Night profile: not used until you turn on the night schedule.";
        }
        listHint.setText(when + "\nSelect an app to change it:  " + cycle);
    }

    private void styleTab(TextView t, boolean selected) {
        StateListDrawable s = Ui.buttonBg(this, selected ? Ui.SELECTED : Ui.BUTTON);
        t.setBackground(s);
        t.setTextColor(selected ? Color.WHITE : Ui.MUTED);
    }

    private static String dot(boolean ok) { return ok ? "🟢" : "⚪"; }

    // ---- app list ---------------------------------------------------------

    static final class AppEntry {
        final String pkg, name;
        Drawable icon;
        AppEntry(String pkg, String name) { this.pkg = pkg; this.name = name; }
    }

    private final Map<String, String> names = new HashMap<>();

    private String appName(String pkg) {
        String n = names.get(pkg);
        return n != null ? n : pkg;
    }

    private void loadApps() {
        new Thread(() -> {
            PackageManager pm = getPackageManager();
            Map<String, AppEntry> found = new HashMap<>();
            for (String cat : new String[]{Intent.CATEGORY_LAUNCHER, Intent.CATEGORY_LEANBACK_LAUNCHER}) {
                Intent i = new Intent(Intent.ACTION_MAIN).addCategory(cat);
                for (ResolveInfo ri : pm.queryIntentActivities(i, 0)) {
                    String pkg = ri.activityInfo.packageName;
                    if (pkg.equals(getPackageName()) || found.containsKey(pkg)) continue;
                    AppEntry a = new AppEntry(pkg, String.valueOf(ri.loadLabel(pm)));
                    try { a.icon = pm.getApplicationIcon(pkg); } catch (Exception e) { a.icon = null; }
                    found.put(pkg, a);
                }
            }
            final List<AppEntry> apps = new ArrayList<>(found.values());
            // Apps with a choice (in either profile) first, then alphabetical.
            // Sorted once so rows don't jump while editing.
            Collections.sort(apps, (x, y) -> {
                boolean xs = Router.getAppMode(this, Router.DAY, x.pkg) != null || Router.getAppMode(this, Router.NIGHT, x.pkg) != null;
                boolean ys = Router.getAppMode(this, Router.DAY, y.pkg) != null || Router.getAppMode(this, Router.NIGHT, y.pkg) != null;
                if (xs != ys) return xs ? -1 : 1;
                return x.name.compareToIgnoreCase(y.name);
            });
            handler.post(() -> {
                for (AppEntry a : apps) names.put(a.pkg, a.name);
                adapter = new AppAdapter(this, apps);
                list.setAdapter(adapter);
                refreshAll();
            });
        }).start();
    }

    private static final class AppAdapter extends BaseAdapter {
        private final MainActivity act;
        private final List<AppEntry> apps;
        AppAdapter(MainActivity act, List<AppEntry> apps) { this.act = act; this.apps = apps; }

        @Override public int getCount() { return apps.size(); }
        @Override public Object getItem(int p) { return apps.get(p); }
        AppEntry entry(int p) { return apps.get(p); }
        @Override public long getItemId(int p) { return p; }

        @Override
        public View getView(int position, View convert, ViewGroup parent) {
            LinearLayout row;
            ImageView icon;
            TextView name, chip;
            if (convert == null) {
                row = new LinearLayout(act);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setPadding(act.dp(12), act.dp(10), act.dp(12), act.dp(10));
                icon = new ImageView(act);
                icon.setScaleType(ImageView.ScaleType.FIT_CENTER);
                row.addView(icon, new LinearLayout.LayoutParams(act.dp(40), act.dp(40)));
                name = Ui.text(act, "", 18, Ui.TEXT, false);
                name.setPadding(act.dp(16), 0, act.dp(12), 0);
                name.setSingleLine(true);
                name.setEllipsize(TextUtils.TruncateAt.END);
                row.addView(name, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
                chip = Ui.text(act, "", 15, Color.WHITE, true);
                chip.setGravity(Gravity.CENTER_VERTICAL);
                chip.setSingleLine(true);
                chip.setEllipsize(TextUtils.TruncateAt.END);
                chip.setPadding(act.dp(12), act.dp(6), act.dp(16), act.dp(6));
                chip.setMinWidth(act.dp(170));
                chip.setMaxWidth(act.dp(320));
                chip.setCompoundDrawablePadding(act.dp(8));
                row.addView(chip);
                row.setTag(new View[]{icon, name, chip});
            } else {
                row = (LinearLayout) convert;
                View[] v = (View[]) row.getTag();
                icon = (ImageView) v[0];
                name = (TextView) v[1];
                chip = (TextView) v[2];
            }
            AppEntry a = apps.get(position);
            icon.setImageDrawable(a.icon);
            name.setText(a.name);
            String mode = Router.getAppMode(act, act.profile, a.pkg);
            if (mode != null) {
                chip.setText(Router.label(act, mode));
                Ui.icon(chip, Icons.forMode(act, mode, 20));
                chip.setBackground(Ui.rounded(act, Ui.modeColor(mode), 20));
            } else {
                chip.setText("Default (" + Router.label(act, Router.getDefault(act, act.profile)) + ")");
                Ui.icon(chip, null);
                chip.setBackground(Ui.rounded(act, Ui.C_DEF, 20));
            }
            return row;
        }
    }

    private int dp(float v) { return Ui.dp(this, v); }
}
