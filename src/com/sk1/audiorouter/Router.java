package com.sk1.audiorouter;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;

import java.util.Calendar;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Holds the choices (per app, per Day/Night profile, output names) and performs the switch.
 *
 * Modes are about the physical ports, whatever the user has named them:
 *   OPTICAL ("H"): mute HDMI, unmute optical; if the optical device is stereo-only,
 *                  set Android surround formats to None so optical gets stereo PCM.
 *   HDMI    ("S"): unmute HDMI, mute optical, restore the earlier surround setting.
 *   BOTH    ("B"): unmute both, restore the earlier surround setting.
 * The stored letters are kept from v1.x so existing choices carry over.
 */
final class Router {
    private Router() {}

    static final String OPTICAL = "H";
    static final String HDMI = "S";
    static final String BOTH = "B";

    static final String DAY = "day";
    static final String NIGHT = "night";

    private static final String MUTE_HDMI = "tinymix 'Audio hdmi-out mute' ";
    private static final String MUTE_OPTICAL = "tinymix 'Audio spdif mute' ";

    private static final String PREFS = "router";
    private static final ExecutorService EXEC = Executors.newSingleThreadExecutor();
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    private static volatile String appliedMode = null;
    static volatile String lastPackage = "";
    static volatile String lastError = "";

    interface Callback { void done(boolean ok, boolean changed, String mode); }

    static SharedPreferences prefs(Context c) {
        return c.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    // ---- per-app choices, per profile ---------------------------------------

    private static String appKey(String profile, String pkg) {
        return (NIGHT.equals(profile) ? "night:" : "app:") + pkg;
    }

    static String getAppMode(Context c, String profile, String pkg) {
        return prefs(c).getString(appKey(profile, pkg), null);
    }

    static void setAppMode(Context c, String profile, String pkg, String mode) {
        SharedPreferences.Editor e = prefs(c).edit();
        if (mode == null) e.remove(appKey(profile, pkg)); else e.putString(appKey(profile, pkg), mode);
        e.apply();
    }

    static String getDefault(Context c, String profile) {
        return prefs(c).getString(NIGHT.equals(profile) ? "nightDefault" : "defaultMode", BOTH);
    }

    static void setDefault(Context c, String profile, String mode) {
        prefs(c).edit().putString(NIGHT.equals(profile) ? "nightDefault" : "defaultMode", mode).apply();
    }

    static String nextMode(String mode) {
        if (mode == null) return OPTICAL;
        if (OPTICAL.equals(mode)) return HDMI;
        if (HDMI.equals(mode)) return BOTH;
        return null;
    }

    static String nextDefault(String mode) {
        if (BOTH.equals(mode)) return OPTICAL;
        if (OPTICAL.equals(mode)) return HDMI;
        return BOTH;
    }

    /** Replaces the Night profile with a copy of the Day profile. */
    static void copyDayToNight(Context c) {
        SharedPreferences p = prefs(c);
        SharedPreferences.Editor e = p.edit();
        for (Map.Entry<String, ?> en : p.getAll().entrySet()) {
            if (en.getKey().startsWith("night:")) e.remove(en.getKey());
        }
        for (Map.Entry<String, ?> en : p.getAll().entrySet()) {
            if (en.getKey().startsWith("app:") && en.getValue() instanceof String) {
                e.putString("night:" + en.getKey().substring(4), (String) en.getValue());
            }
        }
        e.putString("nightDefault", getDefault(c, DAY));
        e.putBoolean("nightInit", true);
        e.apply();
    }

    // ---- general settings -------------------------------------------------

    static boolean isEnabled(Context c) { return prefs(c).getBoolean("enabled", true); }
    static void setEnabled(Context c, boolean on) { prefs(c).edit().putBoolean("enabled", on).apply(); }

    static boolean showNotices(Context c) { return prefs(c).getBoolean("notices", true); }
    static void setShowNotices(Context c, boolean on) { prefs(c).edit().putBoolean("notices", on).apply(); }

    // ---- night schedule ---------------------------------------------------

    static boolean scheduleOn(Context c) { return prefs(c).getBoolean("nightOn", false); }

    static void setScheduleOn(Context c, boolean on) {
        // First time it's switched on, start the Night profile as a copy of Day.
        if (on && !prefs(c).getBoolean("nightInit", false)) copyDayToNight(c);
        prefs(c).edit().putBoolean("nightOn", on).apply();
    }

    static int nightStart(Context c) { return prefs(c).getInt("nightStart", 22 * 60); }
    static int nightEnd(Context c) { return prefs(c).getInt("nightEnd", 7 * 60); }
    static void setNightStart(Context c, int min) { prefs(c).edit().putInt("nightStart", min).apply(); }
    static void setNightEnd(Context c, int min) { prefs(c).edit().putInt("nightEnd", min).apply(); }

    static boolean isNight(Context c) {
        if (!scheduleOn(c)) return false;
        Calendar cal = Calendar.getInstance();
        int now = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE);
        int s = nightStart(c), e = nightEnd(c);
        if (s == e) return false;
        return s < e ? (now >= s && now < e) : (now >= s || now < e);
    }

