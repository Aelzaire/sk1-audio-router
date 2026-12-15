package com.sk1.audiorouter;

import android.app.Activity;
import android.content.ContentValues;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.provider.MediaStore;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.io.OutputStream;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** Collects audio/latency info for bug reports, and can turn on ADB over the network. */
public class DiagnosticsActivity extends Activity {

    /** Read-only probe: changes nothing on the box. */
    private static final String PROBE =
        "echo \"=== Audio Router diagnostics ===\"\n"
        + "echo \"model: $(getprop ro.product.model)  android: $(getprop ro.build.version.release)  build: $(getprop ro.build.display.id)\"\n"
        + "echo \"app: $(dumpsys package com.sk1.audiorouter | grep -m1 versionName | tr -d ' ')\"\n"
        + "echo; echo \"=== Audio libraries ===\"\n"
        + "ls /vendor/lib64/hw /vendor/lib/hw 2>/dev/null | grep -i audio\n"
        + "ls /vendor/lib64 /vendor/lib 2>/dev/null | grep -iE 'aml.*audio|audio.*aml|ms12' | sort -u\n"
        + "for f in /vendor/lib64/hw/audio*.so /vendor/lib/hw/audio*.so /vendor/lib64/*aml*audio*.so /vendor/lib/*aml*audio*.so; do\n"
        + "  [ -f \"$f\" ] || continue\n"
        + "  echo; echo \"=== delay/latency strings: $f ===\"\n"
        + "  if command -v strings >/dev/null 2>&1; then strings \"$f\"; else grep -aoE '[[:print:]]{5,}' \"$f\"; fi"
        + " | grep -iE 'delay|latency|avsync|av_sync|lipsync' | sort -u\n"
        + "done\n"
        + "echo; echo \"=== Properties ===\"\n"
        + "getprop | grep -iE 'delay|latency|avsync|mediasync|audio.hal|tsync'\n"
        + "echo; echo \"=== Global settings ===\"\n"
        + "settings list global | grep -iE 'delay|latency|surround'\n"
        + "echo; echo \"=== Mixer ===\"\n"
        + "tinymix | grep -iE 'spdif|hdmi|format|delay|latency'\n"
        + "echo; echo \"=== AudioFlinger ===\"\n"
        + "dumpsys media.audio_flinger | grep -iE 'Output thread|latency|delay' | head -60\n"
        + "echo; echo \"=== Video / sync sysfs ===\"\n"
        + "ls /sys/class/video 2>/dev/null | grep -iE 'delay|sync|latency'\n"
        + "for p in /sys/class/video/*delay* /sys/class/tsync/*delay* /sys/class/amaudio/*delay*; do\n"
        + "  [ -e \"$p\" ] && echo \"$p = $(cat \"$p\" 2>/dev/null | head -3)\"\n"
        + "done\n"
        + "echo; echo \"=== Network ADB ===\"\n"
        + "echo \"service.adb.tcp.port=$(getprop service.adb.tcp.port) persist.adb.tcp.port=$(getprop persist.adb.tcp.port)\"\n"
        + "echo; echo \"=== Lip sync ===\"\n"
        + "echo \"vendor.media.audio.hal.ms12.pcmout=$(getprop vendor.media.audio.hal.ms12.pcmout)\"\n"
        + "echo; echo \"=== done ===\"\n";

