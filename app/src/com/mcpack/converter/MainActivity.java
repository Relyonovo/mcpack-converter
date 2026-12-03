package com.mcpack.converter;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.content.DialogInterface;
import android.database.Cursor;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.DocumentsContract;
import android.provider.OpenableColumns;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;

public class MainActivity extends Activity {

    private static final int REQ_ZIP = 101;
    private static final int REQ_DIR = 102;

    private TextView fileValue;
    private TextView infoValue;
    private TextView targetValue;
    private TextView dirValue;
    private TextView resultView;
    private Button pickBtn;
    private Button dirBtn;
    private Button convertBtn;
    private ProgressBar progress;
    private LinearLayout root;

    private Uri zipUri;
    private String zipName;
    private int srcMajor = -1;
    private int srcMinor = 0;
    private int targetIndex = -1;
    /** 常用目标版本（选择器置顶 + 快捷按钮）。 */
    private static final String[] POPULAR = {
            "1.8.9", "1.12.2", "1.16.5", "1.18.2", "1.20.1",
            "1.20.4", "1.21.1", "1.21.4", "1.21.8"
    };
    private int skyTarget = SkyBoxConverter.KEEP;
    private TextView skyBtn;
    private Uri dirUri;
    private String dirLabel;

    private SharedPreferences prefs;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private boolean busy = false;

    private boolean dark;
    private int cardColor;
    private int accent;
    private int subColor;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        prefs = getSharedPreferences("mcpack", MODE_PRIVATE);
        dark = (getResources().getConfiguration().uiMode
                & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
        accent = dark ? Color.parseColor("#7FD4A8") : Color.parseColor("#1F7A4D");
        cardColor = dark ? Color.parseColor("#22262A") : Color.parseColor("#FFFFFF");
        subColor = dark ? Color.parseColor("#9AA3AB") : Color.parseColor("#6B737A");

        buildUi();
        restoreState();
        updateSkyText();
    }

    // ---------------------------------------------------------------- UI

