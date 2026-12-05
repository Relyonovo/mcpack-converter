package com.mcpack.converter;

import android.app.Activity;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.text.InputType;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;

import java.io.File;
import java.io.FileOutputStream;
import java.util.ArrayDeque;
import java.util.Deque;

/** 像素编辑器：画笔 / 橡皮 / 油漆桶 / 吸管，支持缩放、撤销。 */
public class PixelEditorActivity extends Activity {

    private Bitmap bitmap;
    private String savePath;
    private int color = Color.BLACK;
    private int tool = 0;          // 0 画笔 1 橡皮 2 油漆桶 3 吸管
    private int brushSize = 1;

    private PixelView canvas;
    /** 顶栏的撤销 / 重做图标按钮。 */
    private ImageView undoBtn;
    private ImageView redoBtn;
    /** 左栏工具轨条目。 */
    private ToolItem brushItem;
    private ToolItem eraserItem;
    private ToolItem fillItem;
    private ToolItem pickerItem;
    private ToolItem wandItem;
    private ToolItem sizeItem;
    private ToolItem colorItem;
    private ToolItem selItem;
    /** 「选区」条目是否处于选中态（原先记在 selBtn 的文字与底色上）。 */
    private boolean selOn;
    /** 颜色对话框里的色轮与预览（对话框打开期间有效）。 */
    private ColorWheel wheel;
    private TextView preview;

    private int selX = -1, selY = -1, selW = 0, selH = 0;
    private boolean[] selMask;
    private int frameHeight;
    private int frameCount = 1;
    private int frameIndex = 0;
    private LinearLayout frameBar;
    private float selDragX, selDragY;
    private boolean draggingSel;

    private final Deque<int[]> undo = new ArrayDeque<int[]>();
    private final Deque<int[]> redo = new ArrayDeque<int[]>();

