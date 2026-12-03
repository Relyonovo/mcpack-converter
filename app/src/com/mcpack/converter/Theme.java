package com.mcpack.converter;

import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.util.TypedValue;
import android.view.View;
import android.widget.TextView;

/** 全局视觉规范：配色、圆角、间距。 */
public final class Theme {
    private Theme() { }

    public static final int BG = 0xFF0E1113;
    public static final int CARD = 0xFF171B1F;
    public static final int CARD2 = 0xFF1E2429;
    public static final int CARD3 = 0xFF232A30;
    public static final int BORDER = 0xFF2A3238;
    /** 主色：蓝（深蓝底 + 白字，呼应 Android 蓝）。 */
    public static final int PRIMARY = 0xFF1B5E8C;
    public static final int PRIMARY_TEXT = 0xFFFFFFFF;
    public static final int PRIMARY_DARK = 0xFF164B70;
    public static final int TEXT = 0xFFF1F3F4;
    public static final int TEXT2 = 0xFF9AA0A6;
    public static final int TEXT3 = 0xFF6B7478;
    public static final int DANGER = 0xFFFF5252;

    public static int dp(Context c, float v) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v,
                c.getResources().getDisplayMetrics());
    }

    public static GradientDrawable shape(int color, float radiusDp, Context c) {
        return shape(color, radiusDp, 0, c);
    }

    public static GradientDrawable shape(int color, float radiusDp, int borderColor, Context c) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(c, radiusDp));
        if (borderColor != 0) {
            d.setStroke(dp(c, 1), borderColor);
        }
        return d;
    }

    /** 卡片背景。 */
    public static void card(View v, Context c) {
        v.setBackground(shape(CARD, 16, BORDER, c));
    }

    /** 主按钮。 */
    public static void primary(TextView t, Context c) {
        t.setBackground(shape(PRIMARY, 12, 0, c));
        t.setTextColor(PRIMARY_TEXT);
        t.setTextSize(16);
        t.setGravity(android.view.Gravity.CENTER);
        t.setPadding(dp(c, 18), dp(c, 13), dp(c, 18), dp(c, 13));
    }

    /** 次按钮。 */
    public static void secondary(TextView t, Context c) {
        t.setBackground(shape(CARD3, 12, BORDER, c));
        t.setTextColor(TEXT);
        t.setTextSize(15);
        t.setGravity(android.view.Gravity.CENTER);
        t.setPadding(dp(c, 16), dp(c, 12), dp(c, 16), dp(c, 12));
    }

    /** 区块标题（带序号徽章）。 */
    public static void sectionTitle(TextView t, Context c, String index) {
        t.setText(index + "  " + t.getText());
        t.setTextColor(PRIMARY);
        t.setTextSize(15);
        t.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        t.setPadding(0, 0, 0, dp(c, 10));
    }
}