    static String activeProfile(Context c) { return isNight(c) ? NIGHT : DAY; }

    static String effectiveMode(Context c, String pkg) {
        String profile = activeProfile(c);
        String m = getAppMode(c, profile, pkg);
        return m != null ? m : getDefault(c, profile);
    }

    static String formatTime(int min) {
        int h = (min / 60) % 24, m = min % 60;
        String ap = h < 12 ? "AM" : "PM";
        int h12 = h % 12 == 0 ? 12 : h % 12;
        return h12 + ":" + (m < 10 ? "0" : "") + m + " " + ap;
    }

    // ---- output names and icons -------------------------------------------

    static String hdmiName(Context c) { return prefs(c).getString("hdmiName", "Speakers"); }
    static String opticalName(Context c) { return prefs(c).getString("optName", "Headphones"); }
    static String hdmiIcon(Context c) { return prefs(c).getString("hdmiIcon", "speaker"); }
    static String opticalIcon(Context c) { return prefs(c).getString("optIcon", "headphones"); }

    static void setOutputs(Context c, String hdmiName, String hdmiIcon, String optName, String optIcon) {
        prefs(c).edit()
                .putString("hdmiName", hdmiName).putString("hdmiIcon", hdmiIcon)
                .putString("optName", optName).putString("optIcon", optIcon)
                .apply();
    }

    static void setHdmiName(Context c, String v) { prefs(c).edit().putString("hdmiName", v).apply(); }
    static void setOpticalName(Context c, String v) { prefs(c).edit().putString("optName", v).apply(); }
    static void setHdmiIcon(Context c, String v) { prefs(c).edit().putString("hdmiIcon", v).apply(); }
    static void setOpticalIcon(Context c, String v) { prefs(c).edit().putString("optIcon", v).apply(); }

    /** True when the optical device can't decode Dolby/DTS, so optical-only mode forces stereo. */
    static boolean opticalStereoOnly(Context c) { return prefs(c).getBoolean("forceStereo", true); }
    static void setOpticalStereoOnly(Context c, boolean on) { prefs(c).edit().putBoolean("forceStereo", on).apply(); }

    // ---- lip sync for the optical output -----------------------------------
    // The Amlogic HAL adds vendor.media.audio.hal.ms12.pcmout (ms) to the latency it
    // reports for PCM output, and players time the picture from that. Lower values make
    // the sound land earlier relative to the picture. Firmware default on the SK1 is 15.
    // It's set only while optical is the only output, and put back otherwise.

    static final String SYNC_PROP = "vendor.media.audio.hal.ms12.pcmout";
    static final int SYNC_DEFAULT = 15;

    static int syncValue(Context c) { return prefs(c).getInt("syncPcmout", SYNC_DEFAULT); }

    static void setSyncValue(Context c, int v) { prefs(c).edit().putInt("syncPcmout", v).apply(); }

    /** Re-applies the current mode right away if optical-only is active, so a new value takes effect. */
    static void reapplyIfOptical(Context c) {
        if (OPTICAL.equals(appliedMode)) request(c, OPTICAL, true, null);
    }

    // ---- network ADB ------------------------------------------------------

    static boolean netAdbWanted(Context c) { return prefs(c).getBoolean("netAdb", false); }
    static void setNetAdbWanted(Context c, boolean on) { prefs(c).edit().putBoolean("netAdb", on).apply(); }

