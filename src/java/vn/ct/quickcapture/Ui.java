package vn.ct.quickcapture;

import android.content.Context;
import android.content.res.Configuration;
import android.os.Build;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.content.res.ColorStateList;
import android.util.TypedValue;
import android.view.Gravity;
import android.widget.TextView;

/** Colors and small view helpers, so the app needs no layout XML. */
final class Ui {
    final Context ctx;
    final boolean dark;
    final int accent, onAccent, bg, surface, surface2, text, text2, outline, danger, scrim;
    /** True when colours come from Android's wallpaper palette (Material You, Android 12+). */
    final boolean system;

    Ui(Context ctx) {
        this.ctx = ctx;
        int mode = ctx.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK;
        dark = mode == Configuration.UI_MODE_NIGHT_YES;
        system = Build.VERSION.SDK_INT >= 31 && new Prefs(ctx).systemColors();
        if (system) {
            accent = c(dark ? android.R.color.system_accent1_200 : android.R.color.system_accent1_600);
            onAccent = c(dark ? android.R.color.system_accent1_800 : android.R.color.system_accent1_0);
            bg = c(dark ? android.R.color.system_neutral1_900 : android.R.color.system_neutral1_10);
            surface = c(dark ? android.R.color.system_neutral2_800 : android.R.color.system_neutral1_0);
            surface2 = c(dark ? android.R.color.system_neutral2_700 : android.R.color.system_accent2_50);
            text = c(dark ? android.R.color.system_neutral1_100 : android.R.color.system_neutral1_900);
            text2 = c(dark ? android.R.color.system_neutral2_200 : android.R.color.system_neutral2_700);
            outline = c(dark ? android.R.color.system_neutral2_600 : android.R.color.system_neutral2_200);
        } else {
            accent = dark ? 0xFFB9A6FF : 0xFF7C5CFF;
            onAccent = dark ? 0xFF2A1670 : 0xFFFFFFFF;
            bg = dark ? 0xFF121216 : 0xFFF7F6FB;
            surface = dark ? 0xFF1E1E24 : 0xFFFFFFFF;
            surface2 = dark ? 0xFF2A2A33 : 0xFFF2F0FA;
            text = dark ? 0xFFECEAF4 : 0xFF1C1B22;
            text2 = dark ? 0xFFA9A6B8 : 0xFF6B6878;
            outline = dark ? 0xFF3C3A48 : 0xFFDDD9EA;
        }
        danger = dark ? 0xFFFF8A80 : 0xFFC62828;
        scrim = 0x66000000;
    }

    private int c(int res) { return ctx.getColor(res); }

    int dp(float v) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, ctx.getResources().getDisplayMetrics());
    }

    GradientDrawable round(int fill, float radiusDp) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(fill);
        g.setCornerRadius(dp(radiusDp));
        return g;
    }

    GradientDrawable roundTop(int fill, float radiusDp) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(fill);
        float r = dp(radiusDp);
        g.setCornerRadii(new float[]{r, r, r, r, 0, 0, 0, 0});
        return g;
    }

    GradientDrawable outlined(int fill, int stroke, float radiusDp) {
        GradientDrawable g = round(fill, radiusDp);
        g.setStroke(dp(1), stroke);
        return g;
    }

    RippleDrawable ripple(GradientDrawable content) {
        int rc = dark ? 0x33FFFFFF : 0x22000000;
        return new RippleDrawable(ColorStateList.valueOf(rc), content, null);
    }

    TextView text(String s, float sp, int color, boolean bold) {
        TextView t = new TextView(ctx);
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        return t;
    }

    /** Cursor and selection follow the accent colour. */
    void tintCursor(android.widget.EditText e) {
        e.setHighlightColor((accent & 0x00FFFFFF) | 0x55000000);
        if (Build.VERSION.SDK_INT >= 29) {
            android.graphics.drawable.Drawable d = e.getTextCursorDrawable();
            if (d != null) { d = d.mutate(); d.setTint(accent); e.setTextCursorDrawable(d); }
            android.graphics.drawable.Drawable[] hs = {e.getTextSelectHandle(), e.getTextSelectHandleLeft(), e.getTextSelectHandleRight()};
            if (hs[0] != null) { hs[0] = hs[0].mutate(); hs[0].setTint(accent); e.setTextSelectHandle(hs[0]); }
            if (hs[1] != null) { hs[1] = hs[1].mutate(); hs[1].setTint(accent); e.setTextSelectHandleLeft(hs[1]); }
            if (hs[2] != null) { hs[2] = hs[2].mutate(); hs[2].setTint(accent); e.setTextSelectHandleRight(hs[2]); }
        }
    }

    TextView button(String s, boolean primary) {
        TextView b = text(s, 15, primary ? onAccent : accent, true);
        b.setGravity(Gravity.CENTER);
        b.setPadding(dp(18), dp(10), dp(18), dp(10));
        b.setMinHeight(dp(42));
        b.setBackground(ripple(primary ? round(accent, 21) : outlined(surface, outline, 21)));
        b.setClickable(true);
        b.setFocusable(true);
        return b;
    }
}
