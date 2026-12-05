package com.mcpack.converter;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.graphics.Typeface;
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
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.List;

public class MainActivity extends Activity {

    private static final int REQ_ZIP = 101;
    private static final int REQ_DIR = 102;

    private Theme.Row fileRow;
    private TextView infoValue;
    private Theme.Row targetRow;
    private Theme.Row skyRow;
    private Theme.Row dirRow;
    private final List<TextView> chips = new ArrayList<TextView>();
    private final List<Integer> chipIdx = new ArrayList<Integer>();
    private TextView convertBtn;
    private ProgressBar progress;
    private TextView statusView;
    /** 页首的状态行：没选包时是一句话，选了包之后是「源版本 → 目标版本」。 */
    private TextView routeView;
    private View step1, step2, step3;
    private ScrollView scroll;
    private LinearLayout resultCard;
    private ImageView resultIcon;
    private TextView resultTitle;
    private TextView resultBody;

    private Uri zipUri;
    private String zipName;
    private int srcMajor = -1;
    private int srcMinor = 0;
    private int targetIndex = -1;
    /** 常用目标版本（快捷标签）。 */
    private static final String[] POPULAR = {
            "1.8.9", "1.12.2", "1.16.5", "1.18.2", "1.20.1",
            "1.20.4", "1.21.1", "1.21.4", "1.21.8"
    };
    private int skyTarget = SkyBoxConverter.KEEP;
    private Uri dirUri;
    private String dirLabel;

    private SharedPreferences prefs;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private boolean busy = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Logger.init(this);
        prefs = getSharedPreferences("mcpack", MODE_PRIVATE);

