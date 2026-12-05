package com.mcpack.converter;

import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.Insets;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.ClipDrawable;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.graphics.drawable.RippleDrawable;
import android.graphics.drawable.StateListDrawable;
import android.os.Build;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.TextUtils;
import android.text.style.ForegroundColorSpan;
import android.text.style.RelativeSizeSpan;
import android.text.style.StyleSpan;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.animation.DecelerateInterpolator;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;

/**
 * 全局视觉规范与通用控件：配色、圆角、间距、页面骨架、顶栏、卡片、行、按钮、输入框、进度条、对话框。
 * 界面恒为深色，不跟随系统深浅色。
 *
 * 规范：
 * · 层级靠亮度——深色界面里越亮越靠前：BG < WELL < CARD < CARD2 < DIALOG。
 * · 字号只用 12 / 14 / 16 / 20 / 24；间距只用 4 / 8 / 12 / 16 / 24 / 32。
 * · 圆角：卡片与弹窗 20–24，控件 12–14，图标块 12。
 * · 文字三级：TEXT（主）/ TEXT2（次）/ TEXT3（只给图标与装饰，不给小字）。
 * · 光从上方来：卡片描边上亮下暗，主按钮上亮下暗，输入框比卡片暗（凹陷）。
 */
public final class Theme {
    private Theme() { }

    // ---------------------------------------------------------------- 配色

    public static final int BG = 0xFF0B0F12;
    /** 页面底色：上浅下深的一点渐变。 */
    public static final int BG_TOP = 0xFF0D1318;
    public static final int BG_BOTTOM = 0xFF090C0F;
    /** 卡片底。 */
    public static final int CARD = 0xFF131A20;
    /** 行、次按钮底。 */
    public static final int CARD2 = 0xFF1B242C;
    /** CARD2 的旧名。 */
    public static final int CARD3 = CARD2;
    /** 凹陷的槽位：卡片里的选择行、输入框，比卡片暗。 */
    public static final int WELL = 0xFF0D1216;
    /** 弹窗底：比卡片亮一层。 */
    public static final int DIALOG = 0xFF172028;
    public static final int BORDER = 0xFF26313A;
    /** 图标块底。 */
    public static final int TILE = 0xFF1B3244;
    /** 主色：填充用。 */
    public static final int PRIMARY = 0xFF1B5E8C;
    public static final int PRIMARY_DARK = 0xFF164B70;
    /** 主按钮渐变：上亮下暗。 */
    public static final int PRIMARY_TOP = 0xFF216A9E;
    public static final int PRIMARY_BOTTOM = 0xFF18557C;
    public static final int PRIMARY_TEXT = 0xFFFFFFFF;
    /** 主色的亮色调：深色底上的文字与图标。 */
    public static final int ACCENT = 0xFF5FA8D3;
    /** 步骤序号：只用于大号数字。 */
    public static final int STEP_NUM = 0xFF35759E;
    public static final int TEXT = 0xFFE9EEF1;
    public static final int TEXT2 = 0xFF9AA6AE;
    /** 只用于图标与装饰，不用于小字（对比度不到 4.5:1）。 */
    public static final int TEXT3 = 0xFF66727B;
    /** 输入框占位字。 */
    public static final int HINT = 0xFF7F8B94;
    public static final int DANGER = 0xFFFF6B6B;
    public static final int OK = 0xFF4FCB8A;

    private static final int RIPPLE = 0x26FFFFFF;
    private static final Typeface MEDIUM = Typeface.create("sans-serif-medium", Typeface.NORMAL);

    /** 需要按系统栏留白的直接子视图，用 tag 标记。 */
    private static final String TAG_INSET_TOP = "insetTop";
    private static final String TAG_BOTTOM_BAR = "bottomBar";

