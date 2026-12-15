package com.sk1.audiorouter;

import android.app.Activity;
import android.app.AlertDialog;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** Rename the HDMI and optical outputs, pick their icons, or apply a preset. */
public class OutputsActivity extends Activity {

    /** name, icon for HDMI; name, icon for optical. */
    private static final String[][] PRESETS = {
        {"Speakers", "speaker", "Headphones", "headphones"},
        {"Home theater", "hometheater", "Headphones", "headphones"},
        {"Headphones", "headphones", "Speakers", "speaker"},
        {"TV", "tv", "Soundbar", "soundbar"},
        {"Soundbar", "soundbar", "Headphones", "headphones"},
        {"HDMI", "hdmi", "Optical", "optical"},
    };

    private TextView hdmiName, hdmiIcon, optName, optIcon, optStereo, syncBtn, preview;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().getDecorView().setBackgroundColor(Ui.BG);
        setContentView(buildUi());
        refresh();
    }

    private View buildUi() {
        boolean wide = getResources().getDisplayMetrics().widthPixels
                > getResources().getDisplayMetrics().heightPixels;

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(wide ? LinearLayout.HORIZONTAL : LinearLayout.VERTICAL);
        root.setPadding(dp(32), dp(24), dp(32), dp(24));

        // ---- left: outputs
        ScrollView ls = new ScrollView(this);
        LinearLayout left = Ui.panel(this);
        ls.addView(left);
        left.addView(Ui.text(this, "Outputs", 28, Ui.TEXT, true));
        TextView sub = Ui.text(this, "Name each port after whatever is plugged into it. The switching itself doesn't change.", 14, Ui.MUTED, false);
        sub.setPadding(0, dp(4), 0, dp(4));
        left.addView(sub);

        left.addView(Ui.section(this, "HDMI port"));
        hdmiName = Ui.button(this, "", v -> rename(true));
        hdmiIcon = Ui.button(this, "", v -> pickIcon(true));
        left.addView(hdmiName);
        left.addView(hdmiIcon);

        left.addView(Ui.section(this, "Optical port"));
        optName = Ui.button(this, "", v -> rename(false));
        optIcon = Ui.button(this, "", v -> pickIcon(false));
        optStereo = Ui.button(this, "", v -> {
            Router.setOpticalStereoOnly(this, !Router.opticalStereoOnly(this));
            refresh();
        });
        left.addView(optName);
        left.addView(optIcon);
        left.addView(optStereo);
        TextView stereoNote = Ui.text(this,
                "Leave this on for headphones and anything else that can't decode Dolby or DTS. "
                + "Turn it off if you later plug in a receiver or soundbar that can.", 13, Ui.MUTED, false);
        left.addView(stereoNote);

        left.addView(Ui.section(this, "Lip sync (optical only)"));
        syncBtn = Ui.button(this, "", v -> pickSync());
        left.addView(syncBtn);
        left.addView(Ui.text(this,
                "Fixes sound lagging behind the picture when the optical output is the only one playing. "
                + "Lower numbers bring the sound earlier. " + Router.SYNC_DEFAULT + " is the box's normal value. "
                + "After changing it, skip back a few seconds in your video to see the result.", 13, Ui.MUTED, false));

        left.addView(Ui.section(this, "Preview"));
        preview = Ui.text(this, "", 16, Ui.TEXT, false);
        preview.setLineSpacing(dp(6), 1f);
        left.addView(preview);

        // ---- right: presets
        ScrollView rs = new ScrollView(this);
        LinearLayout right = Ui.panel(this);
        rs.addView(right);
        right.addView(Ui.text(this, "Presets", 22, Ui.TEXT, true));
        TextView psub = Ui.text(this, "Quick setups. You can still rename anything afterwards.", 14, Ui.MUTED, false);
        psub.setPadding(0, dp(4), 0, dp(8));
        right.addView(psub);
        for (final String[] p : PRESETS) {
            TextView b = Ui.button(this, "HDMI: " + p[0] + "     Optical: " + p[2], v -> {
                Router.setOutputs(this, p[0], p[1], p[2], p[3]);
                refresh();
            });
            b.setCompoundDrawables(pair(p[1], p[3]), null, null, null);
            right.addView(b);
        }
        right.addView(Ui.section(this, ""));
        right.addView(Ui.button(this, "←  Back", v -> finish()));

        if (wide) {
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1);
            lp.setMargins(0, 0, dp(24), 0);
            root.addView(ls, lp);
            root.addView(rs, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1));
        } else {
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1);
            lp.setMargins(0, 0, 0, dp(16));
            root.addView(ls, lp);
            root.addView(rs, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
        }
        hdmiName.requestFocus();
        return root;
    }

    private android.graphics.drawable.Drawable pair(String a, String b) {
        android.graphics.drawable.Drawable da = getDrawable(Icons.res(a)).mutate();
        android.graphics.drawable.Drawable db = getDrawable(Icons.res(b)).mutate();
        int px = dp(24), gap = dp(6);
        android.graphics.drawable.LayerDrawable ld = new android.graphics.drawable.LayerDrawable(
                new android.graphics.drawable.Drawable[]{da, db});
        ld.setLayerInset(0, 0, 0, px + gap, 0);
        ld.setLayerInset(1, px + gap, 0, 0, 0);
        ld.setBounds(0, 0, px * 2 + gap, px);
        return ld;
    }

    private void refresh() {
        hdmiName.setText("Name:  " + Router.hdmiName(this));
        Ui.icon(hdmiName, Icons.get(this, Router.hdmiIcon(this), 24));
        hdmiIcon.setText("Icon:  " + Icons.name(Router.hdmiIcon(this)));
        Ui.icon(hdmiIcon, Icons.get(this, Router.hdmiIcon(this), 24));

        optName.setText("Name:  " + Router.opticalName(this));
        Ui.icon(optName, Icons.get(this, Router.opticalIcon(this), 24));
        optIcon.setText("Icon:  " + Icons.name(Router.opticalIcon(this)));
        Ui.icon(optIcon, Icons.get(this, Router.opticalIcon(this), 24));

        optStereo.setText("Stereo-only device (forces surround off when it's the only output):  "
                + (Router.opticalStereoOnly(this) ? "On" : "Off"));

        int sv = Router.syncValue(this);
        syncBtn.setText("Lip sync value:  " + sv + (sv == Router.SYNC_DEFAULT ? "  (normal)" : ""));

        preview.setText("App choices will read:\n"
                + "•  " + Router.label(this, Router.OPTICAL) + "\n"
                + "•  " + Router.label(this, Router.HDMI) + "\n"
                + "•  " + Router.label(this, Router.BOTH));
    }

    private void pickSync() {
        final int min = -300, max = 200, step = 5;
        final int n = (max - min) / step + 1;
        final String[] labels = new String[n];
        int current = Router.syncValue(this), checked = 0;
        for (int i = 0; i < n; i++) {
            int v = min + i * step;
            labels[i] = (v > 0 ? "+" : "") + v + (v == Router.SYNC_DEFAULT ? "   (normal)" : "");
            if (v == current) checked = i;
        }
        new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle("Lip sync for " + Router.opticalName(this))
                .setSingleChoiceItems(labels, checked, (d, which) -> {
                    Router.setSyncValue(this, min + which * step);
                    Router.reapplyIfOptical(this);
                    d.dismiss();
                    refresh();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void rename(final boolean hdmi) {
        final EditText input = new EditText(this);
        input.setSingleLine(true);
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        input.setImeOptions(EditorInfo.IME_ACTION_DONE);
        input.setText(hdmi ? Router.hdmiName(this) : Router.opticalName(this));
        input.setSelectAllOnFocus(true);
        LinearLayout box = new LinearLayout(this);
        box.setPadding(dp(24), dp(8), dp(24), 0);
        box.addView(input, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        final AlertDialog dlg = new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle(hdmi ? "Name the HDMI output" : "Name the optical output")
                .setView(box)
                .setPositiveButton("Save", (d, w) -> saveName(hdmi, input.getText().toString()))
                .setNegativeButton("Cancel", null)
                .create();
        input.setOnEditorActionListener((v, actionId, e) -> {
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                saveName(hdmi, input.getText().toString());
                dlg.dismiss();
                return true;
            }
            return false;
        });
        dlg.show();
    }

    private void saveName(boolean hdmi, String raw) {
        String name = raw.trim();
        if (name.isEmpty()) return;
        if (name.length() > 24) name = name.substring(0, 24);
        if (hdmi) Router.setHdmiName(this, name); else Router.setOpticalName(this, name);
        refresh();
    }

    private void pickIcon(final boolean hdmi) {
        final String current = hdmi ? Router.hdmiIcon(this) : Router.opticalIcon(this);
        BaseAdapter adapter = new BaseAdapter() {
            @Override public int getCount() { return Icons.KEYS.length; }
            @Override public Object getItem(int p) { return Icons.KEYS[p]; }
            @Override public long getItemId(int p) { return p; }
            @Override public View getView(int p, View convert, ViewGroup parent) {
                TextView t = Ui.text(OutputsActivity.this, Icons.NAMES[p]
                        + (Icons.KEYS[p].equals(current) ? "   ✓" : ""), 18, Ui.TEXT, false);
                t.setGravity(Gravity.CENTER_VERTICAL);
                t.setPadding(dp(24), dp(14), dp(24), dp(14));
                t.setCompoundDrawablePadding(dp(16));
                t.setCompoundDrawables(Icons.get(OutputsActivity.this, Icons.KEYS[p], 32), null, null, null);
                return t;
            }
        };
        new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle(hdmi ? "Icon for the HDMI output" : "Icon for the optical output")
                .setAdapter(adapter, (d, which) -> {
                    if (hdmi) Router.setHdmiIcon(this, Icons.KEYS[which]);
                    else Router.setOpticalIcon(this, Icons.KEYS[which]);
                    refresh();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private int dp(float v) { return Ui.dp(this, v); }
}