        buildUi();
        restoreState();
        updateSkyText();
    }

    // ---------------------------------------------------------------- UI

    /**
     * 首页结构：页首（标题 + 状态行 + 日志 / 关于）→ 三步卡片 → 缝合入口 → 结果卡；
     * 主按钮吸底。
     * 层级：主操作是吸底的「开始转换」；三步各自成组，组内间距 8–12、组间 16。
     * 用到的规范值：字号 12/14/16/20/24；间距 4/8/12/16/24；圆角 20（卡）/ 14（行、按钮）/ 10（标签）。
     */
    private void buildUi() {
        LinearLayout page = Theme.page(this);

        // 页首：标题 + 右上角日志、关于
        LinearLayout hero = Theme.hero(this);
        LinearLayout head = new LinearLayout(this);
        head.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = new TextView(this);
        title.setText("材质包转换器");
        title.setTextSize(24);
        title.setTypeface(null, Typeface.BOLD);
        title.setTextColor(Theme.TEXT);
        head.addView(title, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        ImageView log = Theme.iconButton(this, R.drawable.ic_history, Theme.TEXT2);
        log.setContentDescription("运行日志");
        log.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                startActivity(new Intent(MainActivity.this, LogActivity.class));
            }
        });
        head.addView(log);
        ImageView about = Theme.iconButton(this, R.drawable.ic_info, Theme.TEXT2);
        about.setContentDescription("关于");
        about.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                startActivity(new Intent(MainActivity.this, AboutActivity.class));
            }
        });
        head.addView(about);
        hero.addView(head);

        routeView = new TextView(this);
        routeView.setTextSize(14);
        routeView.setTextColor(Theme.TEXT2);
        routeView.setSingleLine(true);
        routeView.setEllipsize(TextUtils.TruncateAt.END);
        routeView.setPadding(0, dp(4), 0, 0);
        hero.addView(routeView);
        page.addView(hero);

        scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setVerticalScrollBarEnabled(false);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(16), 0, dp(16), dp(24));
        scroll.addView(root, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        page.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        // 01 材质包
        LinearLayout c1 = Theme.card(this);
        step1 = Theme.stepTitle(this, 1, "材质包");
        c1.addView(step1);
        fileRow = Theme.row(this, R.drawable.ic_archive, "未选择材质包", "点击选择 ZIP 文件", true);
        fileRow.view.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { pickZip(); }
        });
        c1.addView(fileRow.view);
        infoValue = Theme.note(this, "");
        infoValue.setVisibility(View.GONE);
        c1.addView(infoValue);
        root.addView(c1);

        // 02 目标版本
        LinearLayout c2 = Theme.card(this);
        step2 = Theme.stepTitle(this, 2, "目标版本");
        c2.addView(step2);
        targetRow = Theme.row(this, 0, "点击选择版本", "", true).big();
        targetRow.view.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { chooseTarget(); }
        });
        c2.addView(targetRow.view);
        c2.addView(buildChips());
        skyRow = Theme.row(this, R.drawable.ic_cloud, "天空格式", "", true);
        Theme.margin(skyRow.view, 0, 12, 0, 0);
        skyRow.view.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { chooseSky(); }
        });
        c2.addView(skyRow.view);
        root.addView(c2);

        // 03 导出文件夹
        LinearLayout c3 = Theme.card(this);
        step3 = Theme.stepTitle(this, 3, "导出文件夹");
        c3.addView(step3);
        dirRow = Theme.row(this, R.drawable.ic_folder, "未选择文件夹", "点击选择文件夹", true);
        dirRow.view.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { pickDir(); }
        });
        c3.addView(dirRow.view);
        root.addView(c3);

        // 缝合入口
        LinearLayout more = Theme.card(this);
        more.setPadding(dp(8), dp(8), dp(8), dp(8));
        Theme.Row merge = Theme.row(this, R.drawable.ic_layers,
                "缝合材质包", "把多个资源包按分类拼成一个", true).plain();
        merge.view.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                startActivity(new Intent(MainActivity.this, MergeActivity.class));
            }
        });
        more.addView(merge.view);
        root.addView(more);

        // 结果卡：转换结束后出现在内容末尾，并滚到可见处
        resultCard = Theme.card(this);
        resultCard.setVisibility(View.GONE);
        LinearLayout resultHead = new LinearLayout(this);
        resultHead.setOrientation(LinearLayout.HORIZONTAL);
        resultHead.setGravity(Gravity.CENTER_VERTICAL);
        resultIcon = Theme.icon(this, R.drawable.ic_check, Theme.OK, 20);
        LinearLayout.LayoutParams rilp = (LinearLayout.LayoutParams) resultIcon.getLayoutParams();
        rilp.rightMargin = dp(8);
        resultHead.addView(resultIcon);
        resultTitle = new TextView(this);
        resultTitle.setTextSize(16);
        resultTitle.setTypeface(null, Typeface.BOLD);
        resultHead.addView(resultTitle);
        resultCard.addView(resultHead);
        resultBody = Theme.note(this, "");
        resultCard.addView(resultBody);
        root.addView(resultCard);

        // 吸底：进度说明 + 进度条 + 主按钮
        LinearLayout bar = Theme.bottomBar(this);
        statusView = new TextView(this);
        statusView.setTextSize(12);
        statusView.setTextColor(Theme.TEXT2);
        statusView.setSingleLine(true);
        statusView.setEllipsize(TextUtils.TruncateAt.END);
        statusView.setVisibility(View.GONE);
        bar.addView(statusView);
        Theme.margin(statusView, 0, 0, 0, 8);
        progress = Theme.progress(this);
        progress.setVisibility(View.GONE);
        bar.addView(progress);
        Theme.margin(progress, 0, 0, 0, 12);
        convertBtn = Theme.primaryButton(this, "开始转换");
        convertBtn.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(52)));
        convertBtn.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { startConvert(); }
        });
        bar.addView(convertBtn);
        page.addView(bar);

        setContentView(page);

        Theme.enter(c1, 0);
        Theme.enter(c2, 1);
        Theme.enter(c3, 2);
        Theme.enter(more, 3);
    }

    /** 常用版本快捷标签。 */
    private View buildChips() {
        HorizontalScrollView hs = new HorizontalScrollView(this);
        hs.setHorizontalScrollBarEnabled(false);
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setPadding(0, dp(10), 0, dp(2));
        for (String v : POPULAR) {
            final int idx = findVersion(v);
            if (idx < 0) continue;
            TextView chip = Theme.chip(this, v, false);
            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            clp.rightMargin = dp(8);
            chip.setLayoutParams(clp);
            chip.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v2) {
                    targetIndex = idx;
                    prefs.edit().putInt("target", idx).apply();
                    updateTargetText();
                }
            });
            chips.add(chip);
            chipIdx.add(idx);
            row.addView(chip);
        }
        hs.addView(row);
        return hs;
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
            dirRow.set(dirLabel == null ? "已选文件夹" : dirLabel, "点击更改文件夹");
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
            targetRow.set("点击选择版本", "");
        } else {
            targetRow.set(Versions.IDS[targetIndex], "格式 " + Versions.formatText(targetIndex));
        }
        for (int i = 0; i < chips.size(); i++) {
            boolean on = chipIdx.get(i) == targetIndex;
            TextView chip = chips.get(i);
            chip.setBackground(Theme.chipBg(this, on));
            chip.setTextColor(on ? Theme.PRIMARY_TEXT : Theme.TEXT);
        }
    }

    private void updateSkyText() {
        skyRow.set("天空格式", SkyBoxConverter.NAMES[skyTarget]
                + (skyTarget == SkyBoxConverter.KEEP ? "" : "（六面天空盒）"));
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
        Theme.listDialog(this, "天空格式", SkyBoxConverter.NAMES, skyTarget,
                new Theme.Pick() {
                    public void onPick(int which) {
                        skyTarget = which;
                        updateSkyText();
                    }
                });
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
        Theme.listDialog(this, "选择目标版本", items, targetIndex, new Theme.Pick() {
            public void onPick(int which) {
                targetIndex = which;
                prefs.edit().putInt("target", which).apply();
                updateTargetText();
            }
        });
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (res != RESULT_OK || data == null) return;
        Uri uri = data.getData();
        if (req == REQ_ZIP && uri != null) {
            zipUri = uri;
            zipName = queryName(uri);
            fileRow.set(zipName, "点击更换文件");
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
            dirRow.set(dirLabel, "点击更改文件夹");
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
        infoValue.setVisibility(View.VISIBLE);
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
        Theme.enabled(convertBtn, false);
        convertBtn.setText("转换中…");
        progress.setVisibility(View.VISIBLE);
        progress.setProgress(0);
        resultCard.setVisibility(View.GONE);
        statusView.setVisibility(View.GONE);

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
                                            statusView.setText(label);
                                            statusView.setVisibility(View.VISIBLE);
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
                        Theme.enabled(convertBtn, true);
                        convertBtn.setText("开始转换");
                        progress.setVisibility(View.GONE);
                        statusView.setVisibility(View.GONE);
                        resultTitle.setText(fok ? "转换完成" : "转换失败");
                        resultBody.setText(sb.toString());
                        resultBody.setTextColor(fok ? Theme.TEXT2 : Theme.DANGER);
                        resultIcon.setColorFilter(fok ? Theme.OK : Theme.DANGER);
                        resultCard.setVisibility(View.VISIBLE);
                        resultCard.post(new Runnable() {
                            public void run() {
                                scroll.smoothScrollTo(0, resultCard.getBottom() + dp(24));
                            }
                        });
                        if (fok) toast("已导出: " + out);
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
