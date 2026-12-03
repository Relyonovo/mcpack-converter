package com.mcpack.converter;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.os.Bundle;
import android.text.InputType;
import android.util.TypedValue;
import android.view.MotionEvent;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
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
    private TextView colorBtn;
    private TextView toolBtn;
    private TextView undoBtn;
    private TextView redoBtn;

    private int selX = -1, selY = -1, selW = 0, selH = 0;
    private boolean[] selMask;
    private int frameHeight;
    private int frameCount = 1;
    private int frameIndex = 0;
    private LinearLayout frameBar;
    private float selDragX, selDragY;
    private boolean draggingSel;
    private TextView selBtn;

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
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.HORIZONTAL);
        root.setBackgroundColor(Theme.BG);

        // 左侧工具面板
        LinearLayout tools = new LinearLayout(this);
        tools.setOrientation(LinearLayout.VERTICAL);
        // 顶部留出标题栏高度，避免第一个按钮被遮挡
        tools.setPadding(dp(4), dp(44), dp(4), dp(8));
        tools.setBackgroundColor(Theme.CARD);

        toolBtn = sideButton("画笔");
        toolBtn.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { chooseTool(); }
        });
        tools.addView(toolBtn);

        TextView sizeBtn = sideButton("大小");
        sizeBtn.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { chooseSize((TextView) v); }
        });
        tools.addView(sizeBtn);

        colorBtn = sideButton("颜色");
        updateColorBtn();
        colorBtn.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { pickColor(); }
        });
        tools.addView(colorBtn);

        selBtn = sideButton("选区");
        selBtn.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { toggleSelectTool(); }
        });
        tools.addView(selBtn);

        TextView adjBtn = sideButton("调色");
        adjBtn.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { openAdjust(); }
        });
        tools.addView(adjBtn);

        tools.addView(divider());

        undoBtn = sideButton("撤销");
        undoBtn.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { doUndo(); }
        });
        tools.addView(undoBtn);

        redoBtn = sideButton("重做");
        redoBtn.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { doRedo(); }
        });
        tools.addView(redoBtn);

        tools.addView(divider());

        TextView saveBtn = sideButton("保存");
        saveBtn.setBackgroundColor(Theme.PRIMARY_DARK);
        saveBtn.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { save(); }
        });
        tools.addView(saveBtn);

        android.widget.ScrollView toolsScroll = new android.widget.ScrollView(this);
        toolsScroll.setVerticalScrollBarEnabled(false);
        toolsScroll.setBackgroundColor(Theme.CARD);
        toolsScroll.addView(tools);
        root.addView(toolsScroll, new LinearLayout.LayoutParams(dp(64),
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
        hint.setTextColor(Color.parseColor("#9AA0A6"));
        hint.setPadding(dp(8), dp(2), dp(8), dp(8));
        right.addView(hint);
        root.addView(right, new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.MATCH_PARENT, 1f));

        setContentView(root);
        updateUndoButtons();
        updateToolButtons();
    }

    /** 动画帧选择条。 */
    private android.view.View buildFrameBar() {
        android.widget.HorizontalScrollView hs = new android.widget.HorizontalScrollView(this);
        hs.setHorizontalScrollBarEnabled(false);
        frameBar = new LinearLayout(this);
        frameBar.setOrientation(LinearLayout.HORIZONTAL);
        frameBar.setPadding(dp(6), dp(6), dp(6), dp(6));
        for (int i = 0; i < frameCount; i++) {
            final int fi = i;
            android.widget.ImageView iv = new android.widget.ImageView(this);
            Bitmap frame = Bitmap.createBitmap(bitmap, 0, fi * frameHeight,
                    bitmap.getWidth(), frameHeight);
            iv.setImageBitmap(frame);
            iv.setAdjustViewBounds(true);
            iv.setScaleType(android.widget.ImageView.ScaleType.FIT_CENTER);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, dp(40));
            lp.rightMargin = dp(4);
            iv.setLayoutParams(lp);
            iv.setPadding(2, 2, 2, 2);
            iv.setBackground(Theme.shape(fi == 0 ? Theme.PRIMARY : Theme.CARD3, 6,
                    Theme.BORDER, this));
            iv.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    frameIndex = fi;
                    for (int j = 0; j < frameBar.getChildCount(); j++) {
                        frameBar.getChildAt(j).setBackground(Theme.shape(
                                j == fi ? Theme.PRIMARY : Theme.CARD3, 6, Theme.BORDER,
                                PixelEditorActivity.this));
                    }
                    canvas.invalidate();
                }
            });
            frameBar.addView(iv);
        }
        hs.addView(frameBar);
        return hs;
    }

    private TextView sideButton(String text) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextSize(13);
        t.setTextColor(Color.WHITE);
        t.setGravity(android.view.Gravity.CENTER);
        t.setPadding(0, dp(9), 0, dp(9));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(4);
        t.setLayoutParams(lp);
        return t;
    }

    private View divider() {
        View v = new View(this);
        v.setBackgroundColor(Theme.BORDER);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(1));
        lp.topMargin = dp(4);
        lp.bottomMargin = dp(6);
        v.setLayoutParams(lp);
        return v;
    }

    private void updateToolButtons() {
        if (toolBtn == null) return;
        if (tool == 0) { toolBtn.setText("画笔"); toolBtn.setBackgroundColor(Theme.PRIMARY_DARK); }
        else if (tool == 1) { toolBtn.setText("橡皮"); toolBtn.setBackgroundColor(Theme.PRIMARY_DARK); }
        else if (tool == 2) { toolBtn.setText("油漆桶"); toolBtn.setBackgroundColor(Theme.PRIMARY_DARK); }
        else if (tool == 3) { toolBtn.setText("吸管"); toolBtn.setBackgroundColor(Theme.PRIMARY_DARK); }
        else { toolBtn.setText("画笔"); toolBtn.setBackgroundColor(Theme.PRIMARY_DARK); }
    }

    private TextView button(String text) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextSize(13);
        t.setTextColor(Color.WHITE);
        t.setPadding(dp(10), dp(7), dp(10), dp(7));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.rightMargin = dp(4);
        t.setLayoutParams(lp);
        return t;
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
        tool = 4; // 转到选区模式，可继续绘制
        selBtn.setText("选区✓");
        selBtn.setBackgroundColor(Theme.PRIMARY_DARK);
        updateToolButtons();
    }

    /** 调色：亮度 / 对比度 / 饱和度。 */
    private void openAdjust() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(20), dp(8), dp(20), dp(8));

        final android.widget.SeekBar bright = seek();
        final android.widget.SeekBar contrast = seek();
        final android.widget.SeekBar sat = seek();
        box.addView(label("亮度"));
        box.addView(bright);
        box.addView(label("对比度"));
        box.addView(contrast);
        box.addView(label("饱和度"));
        box.addView(sat);

        new AlertDialog.Builder(this)
                .setTitle("调色" + (selW > 0 ? "（应用选区）" : "（全图）"))
                .setView(box)
                .setPositiveButton("应用", new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface d, int which) {
                        applyAdjust(bright.getProgress() - 100,
                                contrast.getProgress() - 100,
                                sat.getProgress() - 100);
                    }
                })
                .setNegativeButton("取消", null)
                .show();
    }

    private TextView label(String t) {
        TextView v = new TextView(this);
        v.setText(t);
        v.setTextSize(12);
        v.setTextColor(Color.parseColor("#9AA0A6"));
        v.setPadding(0, dp(6), 0, 0);
        return v;
    }

    private android.widget.SeekBar seek() {
        android.widget.SeekBar b = new android.widget.SeekBar(this);
        b.setMax(200);
        b.setProgress(100);
        return b;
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

    private void updateColorBtn() {
        String hex = String.format("#%08X", color);
        colorBtn.setText(tool == 1 ? "橡皮" : "颜色");
        colorBtn.setBackgroundColor(tool == 1 ? Color.parseColor("#37474F") : color);
        colorBtn.setTextColor(contrastColor(tool == 1 ? 0xFF37474F : color));
    }

    private int contrastColor(int c) {
        int r = (c >> 16) & 0xFF, g = (c >> 8) & 0xFF, b = c & 0xFF;
        return (r * 299 + g * 587 + b * 114) / 1000 > 150 ? Color.BLACK : Color.WHITE;
    }

    private void toggleSelectTool() {
        if (tool == 4) {
            tool = 0;
            selX = -1;
            selW = 0;
            selH = 0;
            selMask = null;
            draggingSel = false;
            selBtn.setText("选区");
            selBtn.setBackgroundColor(0);
        } else {
            tool = 4;
            selBtn.setText("选区✓");
            selBtn.setBackgroundColor(Theme.PRIMARY_DARK);
        }
        updateToolButtons();
        canvas.invalidate();
    }

    private void chooseTool() {
        String[] names = {"画笔", "橡皮", "油漆桶", "吸管", "魔棒"};
        new AlertDialog.Builder(this)
                .setTitle("工具")
                .setItems(names, new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface d, int which) {
                        tool = which;
                        selBtn.setText("选区");
                        selBtn.setBackgroundColor(0);
                        updateToolButtons();
                        updateColorBtn();
                    }
                })
                .show();
    }

    private void chooseSize(final TextView btn) {
        final int[] sizes = {1, 2, 3, 4, 6, 8};
        String[] names = {"1 像素", "2 像素", "3 像素", "4 像素", "6 像素", "8 像素"};
        new AlertDialog.Builder(this)
                .setTitle("画笔大小")
                .setItems(names, new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface d, int which) {
                        brushSize = sizes[which];
                        btn.setText("大小 " + brushSize);
                    }
                })
                .show();
    }

    private void pickColor() {
        final android.view.View picker = buildColorPicker();
        new AlertDialog.Builder(this)
                .setTitle("颜色")
                .setView(picker)
                .setPositiveButton("确定", new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface d, int which) {
                        tool = 0;
                        updateToolButtons();
                        updateColorBtn();
                    }
                })
                .setNegativeButton("取消", null)
                .setNeutralButton("输入色值", new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface d, int which) { askHex(); }
                })
                .show();
    }

    private android.view.View buildColorPicker() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(16), dp(8), dp(16), dp(8));

        final ColorWheel wheel = new ColorWheel();
        wheel.setColor(color);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(220));
        box.addView(wheel, lp);

        final TextView preview = new TextView(this);
        preview.setTextSize(12);
        preview.setTextColor(Color.WHITE);
        preview.setPadding(0, dp(8), 0, 0);
        wheel.onChange = new Runnable() {
            public void run() {
                color = wheel.currentColor();
                preview.setText(String.format("#%08X", color));
                preview.setBackgroundColor(color);
                updateColorBtn();
            }
        };
        wheel.onChange.run();
        box.addView(preview);

        // 常用色网格
        LinearLayout grid = new LinearLayout(this);
        grid.setOrientation(LinearLayout.VERTICAL);
        for (int row = 0; row < 4; row++) {
            LinearLayout line = new LinearLayout(this);
            for (int col = 0; col < 8; col++) {
                final int c = PRESET[(row * 8 + col) % PRESET.length];
                View sw = new View(this);
                sw.setBackgroundColor(c);
                LinearLayout.LayoutParams sl = new LinearLayout.LayoutParams(
                        dp(24), dp(24));
                sl.rightMargin = dp(2);
                sl.topMargin = dp(4);
                sw.setLayoutParams(sl);
                sw.setOnClickListener(new View.OnClickListener() {
                    public void onClick(View v) {
                        color = c;
                        wheel.setColor(c);
                        updateColorBtn();
                        preview.setText(String.format("#%08X", c));
                        preview.setBackgroundColor(c);
                    }
                });
                line.addView(sw);
            }
            grid.addView(line);
        }
        box.addView(grid);
        return box;
    }

    private void askHex() {
        final EditText input = new EditText(this);
        input.setInputType(InputType.TYPE_CLASS_TEXT);
        input.setHint("RRGGBB 或 AARRGGBB");
        input.setText(String.format("%06X", color & 0xFFFFFF));
        new AlertDialog.Builder(this)
                .setTitle("颜色值")
                .setView(input)
                .setPositiveButton("确定", new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface d, int which) {
                        String v = input.getText().toString().trim();
                        if (v.startsWith("#")) v = v.substring(1);
                        try {
                            long val = Long.parseLong(v, 16);
                            if (v.length() <= 6) color = 0xFF000000 | (int) val;
                            else color = (int) val;
                            tool = 0;
                            toolBtn.setText("画笔");
                            updateColorBtn();
                        } catch (Throwable ignored) { }
                    }
                })
                .setNegativeButton("取消", null)
                .show();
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
        if (undoBtn != null) undoBtn.setAlpha(undo.isEmpty() ? 0.4f : 1f);
        if (redoBtn != null) redoBtn.setAlpha(redo.isEmpty() ? 0.4f : 1f);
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
            new AlertDialog.Builder(this)
                    .setTitle("保存失败")
                    .setMessage(String.valueOf(t.getMessage()))
                    .setPositiveButton("好", null)
                    .show();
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