    private final Handler main = new Handler(Looper.getMainLooper());
    private TextView output, status, adbStatus, btnRun, btnSave, btnAdb;
    private String lastReport = null;
    private boolean adbOn = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().getDecorView().setBackgroundColor(Ui.BG);
        setContentView(buildUi());
        refreshAdb();
        btnRun.requestFocus();
    }

    private View buildUi() {
        boolean wide = getResources().getDisplayMetrics().widthPixels
                > getResources().getDisplayMetrics().heightPixels;

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(wide ? LinearLayout.HORIZONTAL : LinearLayout.VERTICAL);
        root.setPadding(dp(32), dp(24), dp(32), dp(24));

        ScrollView ls = new ScrollView(this);
        LinearLayout left = Ui.panel(this);
        ls.addView(left);
        left.addView(Ui.text(this, "Diagnostics & tools", 28, Ui.TEXT, true));

        left.addView(Ui.section(this, "Diagnostics"));
        left.addView(Ui.text(this, "Collects the audio driver's delay and latency options, mixer state and settings. "
                + "It only reads, nothing is changed.", 14, Ui.MUTED, false));
        btnRun = Ui.button(this, "Run diagnostics", v -> run());
        btnSave = Ui.button(this, "Save to Downloads", v -> save());
        btnSave.setEnabled(false);
        btnSave.setAlpha(0.5f);
        left.addView(btnRun);
        left.addView(btnSave);
        status = Ui.text(this, "", 14, Ui.MUTED, false);
        left.addView(status);

        left.addView(Ui.section(this, "Network ADB"));
        left.addView(Ui.text(this, "Lets a phone or computer connect with ADB over Ethernet or Wi-Fi on port 5555, "
                + "no pairing code needed. The TV still asks you to allow each new device. "
                + "Stays on after a restart (the background service turns it back on) until you turn it off.", 14, Ui.MUTED, false));
        adbStatus = Ui.text(this, "", 16, Ui.TEXT, false);
        left.addView(adbStatus);
        btnAdb = Ui.button(this, "", v -> toggleAdb());
        left.addView(btnAdb);

        left.addView(Ui.section(this, ""));
        left.addView(Ui.button(this, "←  Back", v -> finish()));

        // Output
        LinearLayout right = Ui.panel(this);
        right.addView(Ui.text(this, "Output", 22, Ui.TEXT, true));
        ScrollView os = new ScrollView(this);
        os.setFocusable(true);
        os.setBackground(Ui.buttonBg(this, 0xFF12171D));
        output = Ui.text(this, "Press \"Run diagnostics\". Results show here and can be saved as a text file.", 13, Ui.TEXT, false);
        output.setTypeface(Typeface.MONOSPACE);
        output.setTextIsSelectable(false);
        output.setPadding(dp(14), dp(12), dp(14), dp(12));
        os.addView(output);
        LinearLayout.LayoutParams olp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1);
        olp.setMargins(0, dp(8), 0, 0);
        right.addView(os, olp);

        if (wide) {
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 2);
            lp.setMargins(0, 0, dp(24), 0);
            root.addView(ls, lp);
            root.addView(right, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 3));
        } else {
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 2);
            lp.setMargins(0, 0, 0, dp(16));
            root.addView(ls, lp);
            root.addView(right, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 3));
        }
        return root;
    }

    // ---- diagnostics -------------------------------------------------------

    private void run() {
        btnRun.setText("Running…");
        status.setText("");
        new Thread(() -> {
            Root.Result r = Root.run(PROBE, 60);
            String text = r.out.isEmpty() ? "(no output)" : r.out;
            if (!r.ok && !text.contains("=== done ===")) text = "Root command failed:\n" + text;
            final String report = text;
            main.post(() -> {
                lastReport = report;
                output.setText(report);
                btnRun.setText("Run diagnostics again");
                btnSave.setEnabled(true);
                btnSave.setAlpha(1f);
                status.setText("Done. Save it to Downloads to send it.");
            });
        }).start();
    }

    private void save() {
        if (lastReport == null) return;
        String name = "AudioRouter-diagnostics-"
                + new SimpleDateFormat("yyyyMMdd-HHmm", Locale.US).format(new Date()) + ".txt";
        try {
            ContentValues v = new ContentValues();
            v.put(MediaStore.MediaColumns.DISPLAY_NAME, name);
            v.put(MediaStore.MediaColumns.MIME_TYPE, "text/plain");
            v.put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS);
            Uri uri = getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, v);
            if (uri == null) throw new IllegalStateException("could not create the file");
            try (OutputStream os = getContentResolver().openOutputStream(uri)) {
                os.write(lastReport.getBytes(StandardCharsets.UTF_8));
            }
            status.setText("Saved to Download/" + name);
        } catch (Exception e) {
            status.setText("Couldn't save: " + e.getMessage());
        }
    }

    // ---- network ADB -------------------------------------------------------

    private void refreshAdb() {
        new Thread(() -> {
            Root.Result r = Root.run("getprop service.adb.tcp.port");
            String port = r.out.trim();
            final boolean on = r.ok && port.matches("\\d+") && Integer.parseInt(port) > 0;
            main.post(() -> {
                adbOn = on;
                List<String> ips = ipAddresses();
                String where = ips.isEmpty() ? "" : "   Connect to:  " + joinPort(ips);
                adbStatus.setText((on ? "🟢  On." + where : "⚪  Off"));
                btnAdb.setText(on ? "Turn off network ADB" : "Turn on network ADB");
            });
        }).start();
    }

    private void toggleAdb() {
        btnAdb.setText("Working…");
        final boolean turnOn = !adbOn;
        Router.setNetAdbWanted(this, turnOn);
        new Thread(() -> {
            String port = turnOn ? "5555" : "0";
            Root.run("settings put global adb_enabled 1; "
                    + "setprop service.adb.tcp.port " + port + "; "
                    + "setprop persist.adb.tcp.port " + port + "; "
                    + "stop adbd; start adbd", 30);
            main.postDelayed(this::refreshAdb, 1500);
        }).start();
    }

    private static String joinPort(List<String> ips) {
        StringBuilder sb = new StringBuilder();
        for (String ip : ips) {
            if (sb.length() > 0) sb.append("  or  ");
            sb.append(ip).append(":5555");
        }
        return sb.toString();
    }

    private static List<String> ipAddresses() {
        List<String> out = new ArrayList<>();
        try {
            for (NetworkInterface ni : Collections.list(NetworkInterface.getNetworkInterfaces())) {
                if (!ni.isUp() || ni.isLoopback()) continue;
                for (InetAddress a : Collections.list(ni.getInetAddresses())) {
                    if (a instanceof Inet4Address) out.add(a.getHostAddress());
                }
            }
        } catch (Exception ignored) {
        }
        return out;
    }

    private int dp(float v) { return Ui.dp(this, v); }
}
