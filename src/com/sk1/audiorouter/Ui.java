package com.sk1.audiorouter;

import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Shared look for the TV screens: dark panels, big focus rings for the remote. */
final class Ui {
    private Ui() {}

    static final int BG = 0xFF0F1318;
    static final int PANEL = 0xFF1A2129;
    static final int BUTTON = 0xFF26303B;
    static final int ACCENT = 0xFF4FA3FF;
    static final int TEXT = 0xFFE8EDF2;
    static final int MUTED = 0xFF9AA6B2;
    static final int C_OPT = 0xFF3B6FD8;
    static final int C_HDMI = 0xFF2E9E6A;
    static final int C_BOTH = 0xFF8A5CD6;
    static final int C_DEF = 0xFF4A535E;
    static final int C_BAD = 0xFFE0645A;
    static final int SELECTED = 0xFF2B5C96;

    static int dp(Context c, float v) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, c.getResources().getDisplayMetrics());
    }

    static TextView text(Context c, String s, int sp, int color, boolean bold) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setPadding(0, dp(c, 2), 0, dp(c, 2));
        return t;
    }

    static TextView section(Context c, String s) {
        TextView t = text(c, s.toUpperCase(), 13, ACCENT, true);
        t.setLetterSpacing(0.08f);
        t.setPadding(0, dp(c, 18), 0, dp(c, 6));
        return t;
    }

    static TextView button(Context c, String s, View.OnClickListener l) {
        TextView b = text(c, s, 17, TEXT, false);
        b.setFocusable(true);
        b.setClickable(true);
        b.setGravity(Gravity.CENTER_VERTICAL);
        b.setPadding(dp(c, 18), dp(c, 12), dp(c, 18), dp(c, 12));
        b.setBackground(buttonBg(c, BUTTON));
        b.setOnClickListener(l);
        b.setCompoundDrawablePadding(dp(c, 12));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, dp(c, 4), 0, dp(c, 4));
        b.setLayoutParams(lp);
        return b;
    }

    static GradientDrawable rounded(Context c, int color, int radiusDp) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(c, radiusDp));
        return g;
    }

    static StateListDrawable buttonBg(Context c, int normal) {
        GradientDrawable focused = rounded(c, 0xFF2F4A6B, 10);
        focused.setStroke(dp(c, 3), ACCENT);
        GradientDrawable pressed = rounded(c, 0xFF35577F, 10);
        StateListDrawable s = new StateListDrawable();
        s.addState(new int[]{android.R.attr.state_pressed}, pressed);
        s.addState(new int[]{android.R.attr.state_focused}, focused);
        s.addState(new int[]{}, rounded(c, normal, 10));
        return s;
    }

    static Drawable focusHighlight(Context c) {
        GradientDrawable g = rounded(c, 0xFF2F4A6B, 10);
        g.setStroke(dp(c, 3), ACCENT);
        return g;
    }

    static LinearLayout panel(Context c) {
        LinearLayout p = new LinearLayout(c);
        p.setOrientation(LinearLayout.VERTICAL);
        p.setPadding(dp(c, 24), dp(c, 20), dp(c, 24), dp(c, 20));
        p.setBackground(rounded(c, PANEL, 16));
        return p;
    }

    static void icon(TextView t, Drawable d) {
        t.setCompoundDrawables(d, null, null, null);
    }

    static int modeColor(String mode) {
        if (Router.OPTICAL.equals(mode)) return C_OPT;
        if (Router.HDMI.equals(mode)) return C_HDMI;
        if (Router.BOTH.equals(mode)) return C_BOTH;
        return C_DEF;
    }
}