    // ---------------------------------------------------------------- 基础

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
        if (borderColor != 0) d.setStroke(dp(c, 1), borderColor);
        return d;
    }

    /** 上亮下暗的渐变填充。 */
    public static GradientDrawable gradient(int top, int bottom, float radiusDp, Context c) {
        GradientDrawable d = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{top, bottom});
        d.setCornerRadius(dp(c, radiusDp));
        return d;
    }

    /** 圆角水波纹背景（color 为 0 时透明）。 */
    public static Drawable ripple(int color, float radiusDp, int borderColor, Context c) {
        return rippleOn(shape(color, radiusDp, borderColor, c), radiusDp, c);
    }

    /** 在任意底图上加水波纹。 */
    public static Drawable rippleOn(Drawable content, float radiusDp, Context c) {
        return new RippleDrawable(ColorStateList.valueOf(RIPPLE), content,
                shape(0xFFFFFFFF, radiusDp, c));
    }

    /** 开关状态：禁用时变淡。 */
    public static void enabled(View v, boolean on) {
        v.setEnabled(on);
        v.setAlpha(on ? 1f : 0.45f);
    }

    /** 设置外边距（dp）。 */
    public static void margin(View v, int l, int t, int r, int b) {
        ViewGroup.LayoutParams p = v.getLayoutParams();
        if (p == null) {
            p = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        }
        if (p instanceof ViewGroup.MarginLayoutParams) {
            Context c = v.getContext();
            ((ViewGroup.MarginLayoutParams) p).setMargins(dp(c, l), dp(c, t), dp(c, r), dp(c, b));
            v.setLayoutParams(p);
        }
    }

    /** 像素贴图：放大时不做平滑，保留方块边缘。 */
    public static Drawable pixel(Context c, Bitmap bmp) {
        BitmapDrawable d = new BitmapDrawable(c.getResources(), bmp);
        d.setFilterBitmap(false);
        return d;
    }

    /** 入场：淡入并上移一点，按序号错开。 */
    public static void enter(final View v, int index) {
        final long delay = 45L * index;
        v.setAlpha(0f);
        v.setTranslationY(dp(v.getContext(), 16));
        v.animate().alpha(1f).translationY(0f)
                .setDuration(260).setStartDelay(delay)
                .setInterpolator(new DecelerateInterpolator()).start();
        // 兜底：动画被系统关掉或没跑起来时也要看得见
        v.postDelayed(new Runnable() {
            public void run() {
                v.setAlpha(1f);
                v.setTranslationY(0f);
            }
        }, 700 + delay);
    }

    // ---------------------------------------------------------------- 页面骨架

    /**
     * 页面根容器：铺满全屏（含状态栏与导航栏后方），浅色系统栏图标。
     * 直接子视图里带 {@link #hero} 标记的，顶部让开状态栏；带 {@link #bottomBar} 标记的，
     * 底部让开导航栏与输入法；都没有时由根容器自己让开。返回纵向容器。
     */
    public static LinearLayout page(Activity a) {
        final LinearLayout root = new LinearLayout(a);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackground(gradient(BG_TOP, BG_BOTTOM, 0, a));

        Window w = a.getWindow();
        // 界面恒为深色：系统栏图标用浅色
        w.getDecorView().setSystemUiVisibility(0);
        if (Build.VERSION.SDK_INT >= 30) {
            w.setDecorFitsSystemWindows(false);
            final WindowInsetsController ctl = w.getInsetsController();
            if (ctl != null) {
                ctl.setSystemBarsAppearance(0, WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
                        | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS);
            }
            // 窗口挂到屏幕后控制器才一定拿得到，再清一次
            root.post(new Runnable() {
                public void run() {
                    WindowInsetsController c = a.getWindow().getInsetsController();
                    if (c != null) {
                        c.setSystemBarsAppearance(0, WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
                                | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS);
                    }
                }
            });
        } else {
            w.getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                    | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                    | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
        }
        if (Build.VERSION.SDK_INT < 35) {
            w.setStatusBarColor(Color.TRANSPARENT);
            w.setNavigationBarColor(Color.TRANSPARENT);
        }

        root.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() {
            public WindowInsets onApplyWindowInsets(View v, WindowInsets insets) {
                int top, bottom;
                if (Build.VERSION.SDK_INT >= 30) {
                    Insets sys = insets.getInsets(WindowInsets.Type.systemBars());
                    Insets ime = insets.getInsets(WindowInsets.Type.ime());
                    top = sys.top;
                    bottom = Math.max(sys.bottom, ime.bottom);
                } else {
                    top = insets.getSystemWindowInsetTop();
                    bottom = insets.getSystemWindowInsetBottom();
                }
                boolean hero = false;
                for (int i = 0; i < root.getChildCount(); i++) {
                    View ch = root.getChildAt(i);
                    Object tag = ch.getTag();
                    if (TAG_INSET_TOP.equals(tag)) {
                        hero = true;
                        ch.setPadding(ch.getPaddingLeft(), dp(a, 16) + top,
                                ch.getPaddingRight(), ch.getPaddingBottom());
                    } else if (TAG_BOTTOM_BAR.equals(tag)) {
                        ch.setPadding(ch.getPaddingLeft(), ch.getPaddingTop(),
                                ch.getPaddingRight(), dp(a, 12) + bottom);
                    }
                }
                v.setPadding(0, hero ? 0 : top, 0, 0);
                return insets;
            }
        });
        return root;
    }

    /** 页首：自带网格与光晕背景，顶部让开状态栏。 */
    public static LinearLayout hero(Context c) {
        LinearLayout h = new LinearLayout(c);
        h.setOrientation(LinearLayout.VERTICAL);
        h.setBackground(new HeroDrawable(dp(c, 16), dp(c, 260)));
        h.setPadding(dp(c, 20), dp(c, 16), dp(c, 12), dp(c, 20));
        h.setTag(TAG_INSET_TOP);
        return h;
    }

    /** 吸底操作栏：主按钮放这里。底部让开导航栏与输入法。 */
    public static LinearLayout bottomBar(Context c) {
        LinearLayout bar = new LinearLayout(c);
        bar.setOrientation(LinearLayout.VERTICAL);
        bar.setBackgroundColor(CARD);
        bar.setPadding(dp(c, 16), dp(c, 12), dp(c, 16), dp(c, 12));
        bar.setTag(TAG_BOTTOM_BAR);

        View line = new View(c);
        line.setBackgroundColor(BORDER);
        LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(c, 1));
        llp.bottomMargin = dp(c, 12);
        bar.addView(line, llp);
        return bar;
    }

    /** 顶栏：返回按钮 + 标题 + 右侧动作。 */
    public static LinearLayout topBar(final Activity a, String title, View... actions) {
        LinearLayout bar = new LinearLayout(a);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(dp(a, 8), dp(a, 8), dp(a, 12), dp(a, 8));

        ImageView back = iconButton(a, R.drawable.ic_arrow_back, TEXT);
        back.setContentDescription("返回");
        back.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { a.finish(); }
        });
        bar.addView(back);

        TextView t = new TextView(a);
        t.setText(title);
        t.setTextSize(20);
        t.setTypeface(null, Typeface.BOLD);
        t.setTextColor(TEXT);
        t.setSingleLine(true);
        t.setEllipsize(TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        tlp.leftMargin = dp(a, 4);
        bar.addView(t, tlp);

        for (View v : actions) bar.addView(v);
        return bar;
    }

    /** 圆形图标按钮（40dp）。 */
    public static ImageView iconButton(Context c, int iconRes, int tint) {
        ImageView v = icon(c, iconRes, tint, 40);
        v.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        v.setBackground(ripple(0, 20, 0, c));
        v.setClickable(true);
        v.setFocusable(true);
        return v;
    }

    /** 着色图标。 */
    public static ImageView icon(Context c, int iconRes, int tint, int sizeDp) {
        ImageView v = new ImageView(c);
        v.setImageResource(iconRes);
        v.setImageTintList(ColorStateList.valueOf(tint));
        v.setLayoutParams(new LinearLayout.LayoutParams(dp(c, sizeDp), dp(c, sizeDp)));
        return v;
    }

    /** 图标块：圆角方块底 + 居中图标。 */
    public static ImageView iconTile(Context c, int iconRes, int sizeDp) {
        ImageView v = new ImageView(c);
        v.setImageResource(iconRes);
        v.setImageTintList(ColorStateList.valueOf(ACCENT));
        v.setScaleType(ImageView.ScaleType.FIT_CENTER);
        int s = dp(c, sizeDp);
        int pad = s / 4;
        v.setPadding(pad, pad, pad, pad);
        v.setBackground(shape(TILE, sizeDp * 0.3f, c));
        v.setLayoutParams(new LinearLayout.LayoutParams(s, s));
        return v;
    }

    // ---------------------------------------------------------------- 文字

    /** 卡片内小标题。 */
    public static TextView cardTitle(Context c, String text) {
        TextView t = new TextView(c);
        t.setText(text);
        t.setTextSize(16);
        t.setTypeface(null, Typeface.BOLD);
        t.setTextColor(TEXT);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(c, 8);
        t.setLayoutParams(lp);
        return t;
    }

    /** 说明文字（次要色）。 */
    public static TextView note(Context c, String text) {
        TextView t = new TextView(c);
        t.setText(text);
        t.setTextSize(14);
        t.setTextColor(TEXT2);
        t.setLineSpacing(dp(c, 4), 1f);
        t.setPadding(0, dp(c, 8), 0, 0);
        return t;
    }

    /** 表单标签。 */
    public static TextView label(Context c, String text) {
        TextView t = new TextView(c);
        t.setText(text);
        t.setTextSize(12);
        t.setTextColor(TEXT2);
        t.setLetterSpacing(0.04f);
        t.setPadding(0, dp(c, 16), 0, dp(c, 6));
        return t;
    }

    /** 分组标签：卡片之外的一组内容用它开头。 */
    public static TextView sectionLabel(Context c, String text) {
        TextView t = new TextView(c);
        t.setText(text);
        t.setTextSize(12);
        t.setTextColor(TEXT2);
        t.setLetterSpacing(0.08f);
        t.setPadding(dp(c, 4), dp(c, 24), 0, dp(c, 8));
        return t;
    }

    /** 步骤头：大号序号 + 标题，右侧可显示完成对勾。 */
    public static LinearLayout stepTitle(Context c, int n, String text) {
        LinearLayout row = new LinearLayout(c);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(c, 12);
        row.setLayoutParams(lp);

        String num = n < 10 ? "0" + n : String.valueOf(n);
        SpannableStringBuilder sb = new SpannableStringBuilder();
        sb.append(num);
        sb.setSpan(new ForegroundColorSpan(STEP_NUM), 0, num.length(),
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        sb.setSpan(new RelativeSizeSpan(1.5f), 0, num.length(),
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        sb.setSpan(new StyleSpan(Typeface.BOLD), 0, num.length(),
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        sb.append("  ");
        int start = sb.length();
        sb.append(text);
        sb.setSpan(new ForegroundColorSpan(TEXT), start, sb.length(),
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        sb.setSpan(new StyleSpan(Typeface.BOLD), start, sb.length(),
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);

        TextView t = new TextView(c);
        t.setText(sb);
        t.setTextSize(16);
        t.setTextColor(TEXT);
        row.addView(t, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        ImageView ok = icon(c, R.drawable.ic_check, OK, 20);
        ok.setVisibility(View.GONE);
        row.addView(ok);
        return row;
    }

    /** 给 {@link #stepTitle} 右侧的对勾开关。 */
    public static void stepDone(View header, boolean done) {
        if (!(header instanceof ViewGroup)) return;
        ViewGroup g = (ViewGroup) header;
        if (g.getChildCount() > 1) {
            g.getChildAt(1).setVisibility(done ? View.VISIBLE : View.GONE);
        }
    }

    /** 状态行：图标 + 标题，用于结果、成功或失败提示。 */
    public static LinearLayout statusLine(Context c, int iconRes, int tint, String title) {
        LinearLayout row = new LinearLayout(c);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);

        ImageView ic = icon(c, iconRes, tint, 20);
        LinearLayout.LayoutParams ilp = (LinearLayout.LayoutParams) ic.getLayoutParams();
        ilp.rightMargin = dp(c, 8);
        row.addView(ic);

        TextView t = new TextView(c);
        t.setText(title);
        t.setTextSize(16);
        t.setTypeface(null, Typeface.BOLD);
        t.setTextColor(tint);
        row.addView(t);
        return row;
    }

    /** 分隔线。 */
    public static View divider(Context c) {
        View v = new View(c);
        v.setBackgroundColor(BORDER);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(c, 1));
        lp.topMargin = dp(c, 12);
        lp.bottomMargin = dp(c, 12);
        v.setLayoutParams(lp);
        return v;
    }

    // ---------------------------------------------------------------- 容器与行

    /** 卡片容器（纵向）：填充 + 上亮下暗的描边。 */
    public static LinearLayout card(Context c) {
        LinearLayout box = new LinearLayout(c);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(c, 16), dp(c, 16), dp(c, 16), dp(c, 16));
        box.setBackground(new EdgeDrawable(CARD, 0xFF33424E, 0xFF1A2229, dp(c, 20), dp(c, 1)));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(c, 16);
        box.setLayoutParams(lp);
        return box;
    }

    /** 列表行：图标块 + 主文字 + 副文字 + 右侧箭头。默认是卡片里的凹陷槽位。 */
    public static final class Row {
        public final LinearLayout view;
        public final ImageView icon;
        public final TextView name;
        public final TextView desc;
        public final ImageView arrow;

        Row(Context c, int iconRes, String name, String desc, boolean arrow) {
            view = new LinearLayout(c);
            view.setOrientation(LinearLayout.HORIZONTAL);
            view.setGravity(Gravity.CENTER_VERTICAL);
            view.setPadding(dp(c, 12), dp(c, 12), dp(c, 12), dp(c, 12));
            view.setMinimumHeight(dp(c, 48));
            view.setBackground(ripple(WELL, 14, BORDER, c));
            view.setClickable(true);
            view.setFocusable(true);

            LinearLayout tx = new LinearLayout(c);
            tx.setOrientation(LinearLayout.VERTICAL);
            this.name = new TextView(c);
            this.name.setTextSize(16);
            this.name.setTypeface(MEDIUM);
            this.name.setTextColor(TEXT);
            this.name.setSingleLine(true);
            this.name.setEllipsize(TextUtils.TruncateAt.END);
            this.desc = new TextView(c);
            this.desc.setTextSize(12);
            this.desc.setTextColor(TEXT2);
            this.desc.setSingleLine(true);
            this.desc.setEllipsize(TextUtils.TruncateAt.END);
            LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            dlp.topMargin = dp(c, 2);
            tx.addView(this.name);
            tx.addView(this.desc, dlp);
            view.addView(tx, new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            if (iconRes != 0) {
                icon = iconTile(c, iconRes, 40);
                LinearLayout.LayoutParams ilp = (LinearLayout.LayoutParams) icon.getLayoutParams();
                ilp.rightMargin = dp(c, 12);
                view.addView(icon, 0);
            } else {
                icon = null;
            }
            if (arrow) {
                this.arrow = Theme.icon(c, R.drawable.ic_chevron_right, TEXT3, 20);
                view.addView(this.arrow);
            } else {
                this.arrow = null;
            }
            set(name, desc);
        }

        public void set(String name, String desc) {
            this.name.setText(name);
            this.desc.setText(desc);
            this.desc.setVisibility(desc == null || desc.isEmpty() ? View.GONE : View.VISIBLE);
        }

        /** 放进卡片里当普通条目用：去掉底色与描边。 */
        public Row plain() {
            Context c = view.getContext();
            view.setBackground(ripple(0, 14, 0, c));
            view.setPadding(dp(c, 8), dp(c, 8), dp(c, 4), dp(c, 8));
            return this;
        }

        /** 主文字放大加粗（版本号这类）。 */
        public Row big() {
            name.setTextSize(20);
            name.setTypeface(null, Typeface.BOLD);
            return this;
        }
    }

    public static Row row(Context c, int iconRes, String name, String desc, boolean arrow) {
        return new Row(c, iconRes, name, desc, arrow);
    }

    /** 空状态：图标块 + 标题 + 说明。 */
    public static LinearLayout emptyState(Context c, int iconRes, String title, String desc) {
        LinearLayout box = new LinearLayout(c);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER_HORIZONTAL);
        box.setPadding(dp(c, 16), dp(c, 24), dp(c, 16), dp(c, 12));

        ImageView ic = iconTile(c, iconRes, 48);
        LinearLayout.LayoutParams ilp = (LinearLayout.LayoutParams) ic.getLayoutParams();
        ilp.gravity = Gravity.CENTER_HORIZONTAL;
        box.addView(ic);

        TextView t = new TextView(c);
        t.setText(title);
        t.setTextSize(16);
        t.setTypeface(MEDIUM);
        t.setTextColor(TEXT);
        t.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tlp.topMargin = dp(c, 12);
        tlp.gravity = Gravity.CENTER_HORIZONTAL;
        box.addView(t, tlp);

        if (desc != null && !desc.isEmpty()) {
            TextView d = new TextView(c);
            d.setText(desc);
            d.setTextSize(14);
            d.setTextColor(TEXT2);
            d.setGravity(Gravity.CENTER);
            d.setLineSpacing(dp(c, 3), 1f);
            LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            dlp.topMargin = dp(c, 4);
            dlp.gravity = Gravity.CENTER_HORIZONTAL;
            box.addView(d, dlp);
        }
        return box;
    }

    // ---------------------------------------------------------------- 按钮与输入

    private static TextView baseButton(Context c, String text) {
        TextView t = new TextView(c);
        t.setText(text);
        t.setGravity(Gravity.CENTER);
        t.setClickable(true);
        t.setFocusable(true);
        t.setSingleLine(true);
        t.setMinHeight(dp(c, 48));
        t.setPadding(dp(c, 20), dp(c, 10), dp(c, 20), dp(c, 10));
        return t;
    }

    /** 主按钮：主色渐变填充 + 白字。一页只该有一个。 */
    public static TextView primaryButton(Context c, String text) {
        TextView t = baseButton(c, text);
        t.setTextSize(16);
        t.setTypeface(null, Typeface.BOLD);
        t.setTextColor(PRIMARY_TEXT);
        t.setBackground(rippleOn(gradient(PRIMARY_TOP, PRIMARY_BOTTOM, 14, c), 14, c));
        return t;
    }

    /** 次按钮：深色填充 + 描边。 */
    public static TextView secondaryButton(Context c, String text) {
        TextView t = baseButton(c, text);
        t.setTextSize(16);
        t.setTypeface(MEDIUM);
        t.setTextColor(TEXT);
        t.setBackground(ripple(CARD2, 14, BORDER, c));
        return t;
    }

    /** 文字按钮（对话框、顶栏动作）。 */
    public static TextView textButton(Context c, String text, int color) {
        TextView t = new TextView(c);
        t.setText(text);
        t.setTextSize(16);
        t.setTypeface(MEDIUM);
        t.setTextColor(color);
        t.setGravity(Gravity.CENTER);
        t.setMinHeight(dp(c, 44));
        t.setPadding(dp(c, 16), dp(c, 10), dp(c, 16), dp(c, 10));
        t.setBackground(ripple(0, 12, 0, c));
        t.setClickable(true);
        t.setFocusable(true);
        return t;
    }

    /** 胶囊标签；on 为选中态。 */
    public static TextView chip(Context c, String text, boolean on) {
        TextView t = new TextView(c);
        t.setText(text);
        t.setTextSize(14);
        t.setTypeface(MEDIUM);
        t.setTextColor(on ? PRIMARY_TEXT : TEXT2);
        t.setBackground(chipBg(c, on));
        t.setGravity(Gravity.CENTER);
        t.setMinHeight(dp(c, 40));
        t.setPadding(dp(c, 14), dp(c, 8), dp(c, 14), dp(c, 8));
        t.setClickable(true);
        t.setFocusable(true);
        return t;
    }

    public static Drawable chipBg(Context c, boolean on) {
        return on ? rippleOn(gradient(PRIMARY_TOP, PRIMARY_BOTTOM, 10, c), 10, c)
                : ripple(CARD2, 10, BORDER, c);
    }

    /** 输入框：比卡片暗的凹陷槽位，聚焦时描边变主色。 */
    public static EditText field(Context c, String hint) {
        EditText e = new EditText(c);
        e.setHint(hint);
        e.setHintTextColor(HINT);
        e.setTextColor(TEXT);
        e.setTextSize(16);
        e.setMinHeight(dp(c, 48));
        e.setPadding(dp(c, 14), dp(c, 12), dp(c, 14), dp(c, 12));
        StateListDrawable bg = new StateListDrawable();
        bg.addState(new int[]{android.R.attr.state_focused}, shape(WELL, 12, ACCENT, c));
        bg.addState(new int[0], shape(WELL, 12, BORDER, c));
        e.setBackground(bg);
        e.setTextCursorDrawable(new ColorDrawable(ACCENT));
        return e;
    }

    /** 进度条：细圆角，主色亮调。 */
    public static ProgressBar progress(Context c) {
        ProgressBar p = new ProgressBar(c, null, android.R.attr.progressBarStyleHorizontal);
        p.setMax(100);
        ClipDrawable clip = new ClipDrawable(shape(ACCENT, 3, c),
                Gravity.START, ClipDrawable.HORIZONTAL);
        LayerDrawable ld = new LayerDrawable(new Drawable[]{shape(BORDER, 3, c), clip});
        ld.setId(0, android.R.id.background);
        ld.setId(1, android.R.id.progress);
        p.setProgressDrawable(ld);
        p.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(c, 6)));
        return p;
    }

    /** 滑块：主色亮调。 */
    public static SeekBar seek(Context c, int max, int value) {
        SeekBar s = new SeekBar(c);
        s.setMax(max);
        s.setProgress(value);
        s.setProgressTintList(ColorStateList.valueOf(ACCENT));
        s.setThumbTintList(ColorStateList.valueOf(ACCENT));
        s.setProgressBackgroundTintList(ColorStateList.valueOf(BORDER));
        return s;
    }

    // ---------------------------------------------------------------- 对话框

    public interface Pick { void onPick(int which); }
    public interface Action { void run(); }

    private static Dialog dialog(Activity a) {
        Dialog d = new Dialog(a);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        Window w = d.getWindow();
        if (w != null) w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        return d;
    }

    private static LinearLayout dialogBox(Activity a, String title) {
        LinearLayout box = new LinearLayout(a);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackground(new EdgeDrawable(DIALOG, 0xFF3A4A57, 0xFF1C262D, dp(a, 24), dp(a, 1)));
        box.setPadding(0, dp(a, 20), 0, dp(a, 12));
        box.setClickable(true);
        if (title != null) {
            TextView t = new TextView(a);
            t.setText(title);
            t.setTextSize(20);
            t.setTypeface(null, Typeface.BOLD);
            t.setTextColor(TEXT);
            t.setPadding(dp(a, 24), 0, dp(a, 24), dp(a, 12));
            box.addView(t);
        }
        return box;
    }

    private static LinearLayout dialogFooter(Activity a, final Dialog d,
                                             String cancel, String ok, final Action onOk) {
        LinearLayout ft = new LinearLayout(a);
        ft.setOrientation(LinearLayout.HORIZONTAL);
        ft.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
        ft.setPadding(dp(a, 12), dp(a, 8), dp(a, 16), 0);
        if (cancel != null) {
            TextView c = textButton(a, cancel, TEXT2);
            c.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) { d.dismiss(); }
            });
            ft.addView(c);
        }
        if (ok != null) {
            TextView o = baseButton(a, ok);
            o.setTextSize(16);
            o.setTypeface(null, Typeface.BOLD);
            o.setTextColor(PRIMARY_TEXT);
            o.setMinHeight(dp(a, 44));
            o.setPadding(dp(a, 24), dp(a, 8), dp(a, 24), dp(a, 8));
            o.setBackground(rippleOn(gradient(PRIMARY_TOP, PRIMARY_BOTTOM, 12, a), 12, a));
            o.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    d.dismiss();
                    if (onOk != null) onOk.run();
                }
            });
            LinearLayout.LayoutParams olp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            olp.leftMargin = dp(a, 8);
            ft.addView(o, olp);
        }
        return ft;
    }

    /** 弹窗显示：整屏透明窗口 + 自制遮罩 + 居中卡片。 */
    private static void show(final Activity a, final Dialog d, final LinearLayout box) {
        final FrameLayout root = new FrameLayout(a);
        root.setBackgroundColor(0xB3000000);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.gravity = Gravity.CENTER;
        lp.leftMargin = dp(a, 20);
        lp.rightMargin = dp(a, 20);
        root.addView(box, lp);
        root.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { d.dismiss(); }
        });
        d.setContentView(root, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        Window w = d.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT);
        }
        d.show();
        if (d.getWindow() != null) {
            d.getWindow().setLayout(ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT);
        }
        // 入场：淡入 + 轻微放大
        box.setAlpha(0f);
        box.setScaleX(0.96f);
        box.setScaleY(0.96f);
        box.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(180)
                .setInterpolator(new DecelerateInterpolator()).start();
        box.postDelayed(new Runnable() {
            public void run() {
                box.setAlpha(1f);
                box.setScaleX(1f);
                box.setScaleY(1f);
            }
        }, 500);
    }

    /** 列表对话框：标题 + 单选列表（selected 项打勾）+ 取消。 */
    public static void listDialog(final Activity a, String title, final String[] items,
                                  int selected, final Pick pick) {
        final Dialog d = dialog(a);
        LinearLayout box = dialogBox(a, title);
        LinearLayout list = new LinearLayout(a);
        list.setOrientation(LinearLayout.VERTICAL);
        for (int i = 0; i < items.length; i++) {
            final int idx = i;
            TextView it = new TextView(a);
            it.setText(items[i]);
            it.setTextSize(16);
            it.setTextColor(i == selected ? ACCENT : TEXT);
            it.setGravity(Gravity.CENTER_VERTICAL);
            it.setMinHeight(dp(a, 52));
            it.setPadding(dp(a, 24), dp(a, 12), dp(a, 24), dp(a, 12));
            it.setBackground(ripple(0, 0, 0, a));
            if (i == selected) {
                it.setCompoundDrawablesRelativeWithIntrinsicBounds(0, 0, R.drawable.ic_check, 0);
                it.setCompoundDrawableTintList(ColorStateList.valueOf(ACCENT));
            }
            it.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    d.dismiss();
                    pick.onPick(idx);
                }
            });
            list.addView(it);
        }
        ScrollView sv = new ScrollView(a);
        sv.setVerticalScrollBarEnabled(false);
        sv.addView(list);
        int max = (int) (a.getResources().getDisplayMetrics().heightPixels * 0.55f);
        int h = Math.min(max, Math.max(dp(a, 52), items.length * dp(a, 52)));
        box.addView(sv, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, h));
        box.addView(dialogFooter(a, d, "取消", null, null));
        show(a, d, box);
    }

    /** 自定义内容对话框：标题 + 内容视图 + 确认/取消。 */
    public static void customDialog(Activity a, String title, View content,
                                    String ok, final Action onOk) {
        final Dialog d = dialog(a);
        LinearLayout box = dialogBox(a, title);
        box.addView(content);
        box.addView(dialogFooter(a, d, "取消", ok, onOk));
        show(a, d, box);
    }

    /** 提示对话框：标题 + 正文 + 确定。 */
    public static void messageDialog(Activity a, String title, String message) {
        final Dialog d = dialog(a);
        LinearLayout box = dialogBox(a, title);
        TextView m = new TextView(a);
        m.setText(message);
        m.setTextSize(14);
        m.setTextColor(TEXT2);
        m.setLineSpacing(dp(a, 4), 1f);
        m.setPadding(dp(a, 24), 0, dp(a, 24), dp(a, 8));
        box.addView(m);
        box.addView(dialogFooter(a, d, null, "确定", null));
        show(a, d, box);
    }

    // ---------------------------------------------------------------- 自绘背景

    /** 填充 + 上亮下暗的渐变描边：光从上方来。 */
    private static final class EdgeDrawable extends Drawable {
        private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF rect = new RectF();
        private final int strokeTop, strokeBottom;
        private final float radius, width;

        EdgeDrawable(int fillColor, int strokeTop, int strokeBottom, float radiusPx, float strokePx) {
            fill.setColor(fillColor);
            stroke.setStyle(Paint.Style.STROKE);
            stroke.setStrokeWidth(strokePx);
            this.strokeTop = strokeTop;
            this.strokeBottom = strokeBottom;
            this.radius = radiusPx;
            this.width = strokePx;
        }

        @Override
        public void draw(Canvas cv) {
            Rect b = getBounds();
            float h = width / 2f;
            rect.set(b.left + h, b.top + h, b.right - h, b.bottom - h);
            cv.drawRoundRect(rect, radius, radius, fill);
            stroke.setShader(new LinearGradient(0, b.top, 0, b.bottom,
                    strokeTop, strokeBottom, Shader.TileMode.CLAMP));
            cv.drawRoundRect(rect, radius, radius, stroke);
        }

        @Override
        public void setAlpha(int alpha) {
            fill.setAlpha(alpha);
            stroke.setAlpha(alpha);
        }

        @Override
        public void setColorFilter(ColorFilter cf) {
            fill.setColorFilter(cf);
            stroke.setColorFilter(cf);
        }

        @Override
        public int getOpacity() {
            return PixelFormat.TRANSLUCENT;
        }
    }

    /** 页首背景：右上角一团主色光晕 + 自上而下淡出的细网格 + 右下角三级台阶。 */
    private static final class HeroDrawable extends Drawable {
        private final float cell, glowR;
        private final Paint glow = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint block = new Paint(Paint.ANTI_ALIAS_FLAG);

        HeroDrawable(float cellPx, float glowRadiusPx) {
            cell = cellPx;
            glowR = glowRadiusPx;
            line.setStyle(Paint.Style.STROKE);
            line.setStrokeWidth(1f);
        }

        @Override
        public void draw(Canvas cv) {
            Rect b = getBounds();
            float w = b.width(), h = b.height();

            glow.setShader(new RadialGradient(b.left + w * 0.88f, b.top, glowR,
                    new int[]{0x551B5E8C, 0x221B5E8C, 0x001B5E8C},
                    new float[]{0f, 0.45f, 1f}, Shader.TileMode.CLAMP));
            cv.drawRect(b, glow);

            line.setShader(new LinearGradient(0, b.top, 0, b.bottom,
                    0x16FFFFFF, 0x00FFFFFF, Shader.TileMode.CLAMP));
            for (float x = b.left + cell; x < b.right; x += cell) {
                cv.drawLine(x, b.top, x, b.bottom, line);
            }
            for (float y = b.top + cell; y < b.bottom; y += cell) {
                cv.drawLine(b.left, y, b.right, y, line);
            }

            // 台阶：三个方块沿网格斜着排开，避开右上角的图标
            block.setShader(new LinearGradient(0, b.top, 0, b.bottom,
                    0x501B5E8C, 0x001B5E8C, Shader.TileMode.CLAMP));
            int cols = (int) (w / cell);
            int[][] steps = {{cols - 8, 4}, {cols - 6, 5}, {cols - 4, 6}};
            for (int[] s : steps) {
                if (s[0] < 0) continue;
                float x = b.left + s[0] * cell, y = b.top + s[1] * cell;
                if (y + cell > b.bottom) continue;
                cv.drawRect(x, y, x + cell, y + cell, block);
            }
        }

        @Override
        public void setAlpha(int alpha) {
            glow.setAlpha(alpha);
            line.setAlpha(alpha);
            block.setAlpha(alpha);
        }

        @Override
        public void setColorFilter(ColorFilter cf) {
            glow.setColorFilter(cf);
            line.setColorFilter(cf);
            block.setColorFilter(cf);
        }

        @Override
        public int getOpacity() {
            return PixelFormat.TRANSLUCENT;
        }
    }
}