    /** Turns ADB-over-network on (port 5555) unless it already is. Used after a reboot. */
    static void ensureNetAdb() {
        EXEC.execute(() -> Root.run(
            "[ \"$(getprop service.adb.tcp.port)\" = 5555 ] || "
            + "{ settings put global adb_enabled 1; setprop service.adb.tcp.port 5555; stop adbd; start adbd; }", 30));
    }

    static String label(Context c, String mode) {
        if (OPTICAL.equals(mode)) return opticalName(c);
        if (HDMI.equals(mode)) return hdmiName(c);
        if (BOTH.equals(mode)) return hdmiName(c) + " + " + opticalName(c);
        return "Unknown";
    }

    // ---- state ------------------------------------------------------------

    static String getAppliedMode(Context c) {
        String m = appliedMode;
        return m != null ? m : prefs(c).getString("lastMode", null);
    }

    static String speakerSurround(Context c) {
        String v = prefs(c).getString("speakerSurround", "0");
        return "1".equals(v) ? "0" : v;
    }

    // ---- switching --------------------------------------------------------

    static void request(Context ctx, final String mode, final boolean force, final Callback cb) {
        final Context c = ctx.getApplicationContext();
        EXEC.execute(() -> {
            if (!force && mode.equals(appliedMode)) return;
            boolean ok = applyNow(c, mode);
            boolean changed = ok && !mode.equals(appliedMode);
            if (ok) {
                appliedMode = mode;
                prefs(c).edit().putString("lastMode", mode).apply();
            }
            if (cb != null) MAIN.post(() -> cb.done(ok, changed, mode));
        });
    }

    private static boolean applyNow(Context c, String mode) {
        Root.Result r;
        String restore = "settings put global encoded_surround_output " + speakerSurround(c);
        if (OPTICAL.equals(mode)) {
            boolean stereo = opticalStereoOnly(c);
            r = Root.run(
                "cur=$(settings get global encoded_surround_output); echo \"CUR=$cur\"; "
                + MUTE_OPTICAL + "0 && " + MUTE_HDMI + "1 && "
                + (stereo ? "settings put global encoded_surround_output 1" : restore)
                + " && setprop " + SYNC_PROP + " " + syncValue(c));
            // Remember the normal surround setting so it can be put back later.
            for (String line : r.out.split("\n")) {
                if (line.startsWith("CUR=")) {
                    String cur = line.substring(4).trim();
                    if (cur.matches("\\d+") && !"1".equals(cur)) {
                        prefs(c).edit().putString("speakerSurround", cur).apply();
                    }
                }
            }
        } else {
            String optical = HDMI.equals(mode) ? "1" : "0";
            r = Root.run(MUTE_HDMI + "0 && " + MUTE_OPTICAL + optical + " && " + restore
                + " && setprop " + SYNC_PROP + " " + SYNC_DEFAULT);
        }
        lastError = r.ok ? "" : r.out.trim();
        return r.ok;
    }

    static void enableService(Context ctx, final Callback cb) {
        final Context c = ctx.getApplicationContext();
        final String comp = c.getPackageName() + "/" + RouterService.class.getName();
        EXEC.execute(() -> {
            Root.Result r = Root.run(
                "comp='" + comp + "'; "
                + "cur=$(settings get secure enabled_accessibility_services); "
                + "case \"$cur\" in "
                + "  *com.sk1.audiorouter/*) new=\"$cur\" ;; "
                + "  ''|null) new=\"$comp\" ;; "
                + "  *) new=\"$cur:$comp\" ;; "
                + "esac; "
                + "settings put secure enabled_accessibility_services \"$new\" && "
                + "settings put secure accessibility_enabled 1");
            lastError = r.ok ? "" : r.out.trim();
            if (cb != null) MAIN.post(() -> cb.done(r.ok, r.ok, null));
        });
    }

    static void checkRoot(final Callback cb) {
        EXEC.execute(() -> {
            Root.Result r = Root.run("id");
            boolean ok = r.ok && r.out.contains("uid=0");
            if (!ok) lastError = r.out.trim();
            if (cb != null) MAIN.post(() -> cb.done(ok, false, null));
        });
    }
}