    private void buildUi() {
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(Theme.BG);

        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(20), dp(46), dp(20), dp(32));
        scroll.addView(root, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // 标题 + 右上角关于（RelativeLayout 对齐规则 + 固定高度，避免测量为 0）
        android.widget.RelativeLayout header = new android.widget.RelativeLayout(this);
        TextView title = new TextView(this);
        title.setText("材质包转换器");
        title.setTextSize(28);
        title.setTypeface(null, Typeface.BOLD);
        title.setTextColor(Theme.TEXT);
        title.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                startActivity(new Intent(MainActivity.this, AboutActivity.class));
            }
        });
        android.widget.RelativeLayout.LayoutParams tlp =
                new android.widget.RelativeLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tlp.addRule(android.widget.RelativeLayout.ALIGN_PARENT_LEFT);
        tlp.addRule(android.widget.RelativeLayout.CENTER_VERTICAL);
        header.addView(title, tlp);

        android.widget.ImageView aboutBtn = new android.widget.ImageView(this);
        aboutBtn.setImageDrawable(makeInfoIcon(dp(24)));
        aboutBtn.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                startActivity(new Intent(MainActivity.this, AboutActivity.class));
            }
        });
        android.widget.RelativeLayout.LayoutParams alp =
                new android.widget.RelativeLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        alp.addRule(android.widget.RelativeLayout.ALIGN_PARENT_RIGHT);
        alp.addRule(android.widget.RelativeLayout.CENTER_VERTICAL);
        header.addView(aboutBtn, alp);

        root.addView(header, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(64)));

        TextView sub = new TextView(this);
        sub.setText("Minecraft 资源包跨版本转换");
        sub.setTextSize(13);
        sub.setTextColor(Theme.TEXT2);
        sub.setPadding(0, dp(6), 0, dp(4));
        root.addView(sub);

        // 卡片 1：选择材质包
        LinearLayout c1 = card("① 选择材质包");
        pickBtn = button("选择 ZIP 文件", true);
        pickBtn.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { pickZip(); }
        });
        c1.addView(pickBtn);
        fileValue = valueLine("未选择");
        c1.addView(fileValue);
        infoValue = valueLine("");
        c1.addView(infoValue);
        root.addView(c1);

        // 卡片 2：目标版本
        LinearLayout c2 = card("② 目标版本");
        targetValue = new TextView(this);
        targetValue.setTextSize(18);
        targetValue.setTextColor(Theme.TEXT);
        targetValue.setPadding(0, dp(6), 0, dp(6));
        targetValue.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { chooseTarget(); }
        });
        targetValue.setBackground(Theme.shape(Theme.CARD3, 12, Theme.BORDER, this));
        targetValue.setPadding(dp(14), dp(12), dp(14), dp(12));
        c2.addView(targetValue);
        // 常用版本快捷按钮
        android.widget.HorizontalScrollView hs = new android.widget.HorizontalScrollView(this);
        hs.setHorizontalScrollBarEnabled(false);
        LinearLayout chips = new LinearLayout(this);
        chips.setOrientation(LinearLayout.HORIZONTAL);
        chips.setPadding(0, dp(8), 0, 0);
        for (String v : POPULAR) {
            final int idx = findVersion(v);
            TextView chip = new TextView(this);
            chip.setText(v);
            chip.setTextSize(12);
            chip.setTextColor(Theme.TEXT);
            chip.setBackground(Theme.shape(Theme.CARD3, 8, Theme.BORDER, this));
            chip.setPadding(dp(10), dp(6), dp(10), dp(6));
            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            clp.rightMargin = dp(6);
            chip.setLayoutParams(clp);
            chip.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v2) {
                    if (idx >= 0) {
                        targetIndex = idx;
                        updateTargetText();
                    }
                }
            });
            chips.addView(chip);
        }
        hs.addView(chips);
        c2.addView(hs);

        c2.addView(valueLine("天空格式"));
        skyBtn = new TextView(this);
        skyBtn.setTextSize(16);
        skyBtn.setTextColor(Theme.TEXT);
        skyBtn.setPadding(dp(14), dp(10), dp(14), dp(10));
        skyBtn.setBackground(Theme.shape(Theme.CARD3, 12, Theme.BORDER, this));
        skyBtn.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { chooseSky(); }
        });
        c2.addView(skyBtn);
        root.addView(c2);

        // 卡片 3：导出文件夹
        LinearLayout c3 = card("③ 导出文件夹");
        dirBtn = button("选择文件夹", false);
        dirBtn.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { pickDir(); }
        });
        c3.addView(dirBtn);
        dirValue = valueLine("未选择");
        c3.addView(dirValue);
        root.addView(c3);

        // 转换按钮
        convertBtn = button("开始转换", true);
        convertBtn.setTextSize(17);
        LinearLayout.LayoutParams btnLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(56));
        btnLp.topMargin = dp(20);
        convertBtn.setLayoutParams(btnLp);
        convertBtn.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { startConvert(); }
        });
        root.addView(convertBtn);

        Button mergeEntry = button("缝合材质包", false);
        LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(46));
        mlp.topMargin = dp(10);
        mergeEntry.setLayoutParams(mlp);
        mergeEntry.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                startActivity(new Intent(MainActivity.this, MergeActivity.class));
            }
        });
        root.addView(mergeEntry);

        progress = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        progress.setMax(100);
        progress.setVisibility(View.GONE);
        LinearLayout.LayoutParams prLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(6));
        prLp.topMargin = dp(14);
        progress.setLayoutParams(prLp);
        root.addView(progress);

        resultView = new TextView(this);
        resultView.setTextSize(13);
        resultView.setTextColor(Theme.TEXT2);
        resultView.setPadding(0, dp(12), 0, 0);
        root.addView(resultView);

        setContentView(scroll);
    }

    private LinearLayout card(String title) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(18), dp(16), dp(18), dp(18));
        box.setBackground(Theme.shape(Theme.CARD, 16, Theme.BORDER, this));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(18);
        box.setLayoutParams(lp);

        TextView t = new TextView(this);
        t.setText(title);
        t.setTextSize(15);
        t.setTextColor(Theme.PRIMARY);
        t.setTypeface(null, Typeface.BOLD);
        t.setPadding(0, 0, 0, dp(12));
        box.addView(t);
        return box;
    }

    private Button button(String text, boolean filled) {
        Button b = new Button(this);
        b.setText(text);
        b.setTextSize(15);
        b.setAllCaps(false);
        b.setPadding(dp(16), dp(10), dp(16), dp(10));
        if (filled) {
            b.setBackground(Theme.shape(Theme.PRIMARY, 12, 0, this));
            b.setTextColor(Theme.PRIMARY_TEXT);
        } else {
            b.setBackground(Theme.shape(Theme.CARD3, 12, Theme.BORDER, this));
            b.setTextColor(Theme.TEXT);
        }
        return b;
    }

    private TextView valueLine(String text) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextSize(14);
        tv.setTextColor(Theme.TEXT2);
        tv.setPadding(0, dp(10), 0, 0);
        return tv;
    }

    private GradientDrawable boxBg(int color, int radiusDp) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(radiusDp));
        return g;
    }

    private int dp(int v) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v,
                getResources().getDisplayMetrics());
    }

    // ------------------------------------------------------------ state

    private void restoreState() {
        String savedDir = prefs.getString("dir", null);
        String savedLabel = prefs.getString("dirLabel", null);
        if (savedDir != null) {
            dirUri = Uri.parse(savedDir);
            dirLabel = savedLabel;
            dirValue.setText("当前: " + (dirLabel == null ? "已选文件夹" : dirLabel));
        }
        int ti = prefs.getInt("target", -1);
        if (ti >= 0 && ti < Versions.IDS.length) targetIndex = ti;
        else targetIndex = defaultTargetIndex();
        updateTargetText();
    }

    private int defaultTargetIndex() {
        for (int i = 0; i < Versions.IDS.length; i++) {
            if (Versions.IDS[i].equals("1.20.1")) return i;
        }
        return Versions.IDS.length - 1;
    }

    private void updateTargetText() {
        if (targetIndex < 0) {
            targetValue.setText("点击选择版本");
            return;
        }
        targetValue.setText(Versions.IDS[targetIndex] + "    (格式 "
                + Versions.formatText(targetIndex) + ")");
    }

    // ------------------------------------------------------------ pickers

    private void pickZip() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("*/*");
        startActivityForResult(i, REQ_ZIP);
    }

    private void pickDir() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE);
        i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION
                | Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
        startActivityForResult(i, REQ_DIR);
    }

    private void chooseSky() {
        new AlertDialog.Builder(this)
                .setTitle("天空格式")
                .setItems(SkyBoxConverter.NAMES, new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface d, int which) {
                        skyTarget = which;
                        updateSkyText();
                    }
                })
                .setNegativeButton("取消", null)
                .show();
    }

    private void updateSkyText() {
        if (skyBtn == null) return;
        skyBtn.setText(SkyBoxConverter.NAMES[skyTarget]
                + (skyTarget == SkyBoxConverter.KEEP ? "" : "（六面天空盒）"));
    }

    /** 画一个圆形信息图标（灰色圆环 + i）。 */
    private android.graphics.drawable.Drawable makeInfoIcon(int size) {
        android.graphics.Bitmap bmp = android.graphics.Bitmap.createBitmap(
                size, size, android.graphics.Bitmap.Config.ARGB_8888);
        android.graphics.Canvas c = new android.graphics.Canvas(bmp);
        android.graphics.Paint p = new android.graphics.Paint(
                android.graphics.Paint.ANTI_ALIAS_FLAG);
        float cx = size / 2f;
        float cy = size / 2f;
        float r = size * 0.42f;
        p.setStyle(android.graphics.Paint.Style.STROKE);
        p.setStrokeWidth(size * 0.085f);
        p.setColor(0xFFB0B8BF);
        c.drawCircle(cx, cy, r, p);
        p.setStyle(android.graphics.Paint.Style.FILL);
        float w = size * 0.10f;
        // i 的点
        c.drawRect(cx - w, cy - r * 0.55f, cx + w, cy - r * 0.30f, p);
        // i 的竖线
        c.drawRect(cx - w, cy - r * 0.10f, cx + w, cy + r * 0.62f, p);
        return new android.graphics.drawable.BitmapDrawable(getResources(), bmp);
    }

    /** 按版本名找索引，找不到返回 -1。 */
    private int findVersion(String v) {
        for (int i = 0; i < Versions.IDS.length; i++) {
            if (Versions.IDS[i].equals(v)) return i;
        }
        return -1;
    }

    private void chooseTarget() {
        String[] items = new String[Versions.IDS.length];
        for (int i = 0; i < items.length; i++) {
            items[i] = Versions.IDS[i] + "  ·  格式 " + Versions.formatText(i);
        }
        new AlertDialog.Builder(this)
                .setTitle("选择目标版本")
                .setItems(items, new android.content.DialogInterface.OnClickListener() {
                    public void onClick(android.content.DialogInterface d, int which) {
                        targetIndex = which;
                        prefs.edit().putInt("target", which).apply();
                        updateTargetText();
                    }
                })
                .setNegativeButton("取消", null)
                .show();
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (res != RESULT_OK || data == null) return;
        Uri uri = data.getData();
        if (req == REQ_ZIP && uri != null) {
            zipUri = uri;
            zipName = queryName(uri);
            fileValue.setText(zipName);
            readMeta(uri);
        } else if (req == REQ_DIR && uri != null) {
            dirUri = uri;
            try {
                getContentResolver().takePersistableUriPermission(uri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
            } catch (Exception ignored) { }
            dirLabel = treeLabel(uri);
            prefs.edit().putString("dir", uri.toString())
                    .putString("dirLabel", dirLabel).apply();
            dirValue.setText("当前: " + dirLabel);
        }
    }

    private String queryName(Uri uri) {
        Cursor c = null;
        try {
            c = getContentResolver().query(uri, new String[]{OpenableColumns.DISPLAY_NAME},
                    null, null, null);
            if (c != null && c.moveToFirst()) {
                String n = c.getString(0);
                if (!TextUtils.isEmpty(n)) return n;
            }
        } catch (Exception ignored) { }
        finally { if (c != null) c.close(); }
        String p = uri.getLastPathSegment();
        return p == null ? "材质包.zip" : p;
    }

    private String treeLabel(Uri uri) {
        try {
            String id = DocumentsContract.getTreeDocumentId(uri);
            return id.replace("primary:", "").replace(":", "/");
        } catch (Exception e) {
            return uri.toString();
        }
    }


    private String fileHead() {
        InputStream in = null;
        try {
            in = getContentResolver().openInputStream(zipUri);
            byte[] b = new byte[4];
            int n = in.read(b);
            if (n >= 4 && b[0] == 'R' && b[1] == 'a' && b[2] == 'r' && b[3] == '!') return "rar";
            if (n >= 4 && b[0] == 'P' && b[1] == 'K') return "zip";
            if (n >= 2 && b[0] == 'P' && b[1] == 'K') return "zip";
            return "";
        } catch (Exception e) {
            return "";
        } finally {
            try { if (in != null) in.close(); } catch (Exception ignored) { }
        }
    }
    private void readMeta(Uri uri) {
        infoValue.setText("正在读取…");
        new Thread(new Runnable() {
            public void run() {
                final String[] msg = new String[1];
                final int[] fmt = { -1, 0 };
                InputStream in = null;
                try {
                    in = getContentResolver().openInputStream(zipUri);
                    fmt[0] = PackConverter.readPackFormat(in, fmt);
                    msg[0] = "源格式: " + (fmt[0] < 0 ? "未识别（pack.mcmeta 里没有格式号）"
                            : Versions.formatText(fmt[0], fmt[1])
                            + "    (" + PackConverter.describeFormat(fmt[0], fmt[1]) + ")");
                } catch (Exception e) {
                    String head = fileHead();
                    if ("rar".equals(head)) {
                        msg[0] = "这是 RAR 格式，暂不支持；请先解压再用 ZIP 打包";
                    } else if (!"zip".equals(head)) {
                        msg[0] = "这不是 ZIP 材质包（文件头不对）";
                    } else {
                        msg[0] = "读取失败: " + e.getMessage();
                    }
                } finally {
                    try { if (in != null) in.close(); } catch (Exception ignored) { }
                }
                ui.post(new Runnable() {
                    public void run() {
                        srcMajor = fmt[0];
                        srcMinor = fmt[1];
                        infoValue.setText(msg[0]);
                    }
                });
            }
        }).start();
    }

    // ------------------------------------------------------------ convert

    private void startConvert() {
        if (busy) return;
        if (zipUri == null) { toast("先选择材质包"); return; }
        if (targetIndex < 0) { toast("先选择目标版本"); return; }
        if (dirUri == null) { toast("先选择导出文件夹"); return; }
        if (srcMajor < 0) {
            toast("还没读到材质包格式，等一下或重新选择");
            return;
        }
        if (srcMajor == Versions.MAJOR[targetIndex] && srcMinor == Versions.MINOR[targetIndex]) {
            toast("源版本和目标版本一样，不用转换");
            return;
        }

        busy = true;
        convertBtn.setEnabled(false);
        convertBtn.setText("转换中…");
        progress.setVisibility(View.VISIBLE);
        progress.setProgress(0);
        resultView.setText("");

        final int ti = targetIndex;
        final String name = zipName;
        new Thread(new Runnable() {
            public void run() {
                final StringBuilder sb = new StringBuilder();
                boolean ok = true;
                String outName = null;
                Logger.i("转换", "开始：" + name + " → " + Versions.IDS[ti]);
                try {
                    File tmpIn = new File(getCacheDir(), "in.zip");
                    copyUriToFile(zipUri, tmpIn);
                    // 文件名大小写混淆的保护包：自动修复
                    if (ZipFixer.needsFix(tmpIn)) {
                        File fixed = ZipFixer.fix(tmpIn, new File(getCacheDir(), "fixed.zip"));
                        if (fixed != null) {
                            Logger.i("转换", "检测到文件名混淆，已自动修复");
                            tmpIn = fixed;
                        } else {
                            Logger.e("转换", "自动修复失败（包过大或结构异常），按原样处理");
                        }
                    }

                    File tmpOut = new File(getCacheDir(), "out.zip");
                    PackConverter.Stats st = PackConverter.convert(
                            tmpIn, tmpOut, srcMajor, srcMinor,
                            Versions.MAJOR[ti], Versions.MINOR[ti],
                            skyTarget,
                            new PackConverter.Progress() {
                                public void onProgress(final int pct, final String label) {
                                    ui.post(new Runnable() {
                                        public void run() {
                                            progress.setProgress(pct);
                                            resultView.setText(label);
                                        }
                                    });
                                }
                            });

                    String base = name;
                    if (base.toLowerCase().endsWith(".zip")) base = base.substring(0, base.length() - 4);
                    base = base.replaceAll("^\\[[^\\]]*\\]", "");
                    outName = "[" + Versions.IDS[ti] + "]" + base + ".zip";
                    Uri saved = writeToDir(dirUri, outName, tmpOut);
                    sb.append("完成 ✓\n");
                    sb.append("输出: ").append(outName).append('\n');
                    sb.append("目录: ").append(dirLabel == null ? "" : dirLabel).append('\n');
                    sb.append(st.summary());
                    Logger.i("转换", "完成：" + outName + " | " + st.summary()
                            .replace("\n", " "));
                    tmpIn.delete();
                    tmpOut.delete();
                } catch (Exception e) {
                    ok = false;
                    sb.append("失败: ").append(e.getMessage());
                    Logger.e("转换", String.valueOf(e.getMessage()));
                }
                final boolean fok = ok;
                final String out = outName;
                ui.post(new Runnable() {
                    public void run() {
                        busy = false;
                        convertBtn.setEnabled(true);
                        convertBtn.setText("开始转换");
                        progress.setVisibility(View.GONE);
                        resultView.setText(sb.toString());
                        if (fok) {
                            toast("已导出: " + out);
                            resultView.setTextColor(Theme.PRIMARY);
                        } else {
                            resultView.setTextColor(Color.parseColor("#D9534F"));
                        }
                    }
                });
            }
        }).start();
    }

    private void copyUriToFile(Uri uri, File dst) throws Exception {
        InputStream in = getContentResolver().openInputStream(uri);
        if (in == null) throw new Exception("打不开源文件");
        OutputStream out = new FileOutputStream(dst);
        byte[] buf = new byte[65536];
        int n;
        try {
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
        } finally {
            try { in.close(); } catch (Exception ignored) { }
            try { out.close(); } catch (Exception ignored) { }
        }
    }

    private Uri writeToDir(Uri tree, String fileName, File src) throws Exception {
        Uri doc = DocumentsContract.buildDocumentUriUsingTree(tree,
                DocumentsContract.getTreeDocumentId(tree));
        Uri file = DocumentsContract.createDocument(getContentResolver(), doc,
                "application/zip", fileName);
        if (file == null) throw new Exception("无法在所选文件夹创建文件");
        InputStream in = new java.io.FileInputStream(src);
        OutputStream out = getContentResolver().openOutputStream(file, "w");
        if (out == null) throw new Exception("无法写入导出文件");
        byte[] buf = new byte[65536];
        int n;
        try {
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
        } finally {
            try { in.close(); } catch (Exception ignored) { }
            try { out.close(); } catch (Exception ignored) { }
        }
        return file;
    }

    private void toast(String s) {
        Toast.makeText(this, s, Toast.LENGTH_SHORT).show();
    }
}
