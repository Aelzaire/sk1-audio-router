package com.sk1.audiorouter;

import android.accessibilityservice.AccessibilityService;
import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.inputmethod.InputMethodInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.TextView;
import android.widget.Toast;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/** Watches which app is in front and the night schedule, and asks Router to switch outputs. */
public class RouterService extends AccessibilityService {

    static volatile boolean running = false;

    private final Handler main = new Handler(Looper.getMainLooper());
    private final Map<String, Boolean> activityCache = new HashMap<>();
    private final Map<String, Boolean> appCache = new HashMap<>();
    private final Set<String> ignored = new HashSet<>();
    private Boolean lastNight = null;

    private final Runnable scheduleTick = new Runnable() {
        @Override public void run() {
            boolean night = Router.isNight(RouterService.this);
            if (lastNight != null && night != lastNight) {
                String pkg = Router.lastPackage;
                if (pkg != null && !pkg.isEmpty()) handle(pkg, false, night ? "🌙 Night: " : "☀️ Day: ");
            }
            lastNight = night;
            main.postDelayed(this, 20_000);
        }
    };

    @Override
    protected void onServiceConnected() {
        super.onServiceConnected();
        running = true;
        ignored.clear();
        ignored.add(getPackageName());
        ignored.add("android");
        ignored.add("com.android.systemui");
        try {
            InputMethodManager imm = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
            for (InputMethodInfo info : imm.getInputMethodList()) ignored.add(info.getPackageName());
        } catch (Exception ignoredEx) {
        }
        syncToCurrentApp(0);
        // Android forgets the network ADB port on reboot, so put it back if it was turned on.
        if (Router.netAdbWanted(this)) Router.ensureNetAdb();
        main.removeCallbacks(scheduleTick);
        main.post(scheduleTick);
    }

    private void syncToCurrentApp(final int attempt) {
        main.postDelayed(() -> {
            String pkg = null;
            try {
                AccessibilityNodeInfo root = getRootInActiveWindow();
                if (root != null && root.getPackageName() != null) pkg = root.getPackageName().toString();
            } catch (Exception e) {
            }
            if (pkg != null && !ignored.contains(pkg) && isUserFacingApp(pkg)) {
                Router.lastPackage = pkg;
                if (Router.isEnabled(this)) Router.request(this, Router.effectiveMode(this, pkg), true, null);
            } else if (attempt < 5) {
                syncToCurrentApp(attempt + 1);
            }
        }, attempt == 0 ? 500 : 2000);
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent e) {
        if (e == null || e.getEventType() != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return;
        if (e.getPackageName() == null || e.getClassName() == null) return;
        String pkg = e.getPackageName().toString();
        String cls = e.getClassName().toString();
        if (ignored.contains(pkg)) return;
        // Only apps you can open (or the home screen), and only their real screens,
        // so permission popups, overlays and volume panels never cause a switch.
        if (!isUserFacingApp(pkg)) return;
        if (!isActivity(pkg, cls)) return;
        handle(pkg, false, "");
    }

    private boolean isUserFacingApp(String pkg) {
        Boolean cached = appCache.get(pkg);
        if (cached != null) return cached;
        PackageManager pm = getPackageManager();
        boolean result = false;
        try {
            result = pm.getLaunchIntentForPackage(pkg) != null
                    || pm.getLeanbackLaunchIntentForPackage(pkg) != null;
            if (!result) {
                Intent home = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME);
                for (ResolveInfo ri : pm.queryIntentActivities(home, 0)) {
                    if (pkg.equals(ri.activityInfo.packageName)) { result = true; break; }
                }
            }
        } catch (Exception e) {
            result = false;
        }
        appCache.put(pkg, result);
        return result;
    }

    private boolean isActivity(String pkg, String cls) {
        String key = pkg + "/" + cls;
        Boolean cached = activityCache.get(key);
        if (cached != null) return cached;
        boolean result;
        try {
            getPackageManager().getActivityInfo(new ComponentName(pkg, cls), 0);
            result = true;
        } catch (Exception ex) {
            result = false;
        }
        activityCache.put(key, result);
        return result;
    }

    private void handle(String pkg, boolean force, final String prefix) {
        Router.lastPackage = pkg;
        if (!Router.isEnabled(this)) return;
        String mode = Router.effectiveMode(this, pkg);
        Router.request(this, mode, force, (ok, changed, m) -> {
            if (!Router.showNotices(this)) return;
            if (ok && changed) show(m, prefix + Router.label(this, m));
            else if (!ok) show(null, "Audio Router: switch failed (root?)");
        });
    }

    // ---- on-screen notice -------------------------------------------------
    // Drawn as an accessibility overlay so it shows over video even where
    // the firmware hides regular toasts.

    private View notice;
    private final Runnable hideNotice = this::removeNotice;

    private void show(String mode, String text) {
        main.removeCallbacks(hideNotice);
        removeNotice();
        try {
            float d = getResources().getDisplayMetrics().density;
            TextView tv = new TextView(this);
            tv.setText(text);
            tv.setTextColor(Color.WHITE);
            tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 22);
            tv.setTypeface(Typeface.DEFAULT_BOLD);
            tv.setGravity(Gravity.CENTER_VERTICAL);
            tv.setPadding((int) (24 * d), (int) (14 * d), (int) (28 * d), (int) (14 * d));
            if (mode != null) {
                tv.setCompoundDrawables(Icons.forMode(this, mode, 30), null, null, null);
                tv.setCompoundDrawablePadding((int) (14 * d));
            }
            GradientDrawable bg = new GradientDrawable();
            bg.setColor(0xE61A2129);
            bg.setCornerRadius(40 * d);
            bg.setStroke((int) (2 * d), 0xFF4FA3FF);
            tv.setBackground(bg);

            WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
                    WindowManager.LayoutParams.WRAP_CONTENT,
                    WindowManager.LayoutParams.WRAP_CONTENT,
                    WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                            | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                            | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                    PixelFormat.TRANSLUCENT);
            lp.gravity = Gravity.TOP | Gravity.END;
            lp.x = (int) (48 * d);
            lp.y = (int) (40 * d);

            WindowManager wm = (WindowManager) getSystemService(WINDOW_SERVICE);
            tv.setAlpha(0f);
            wm.addView(tv, lp);
            notice = tv;
            tv.animate().alpha(1f).setDuration(200).start();
            main.postDelayed(hideNotice, 2500);
        } catch (Exception e) {
            Toast.makeText(getApplicationContext(), text, Toast.LENGTH_SHORT).show();
        }
    }

    private void removeNotice() {
        if (notice == null) return;
        try {
            ((WindowManager) getSystemService(WINDOW_SERVICE)).removeView(notice);
        } catch (Exception ignored) {
        }
        notice = null;
    }

    @Override
    public void onInterrupt() {}

    @Override
    public void onDestroy() {
        running = false;
        main.removeCallbacks(scheduleTick);
        removeNotice();
        super.onDestroy();
    }
}