    private static final int[] PRESET = {
            0xFF000000, 0xFFFFFFFF, 0xFFFF0000, 0xFF00FF00, 0xFF0000FF,
            0xFFFFFF00, 0xFF00FFFF, 0xFFFF00FF, 0xFF808080, 0xFFC0C0C0,
            0xFF800000, 0xFF008000, 0xFF000080, 0xFF808000, 0xFF008080,
            0xFF800080, 0xFFFFA500, 0xFF8B4513, 0xFF00FF7F, 0xFF4B0082
    };

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Logger.init(this);
        String path = getIntent().getStringExtra("path");
        savePath = getIntent().getStringExtra("save");
        try {
            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inPreferredConfig = Bitmap.Config.ARGB_8888;
            Bitmap src = BitmapFactory.decodeFile(path, opts);
            if (src != null) bitmap = src.copy(Bitmap.Config.ARGB_8888, true);
        } catch (Throwable ignored) { }
        if (bitmap == null) {
            android.widget.Toast.makeText(this,
                    "这张图无法解码（可能不是标准 PNG）", android.widget.Toast.LENGTH_LONG).show();
            finish();
            return;
        }
        frameHeight = bitmap.getHeight();
        loadAnimationMeta(path);
        buildUi();
    }

    /** 读取同名 .mcmeta，解析动画帧高度。 */
    private void loadAnimationMeta(String path) {
        try {
            java.io.File meta = new java.io.File(path + ".mcmeta");
            if (!meta.exists()) return;
            java.io.ByteArrayOutputStream bos = new java.io.ByteArrayOutputStream();
            java.io.FileInputStream in = new java.io.FileInputStream(meta);
            byte[] buf = new byte[4096];
            int n;
            while ((n = in.read(buf)) > 0) bos.write(buf, 0, n);
            in.close();
            org.json.JSONObject o = new org.json.JSONObject(new String(bos.toByteArray(), "UTF-8"));
            org.json.JSONObject anim = o.optJSONObject("animation");
            if (anim == null) return;
            int fh = anim.optInt("frameHeight", 0);
            if (fh <= 0) {
                org.json.JSONArray h = anim.optJSONArray("height");
                if (h != null && h.length() > 0) fh = h.optInt(0, 0);
            }
            if (fh <= 0) {
                // 未声明 frameHeight 时按帧数推算
                org.json.JSONArray frames = anim.optJSONArray("frames");
                if (frames != null && frames.length() > 0) {
                    fh = bitmap.getHeight() / frames.length();
                }
            }
            if (fh > 0 && fh <= bitmap.getHeight() && bitmap.getHeight() % fh == 0) {
                frameHeight = fh;
                frameCount = bitmap.getHeight() / fh;
                if (frameCount > 1) frameIndex = 0;
            }
        } catch (Throwable ignored) { }
    }

    private void buildUi() {
        undoBtn = Theme.iconButton(this, R.drawable.ic_undo, Theme.TEXT2);
        undoBtn.setContentDescription("撤销");
        undoBtn.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { doUndo(); }
        });
        redoBtn = Theme.iconButton(this, R.drawable.ic_redo, Theme.TEXT2);
        redoBtn.setContentDescription("重做");
        redoBtn.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { doRedo(); }
        });
        TextView saveBtn = Theme.textButton(this, "保存", Theme.ACCENT);
        saveBtn.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { save(); }
        });

        LinearLayout page = Theme.page(this);
        page.addView(Theme.topBar(this, "像素编辑", undoBtn, redoBtn, saveBtn));

        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.HORIZONTAL);
        page.addView(body, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        // 左侧工具轨
        LinearLayout tools = new LinearLayout(this);
        tools.setOrientation(LinearLayout.VERTICAL);
        tools.setPadding(dp(6), dp(6), dp(6), dp(6));

        brushItem = addTool(tools, R.drawable.ic_brush, "画笔", false,
                new View.OnClickListener() {
                    public void onClick(View v) { setTool(0); }
                });
        eraserItem = addTool(tools, R.drawable.ic_auto_fix_normal, "橡皮", false,
                new View.OnClickListener() {
                    public void onClick(View v) { setTool(1); }
                });
        fillItem = addTool(tools, R.drawable.ic_format_color_fill, "油漆桶", false,
                new View.OnClickListener() {
                    public void onClick(View v) { setTool(2); }
                });
        pickerItem = addTool(tools, R.drawable.ic_colorize, "吸管", false,
                new View.OnClickListener() {
                    public void onClick(View v) { setTool(3); }
                });
        wandItem = addTool(tools, R.drawable.ic_auto_fix_high, "魔棒", false,
                new View.OnClickListener() {
                    public void onClick(View v) { setTool(5); }
                });
        sizeItem = addTool(tools, R.drawable.ic_line_weight, "大小", false,
                new View.OnClickListener() {
                    public void onClick(View v) { cycleSize(); }
                });
        colorItem = addTool(tools, R.drawable.ic_palette, "颜色", true,
                new View.OnClickListener() {
                    public void onClick(View v) { pickColor(); }
                });
        updateColorBtn();
        selItem = addTool(tools, R.drawable.ic_select_all, "选区", false,
                new View.OnClickListener() {
                    public void onClick(View v) { toggleSelectTool(); }
                });
        addTool(tools, R.drawable.ic_tune, "调色", false,
                new View.OnClickListener() {
                    public void onClick(View v) { openAdjust(); }
                });

        ScrollView rail = new ScrollView(this);
        rail.setVerticalScrollBarEnabled(false);
        rail.setBackgroundColor(Theme.CARD);
        rail.addView(tools, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        body.addView(rail, new LinearLayout.LayoutParams(dp(72),
                LinearLayout.LayoutParams.MATCH_PARENT));

        LinearLayout right = new LinearLayout(this);
        right.setOrientation(LinearLayout.VERTICAL);
        canvas = new PixelView();
        right.addView(canvas, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));
        if (frameCount > 1) {
            right.addView(buildFrameBar());
        }

        TextView hint = new TextView(this);
        hint.setText(bitmap.getWidth() + "×" + bitmap.getHeight()
                + " · 单指绘制，双指缩放/平移");
        hint.setTextSize(11);
        hint.setTextColor(Theme.TEXT2);
        hint.setPadding(dp(8), dp(2), dp(8), dp(8));
        right.addView(hint);
        body.addView(right, new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.MATCH_PARENT, 1f));

        setContentView(page);
        updateUndoButtons();
        updateToolButtons();
    }

    /** 动画帧选择条。 */
    private View buildFrameBar() {
        HorizontalScrollView hs = new HorizontalScrollView(this);
        hs.setHorizontalScrollBarEnabled(false);
        frameBar = new LinearLayout(this);
        frameBar.setOrientation(LinearLayout.HORIZONTAL);
        frameBar.setPadding(dp(6), dp(6), dp(6), dp(6));
        for (int i = 0; i < frameCount; i++) {
            final int fi = i;
            ImageView iv = new ImageView(this);
            Bitmap frame = Bitmap.createBitmap(bitmap, 0, fi * frameHeight,
                    bitmap.getWidth(), frameHeight);
            iv.setImageBitmap(frame);
            iv.setAdjustViewBounds(true);
            iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, dp(40));
            lp.rightMargin = dp(4);
            iv.setLayoutParams(lp);
            iv.setPadding(2, 2, 2, 2);
            iv.setBackground(frameBg(fi == frameIndex));
            iv.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    frameIndex = fi;
                    for (int j = 0; j < frameBar.getChildCount(); j++) {
                        frameBar.getChildAt(j).setBackground(frameBg(j == fi));
                    }
                    canvas.invalidate();
                }
            });
            frameBar.addView(iv);
        }
        hs.addView(frameBar);
        return hs;
    }

    /** 帧缩略图底：当前帧主色，其余 CARD2 + 描边。 */
    private Drawable frameBg(boolean current) {
        return current ? Theme.shape(Theme.PRIMARY, 6, Theme.PRIMARY, this)
                : Theme.shape(Theme.CARD2, 6, Theme.BORDER, this);
    }

    /** 工具轨条目：图标在上、文字在下，选中态为主色底 + 白字。 */
    private final class ToolItem {
        final LinearLayout view;
        final ImageView icon;
        final TextView label;
        private final View swatch;

        ToolItem(int iconRes, String text, boolean withSwatch) {
            view = new LinearLayout(PixelEditorActivity.this);
            view.setOrientation(LinearLayout.VERTICAL);
            view.setGravity(Gravity.CENTER);
            view.setClickable(true);
            view.setFocusable(true);
            view.setContentDescription(text);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, dp(56));
            lp.bottomMargin = dp(4);
            view.setLayoutParams(lp);

            icon = Theme.icon(PixelEditorActivity.this, iconRes, Theme.TEXT2, 22);
            if (withSwatch) {
                LinearLayout top = new LinearLayout(PixelEditorActivity.this);
                top.setOrientation(LinearLayout.HORIZONTAL);
                top.setGravity(Gravity.CENTER_VERTICAL);
                top.addView(icon);
                swatch = new View(PixelEditorActivity.this);
                LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(dp(12), dp(12));
                slp.leftMargin = dp(5);
                swatch.setLayoutParams(slp);
                top.addView(swatch);
                view.addView(top);
            } else {
                swatch = null;
                view.addView(icon);
            }

            label = new TextView(PixelEditorActivity.this);
            label.setText(text);
            label.setTextSize(11);
            label.setGravity(Gravity.CENTER);
            label.setSingleLine(true);
            LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT);
            llp.topMargin = dp(3);
            view.addView(label, llp);

            setOn(false);
        }

        void setOn(boolean on) {
            view.setBackground(Theme.ripple(on ? Theme.PRIMARY : 0, 12, 0,
                    PixelEditorActivity.this));
            icon.setImageTintList(ColorStateList.valueOf(
                    on ? Theme.PRIMARY_TEXT : Theme.TEXT2));
            label.setTextColor(on ? Theme.PRIMARY_TEXT : Theme.TEXT2);
        }

        void setText(String text) {
            label.setText(text);
            view.setContentDescription(text);
        }

        /** 当前颜色小色块（仅「颜色」条目有）。 */
        void setSwatch(int c) {
            if (swatch == null) return;
            swatch.setBackground(Theme.shape(c, 99, Theme.BORDER,
                    PixelEditorActivity.this));
        }
    }

    private ToolItem addTool(LinearLayout tools, int iconRes, String text,
                             boolean withSwatch, View.OnClickListener click) {
        ToolItem item = new ToolItem(iconRes, text, withSwatch);
        item.view.setOnClickListener(click);
        tools.addView(item.view);
        return item;
    }

    private void updateToolButtons() {
        if (brushItem == null) return;
        brushItem.setOn(tool == 0);
        eraserItem.setOn(tool == 1);
        fillItem.setOn(tool == 2);
        pickerItem.setOn(tool == 3);
        wandItem.setOn(tool == 5);
        selItem.setOn(selOn);
    }

    /** 魔棒：选中与点击处同色连通的所有像素。 */
    private void magicWand(int sx, int sy) {
        int w = bitmap.getWidth();
        int h = bitmap.getHeight();
        int[] px = new int[w * h];
        bitmap.getPixels(px, 0, w, 0, 0, w, h);
        int target = px[sy * w + sx];
        boolean[] mask = new boolean[w * h];
        ArrayDeque<Integer> q = new ArrayDeque<Integer>();
        q.add(sy * w + sx);
        int minX = w, minY = h, maxX = -1, maxY = -1;
        while (!q.isEmpty()) {
            int idx = q.poll();
            if (mask[idx] || px[idx] != target) continue;
            mask[idx] = true;
            int x = idx % w, y = idx / w;
            if (x < minX) minX = x;
            if (x > maxX) maxX = x;
            if (y < minY) minY = y;
            if (y > maxY) maxY = y;
            if (x > 0) q.add(idx - 1);
            if (x < w - 1) q.add(idx + 1);
            if (y > 0) q.add(idx - w);
            if (y < h - 1) q.add(idx + w);
        }
        selMask = mask;
        selX = minX;
        selY = minY;
        selW = maxX - minX + 1;
        selH = maxY - minY + 1;
        // 留在魔棒模式：可以接着点别处重新选区；想画就点画笔，画笔只会在选区里画
    }

    /** 调色：亮度 / 对比度 / 饱和度。 */
    private void openAdjust() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(22), 0, dp(22), dp(4));

        final SeekBar bright = Theme.seek(this, 200, 100);
        final SeekBar contrast = Theme.seek(this, 200, 100);
        final SeekBar sat = Theme.seek(this, 200, 100);
        box.addView(Theme.label(this, "亮度"));
        box.addView(bright);
        box.addView(Theme.label(this, "对比度"));
        box.addView(contrast);
        box.addView(Theme.label(this, "饱和度"));
        box.addView(sat);

        Theme.customDialog(this, "调色" + (selW > 0 ? "（应用选区）" : "（全图）"), box,
                "应用", new Theme.Action() {
                    public void run() {
                        applyAdjust(bright.getProgress() - 100,
                                contrast.getProgress() - 100,
                                sat.getProgress() - 100);
                    }
                });
    }

    private void applyAdjust(int bright, int contrast, int sat) {
        if (bright == 0 && contrast == 0 && sat == 0) return;
        pushUndo();
        int w = bitmap.getWidth();
        int h = bitmap.getHeight();
        int[] px = new int[w * h];
        bitmap.getPixels(px, 0, w, 0, 0, w, h);
        float cb = 1f + bright / 100f;
        float cc = 1f + contrast / 100f;
        float cs = 1f + sat / 100f;
        float[] hsv = new float[3];
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                if (frameCount > 1 && (y < frameIndex * frameHeight
                        || y >= (frameIndex + 1) * frameHeight)) continue;
                if (selMask != null && !selMask[y * w + x]) continue;
                if (selMask == null && selW > 0 && (x < selX || y < selY || x >= selX + selW || y >= selY + selH)) continue;
                int c = px[y * w + x];
                int a = (c >>> 24);
                if (a == 0) continue;
                int r = (c >> 16) & 0xFF, g = (c >> 8) & 0xFF, bl = c & 0xFF;
                // 亮度
                r = clamp((int) (r * cb));
                g = clamp((int) (g * cb));
                bl = clamp((int) (bl * cb));
                // 对比度
                r = clamp((int) ((r - 128) * cc + 128));
                g = clamp((int) ((g - 128) * cc + 128));
                bl = clamp((int) ((bl - 128) * cc + 128));
                int out = (a << 24) | (r << 16) | (g << 8) | bl;
                if (cs != 1f) {
                    Color.colorToHSV(out, hsv);
                    hsv[1] = Math.max(0f, Math.min(1f, hsv[1] * cs));
                    out = Color.HSVToColor(a, hsv);
                }
                px[y * w + x] = out;
            }
        }
        bitmap.setPixels(px, 0, w, 0, 0, w, h);
        canvas.invalidate();
    }

    private int clamp(int v) {
        return v < 0 ? 0 : (v > 255 ? 255 : v);
    }

    /** 「颜色」条目上的小色块：画笔当前颜色；橡皮状态下显示中性灰。 */
    private void updateColorBtn() {
        if (colorItem == null) return;
        colorItem.setSwatch(tool == 1 ? Theme.TEXT3 : color);
    }

    private int contrastColor(int c) {
        int r = (c >> 16) & 0xFF, g = (c >> 8) & 0xFF, b = c & 0xFF;
        return (r * 299 + g * 587 + b * 114) / 1000 > 150 ? Color.BLACK : Color.WHITE;
    }

    /** 点工具条目直接切换工具，不再弹列表。 */
    private void setTool(int t) {
        tool = t;
        selOn = false;
        updateToolButtons();
        updateColorBtn();
    }

    /** 点「大小」循环切 1→2→3→4→6→8。 */
    private void cycleSize() {
        final int[] sizes = {1, 2, 3, 4, 6, 8};
        int next = 1;
        for (int i = 0; i < sizes.length; i++) {
            if (sizes[i] == brushSize) {
                next = sizes[(i + 1) % sizes.length];
                break;
            }
        }
        brushSize = next;
        sizeItem.setText("大小 " + brushSize);
    }

    private void toggleSelectTool() {
        if (tool == 4) {
            tool = 0;
            selX = -1;
            selW = 0;
            selH = 0;
            selMask = null;
            draggingSel = false;
            selOn = false;
        } else {
            tool = 4;
            selOn = true;
        }
        updateToolButtons();
        canvas.invalidate();
    }

    private void pickColor() {
        final View picker = buildColorPicker();
        Theme.customDialog(this, "颜色", picker, "确定", new Theme.Action() {
            public void run() {
                tool = 0;
                updateToolButtons();
                updateColorBtn();
            }
        });
    }

    private View buildColorPicker() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(22), 0, dp(22), dp(4));

        final ColorWheel w = new ColorWheel();
        w.setColor(color);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(220));
        box.addView(w, lp);

        final TextView pv = new TextView(this);
        pv.setTextSize(12);
        pv.setGravity(Gravity.CENTER);
        pv.setPadding(0, dp(8), 0, dp(8));
        LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        plp.topMargin = dp(4);
        box.addView(pv, plp);
        wheel = w;
        preview = pv;
        w.onChange = new Runnable() {
            public void run() {
                color = w.currentColor();
                showPreview(pv, color);
                updateColorBtn();
            }
        };
        w.onChange.run();

        // 常用色网格
        LinearLayout grid = new LinearLayout(this);
        grid.setOrientation(LinearLayout.VERTICAL);
        for (int row = 0; row < 4; row++) {
            LinearLayout line = new LinearLayout(this);
            for (int col = 0; col < 8; col++) {
                final int c = PRESET[(row * 8 + col) % PRESET.length];
                View sw = new View(this);
                sw.setBackground(Theme.ripple(c, 6, Theme.BORDER, this));
                LinearLayout.LayoutParams sl = new LinearLayout.LayoutParams(
                        dp(24), dp(24));
                sl.rightMargin = dp(2);
                sl.topMargin = dp(4);
                sw.setLayoutParams(sl);
                sw.setOnClickListener(new View.OnClickListener() {
                    public void onClick(View v) {
                        color = c;
                        w.setColor(c);
                        updateColorBtn();
                        showPreview(pv, c);
                    }
                });
                line.addView(sw);
            }
            grid.addView(line);
        }
        box.addView(grid);

        // 输入色值：Theme.customDialog 只有「取消 / 确定」两个按钮，这里补一个入口
        TextView hex = Theme.textButton(this, "输入色值", Theme.ACCENT);
        hex.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { askHex(); }
        });
        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        hlp.topMargin = dp(6);
        box.addView(hex, hlp);
        return box;
    }

    /** 颜色对话框里的色值预览：色块底 + 对比色文字。 */
    private void showPreview(TextView pv, int c) {
        pv.setText(String.format("#%08X", c));
        pv.setBackground(Theme.shape(c, 8, Theme.BORDER, this));
        pv.setTextColor(contrastColor(c));
    }

    /** 输入色值确认后：把仍开着的颜色对话框同步到新颜色。 */
    private void syncPicker() {
        if (wheel == null) return;
        wheel.setColor(color);
        showPreview(preview, color);
    }

    private void askHex() {
        final EditText input = Theme.field(this, "RRGGBB 或 AARRGGBB");
        input.setInputType(InputType.TYPE_CLASS_TEXT);
        input.setText(String.format("%06X", color & 0xFFFFFF));
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(22), 0, dp(22), dp(4));
        box.addView(input);
        Theme.customDialog(this, "颜色值", box, "确定", new Theme.Action() {
            public void run() {
                String v = input.getText().toString().trim();
                if (v.startsWith("#")) v = v.substring(1);
                try {
                    long val = Long.parseLong(v, 16);
                    if (v.length() <= 6) color = 0xFF000000 | (int) val;
                    else color = (int) val;
                    tool = 0;
                    updateToolButtons();
                    updateColorBtn();
                    syncPicker();
                } catch (Throwable ignored) { }
            }
        });
    }

    private void pushUndo() {
        int[] px = new int[bitmap.getWidth() * bitmap.getHeight()];
        bitmap.getPixels(px, 0, bitmap.getWidth(), 0, 0,
                bitmap.getWidth(), bitmap.getHeight());
        undo.push(px);
        while (undo.size() > 20) undo.removeLast();
        redo.clear();
        updateUndoButtons();
    }

    private void doUndo() {
        if (undo.isEmpty()) return;
        int[] px = new int[bitmap.getWidth() * bitmap.getHeight()];
        bitmap.getPixels(px, 0, bitmap.getWidth(), 0, 0,
                bitmap.getWidth(), bitmap.getHeight());
        redo.push(px);
        int[] prev = undo.pop();
        bitmap.setPixels(prev, 0, bitmap.getWidth(), 0, 0,
                bitmap.getWidth(), bitmap.getHeight());
        canvas.invalidate();
        updateUndoButtons();
    }

    private void doRedo() {
        if (redo.isEmpty()) return;
        int[] px = new int[bitmap.getWidth() * bitmap.getHeight()];
        bitmap.getPixels(px, 0, bitmap.getWidth(), 0, 0,
                bitmap.getWidth(), bitmap.getHeight());
        undo.push(px);
        int[] next = redo.pop();
        bitmap.setPixels(next, 0, bitmap.getWidth(), 0, 0,
                bitmap.getWidth(), bitmap.getHeight());
        canvas.invalidate();
        updateUndoButtons();
    }

    private void updateUndoButtons() {
        if (undoBtn != null) Theme.enabled(undoBtn, !undo.isEmpty());
        if (redoBtn != null) Theme.enabled(redoBtn, !redo.isEmpty());
    }

    private void save() {
        try {
            File out = new File(savePath);
            File parent = out.getParentFile();
            if (parent != null && !parent.exists()) parent.mkdirs();
            FileOutputStream fos = new FileOutputStream(out);
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, fos);
            fos.close();
            Logger.i("编辑", "保存贴图：" + bitmap.getWidth() + "×" + bitmap.getHeight());
            setResult(RESULT_OK);
            finish();
        } catch (Throwable t) {
            Theme.messageDialog(this, "保存失败", String.valueOf(t.getMessage()));
        }
    }

    private int dp(int v) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v,
                getResources().getDisplayMetrics());
    }

    /** HSV 全色选择器：上方色相条，下方饱和度/明度方块。 */
    private class ColorWheel extends View {
        float hue = 0f, sat = 1f, val = 1f;
        Runnable onChange;
        private Paint p = new Paint();
        private Bitmap hueBmp, svBmp;
        private int wheelW, wheelH, barH;

        ColorWheel() {
            super(PixelEditorActivity.this);
        }

        void setColor(int c) {
            float[] hsv = new float[3];
            Color.colorToHSV(c, hsv);
            hue = hsv[0];
            sat = hsv[1];
            val = hsv[2];
            rebuild();
        }

        int currentColor() {
            return Color.HSVToColor(new float[]{hue, sat, val});
        }

        @Override
        protected void onSizeChanged(int w, int h, int ow, int oh) {
            super.onSizeChanged(w, h, ow, oh);
            wheelW = w;
            wheelH = h;
            barH = Math.max(dp(28), h / 6);
            rebuild();
        }

        private void rebuild() {
            if (wheelW <= 0) return;
            int svH = wheelH - barH - dp(8);
            if (svH <= 0) return;
            // 色相条
            int[] huePx = new int[wheelW];
            for (int x = 0; x < wheelW; x++) {
                huePx[x] = Color.HSVToColor(new float[]{x * 360f / wheelW, 1f, 1f});
            }
            hueBmp = Bitmap.createBitmap(wheelW, barH, Bitmap.Config.ARGB_8888);
            for (int y = 0; y < barH; y++) {
                hueBmp.setPixels(huePx, 0, wheelW, 0, y, wheelW, 1);
            }
            // SV 方块（按当前色相）
            int[] svPx = new int[wheelW * svH];
            for (int y = 0; y < svH; y++) {
                float v = 1f - (float) y / svH;
                for (int x = 0; x < wheelW; x++) {
                    float sk = (float) x / wheelW;
                    svPx[y * wheelW + x] = Color.HSVToColor(new float[]{hue, sk, v});
                }
            }
            svBmp = Bitmap.createBitmap(wheelW, svH, Bitmap.Config.ARGB_8888);
            svBmp.setPixels(svPx, 0, wheelW, 0, 0, wheelW, svH);
            invalidate();
        }

        @Override
        protected void onDraw(Canvas c) {
            if (hueBmp != null) c.drawBitmap(hueBmp, 0, 0, null);
            int svH = wheelH - barH - dp(8);
            if (svBmp != null) c.drawBitmap(svBmp, 0, barH + dp(8), null);
            // 标记当前色位置
            float markY = barH + dp(8) + (1f - val) * svH;
            float markX = sat * wheelW;
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(3f);
            p.setColor(Color.WHITE);
            c.drawCircle(Math.max(2, Math.min(wheelW - 2, markX)),
                    Math.max(barH + dp(8) + 2, Math.min(barH + dp(8) + svH - 2, markY)),
                    dp(7), p);
            p.setColor(Color.BLACK);
            p.setStrokeWidth(1f);
            c.drawCircle(Math.max(2, Math.min(wheelW - 2, markX)),
                    Math.max(barH + dp(8) + 2, Math.min(barH + dp(8) + svH - 2, markY)),
                    dp(7), p);
        }

        @Override
        public boolean onTouchEvent(MotionEvent e) {
            if (e.getAction() != MotionEvent.ACTION_DOWN
                    && e.getAction() != MotionEvent.ACTION_MOVE) return true;
            int svH = wheelH - barH - dp(8);
            float x = Math.max(0, Math.min(wheelW - 1, e.getX()));
            float y = e.getY();
            if (y < barH) {
                hue = x * 360f / wheelW;
                rebuild();
            } else if (y >= barH + dp(8) && svH > 0) {
                float yy = Math.min(svH - 1, y - barH - dp(8));
                sat = x / wheelW;
                val = 1f - yy / svH;
            }
            if (onChange != null) onChange.run();
            invalidate();
            return true;
        }
    }

    /** 画布：缩放、平移、绘制。 */
    private class PixelView extends View {
        private float zoom = 1f;
        private float panX, panY;
        private boolean fitDone;
        private Paint paint = new Paint();
        private Paint grid = new Paint();

        private int activePointerId = -1;
        private float downX, downY, lastX, lastY;
        private float pinchStartDist;
        private float pinchStartZoom;
        private boolean multiTouch;

        PixelView() {
            super(PixelEditorActivity.this);
            paint.setFilterBitmap(false);
            grid.setColor(0x33FFFFFF);
            grid.setStrokeWidth(1f);
        }

        @Override
        protected void onSizeChanged(int w, int h, int ow, int oh) {
            super.onSizeChanged(w, h, ow, oh);
            if (!fitDone && w > 0 && h > 0) {
                float sx = (float) w / bitmap.getWidth();
                float sy = (float) h / bitmap.getHeight();
                zoom = Math.min(sx, sy);
                if (zoom >= 2f) zoom = (float) Math.floor(zoom);
                panX = (w - bitmap.getWidth() * zoom) / 2f;
                panY = (h - bitmap.getHeight() * zoom) / 2f;
                fitDone = true;
            }
        }

        @Override
        protected void onDraw(Canvas c) {
            c.drawColor(Theme.BG);
            RectF dst = new RectF(panX, panY,
                    panX + bitmap.getWidth() * zoom, panY + bitmap.getHeight() * zoom);
            c.drawBitmap(bitmap, null, dst, paint);
            if (selW > 0) {
                Paint sp = new Paint();
                sp.setStyle(Paint.Style.STROKE);
                sp.setStrokeWidth(2f);
                sp.setColor(0xFFFFEB3B);
                sp.setPathEffect(new android.graphics.DashPathEffect(new float[]{6f, 4f}, 0));
                c.drawRect(panX + selX * zoom, panY + selY * zoom,
                        panX + (selX + selW) * zoom, panY + (selY + selH) * zoom, sp);
            }
            if (zoom >= 8f) {
                for (int x = 0; x <= bitmap.getWidth(); x++) {
                    float sx = panX + x * zoom;
                    c.drawLine(sx, dst.top, sx, dst.bottom, grid);
                }
                for (int y = 0; y <= bitmap.getHeight(); y++) {
                    float sy = panY + y * zoom;
                    c.drawLine(dst.left, sy, dst.right, sy, grid);
                }
            }
        }

        private void paintAt(float sx, float sy) {
            int ix = (int) Math.floor((sx - panX) / zoom);
            int iy = (int) Math.floor((sy - panY) / zoom);
            if (ix < 0 || iy < 0 || ix >= bitmap.getWidth() || iy >= bitmap.getHeight()) return;
            if (frameCount > 1) {
                int fy0 = frameIndex * frameHeight;
                int fy1 = fy0 + frameHeight;
                if (fy0 < 0 || fy1 > bitmap.getHeight()) {
                    frameIndex = 0;
                    fy0 = 0;
                    fy1 = frameHeight;
                }
                if (iy < fy0 || iy >= fy1) return;
            }
            if (selMask != null) {
                if (!selMask[iy * bitmap.getWidth() + ix]) return;
            } else if (selW > 0 && (ix < selX || iy < selY
                    || ix >= selX + selW || iy >= selY + selH)) return;
            if (tool == 3) {
                color = bitmap.getPixel(ix, iy);
                tool = 0;
                updateToolButtons();
                updateColorBtn();
                return;
            }
            if (tool == 2) {
                floodFill(ix, iy);
                invalidate();
                return;
            }
            int c = tool == 1 ? 0 : color;
            int half = brushSize / 2;
            for (int dy = 0; dy < brushSize; dy++) {
                for (int dx = 0; dx < brushSize; dx++) {
                    int px = ix - half + dx;
                    int py = iy - half + dy;
                    if (px >= 0 && py >= 0 && px < bitmap.getWidth() && py < bitmap.getHeight()) {
                        bitmap.setPixel(px, py, c);
                    }
                }
            }
            invalidate();
        }

        private void floodFill(int sx, int sy) {
            int w = bitmap.getWidth();
            int h = bitmap.getHeight();
            int[] px = new int[w * h];
            bitmap.getPixels(px, 0, w, 0, 0, w, h);
            int from = px[sy * w + sx];
            int to = tool == 2 ? (brushSize == 1 ? color : color) : color;
            if (from == to) return;
            ArrayDeque<Integer> queue = new ArrayDeque<Integer>();
            queue.add(sy * w + sx);
            while (!queue.isEmpty()) {
                int idx = queue.poll();
                if (px[idx] != from) continue;
                px[idx] = to;
                int x = idx % w, y = idx / w;
                if (x > 0) queue.add(idx - 1);
                if (x < w - 1) queue.add(idx + 1);
                if (y > 0) queue.add(idx - w);
                if (y < h - 1) queue.add(idx + w);
            }
            bitmap.setPixels(px, 0, w, 0, 0, w, h);
        }

        @Override
        public boolean onTouchEvent(MotionEvent e) {
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    if (tool == 5) {
                        int mx = (int) Math.floor((e.getX() - panX) / zoom);
                        int my = (int) Math.floor((e.getY() - panY) / zoom);
                        if (mx >= 0 && my >= 0 && mx < bitmap.getWidth() && my < bitmap.getHeight()) {
                            magicWand(mx, my);
                            invalidate();
                        }
                        break;
                    }
                    if (tool == 4) {
                        draggingSel = true;
                        selDragX = (e.getX() - panX) / zoom;
                        selDragY = (e.getY() - panY) / zoom;
                        selX = (int) selDragX;
                        selY = (int) selDragY;
                        selW = 1;
                        selH = 1;
                        invalidate();
                        break;
                    }
                    if (tool != 3 && tool != 2) pushUndo();
                    activePointerId = e.getPointerId(0);
                    downX = lastX = e.getX();
                    downY = lastY = e.getY();
                    multiTouch = false;
                    if (tool == 2) pushUndo();
                    paintAt(e.getX(), e.getY());
                    break;
                case MotionEvent.ACTION_POINTER_DOWN:
                    multiTouch = true;
                    if (e.getPointerCount() >= 2) {
                        pinchStartDist = spacing(e);
                        pinchStartZoom = zoom;
                    }
                    break;
                case MotionEvent.ACTION_MOVE:
                    if (tool == 4 && draggingSel) {
                        float cx = (e.getX() - panX) / zoom;
                        float cy = (e.getY() - panY) / zoom;
                        selX = (int) Math.min(selDragX, cx);
                        selY = (int) Math.min(selDragY, cy);
                        selW = Math.max(1, (int) Math.abs(cx - selDragX));
                        selH = Math.max(1, (int) Math.abs(cy - selDragY));
                        invalidate();
                        break;
                    }
                    if (multiTouch && e.getPointerCount() >= 2) {
                        float dist = spacing(e);
                        if (pinchStartDist > 0) {
                            float nz = pinchStartZoom * (dist / pinchStartDist);
                            nz = Math.max(0.5f, Math.min(64f, nz));
                            float cx = (e.getX(0) + e.getX(1)) / 2f;
                            float cy = (e.getY(0) + e.getY(1)) / 2f;
                            float ix = (cx - panX) / zoom;
                            float iy = (cy - panY) / zoom;
                            zoom = nz;
                            panX = cx - ix * zoom;
                            panY = cy - iy * zoom;
                            invalidate();
                        }
                    } else if (tool != 3) {
                        float x = e.getX();
                        float y = e.getY();
                        // 线性插值，避免快速拖动断线
                        float dx = x - lastX, dy = y - lastY;
                        float dist = (float) Math.hypot(dx, dy);
                        int steps = Math.max(1, (int) (dist / Math.max(1f, zoom / 2f)));
                        for (int i = 1; i <= steps; i++) {
                            paintAt(lastX + dx * i / steps, lastY + dy * i / steps);
                        }
                        lastX = x;
                        lastY = y;
                    }
                    break;
                case MotionEvent.ACTION_POINTER_UP:
                    if (e.getPointerCount() <= 2) multiTouch = false;
                    break;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    multiTouch = false;
                    activePointerId = -1;
                    break;
            }
            return true;
        }

        private float spacing(MotionEvent e) {
            float dx = e.getX(0) - e.getX(1);
            float dy = e.getY(0) - e.getY(1);
            return (float) Math.hypot(dx, dy);
        }
    }
}
