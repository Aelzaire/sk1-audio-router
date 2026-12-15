package com.sk1.audiorouter;

import android.content.Context;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.LayerDrawable;

/** The output icons users can pick for each port. */
final class Icons {
    private Icons() {}

    static final String[] KEYS = {
        "speaker", "headphones", "hometheater", "soundbar", "tv", "earbuds", "hdmi", "optical"
    };
    static final String[] NAMES = {
        "Speaker", "Headphones", "Home theater", "Soundbar", "TV", "Earbuds", "HDMI port", "Optical port"
    };

    static int res(String key) {
        switch (key == null ? "" : key) {
            case "headphones": return R.drawable.ic_out_headphones;
            case "hometheater": return R.drawable.ic_out_hometheater;
            case "soundbar": return R.drawable.ic_out_soundbar;
            case "tv": return R.drawable.ic_out_tv;
            case "earbuds": return R.drawable.ic_out_earbuds;
            case "hdmi": return R.drawable.ic_out_hdmi;
            case "optical": return R.drawable.ic_out_optical;
            default: return R.drawable.ic_out_speaker;
        }
    }

    static String name(String key) {
        for (int i = 0; i < KEYS.length; i++) if (KEYS[i].equals(key)) return NAMES[i];
        return NAMES[0];
    }

    static Drawable get(Context c, String key, int sizeDp) {
        Drawable d = c.getDrawable(res(key)).mutate();
        int px = Ui.dp(c, sizeDp);
        d.setBounds(0, 0, px, px);
        return d;
    }

    /** Icon(s) for a mode: one icon for a single output, two side by side for Both. */
    static Drawable forMode(Context c, String mode, int sizeDp) {
        int px = Ui.dp(c, sizeDp);
        if (Router.BOTH.equals(mode)) {
            Drawable a = c.getDrawable(res(Router.hdmiIcon(c))).mutate();
            Drawable b = c.getDrawable(res(Router.opticalIcon(c))).mutate();
            int gap = Ui.dp(c, 4);
            LayerDrawable ld = new LayerDrawable(new Drawable[]{a, b});
            ld.setLayerInset(0, 0, 0, px + gap, 0);
            ld.setLayerInset(1, px + gap, 0, 0, 0);
            ld.setBounds(0, 0, px * 2 + gap, px);
            return ld;
        }
        if (Router.OPTICAL.equals(mode)) return get(c, Router.opticalIcon(c), sizeDp);
        if (Router.HDMI.equals(mode)) return get(c, Router.hdmiIcon(c), sizeDp);
        return null;
    }
}
