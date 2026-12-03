package com.mcpack.converter;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Dialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.DocumentsContract;
import android.provider.OpenableColumns;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.util.LruCache;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/** 材质包缝合：树状浏览 + 合成台。 */
public class MergeActivity extends Activity {

    private final java.util.Map<String, java.io.File> edited =
            new java.util.HashMap<String, java.io.File>();
    private String lastEditEntry;
    private static final int REQ_EDIT = 204;
    private static final int REQ_ADD = 201;
    private static final int REQ_DIR = 202;
    private static final int REQ_COVER = 203;

    private static final class PackEntry {
        File file;
        Uri uri;
        String name;
        PackMerger.PackInfo info;
    }

    private final List<PackEntry> packs = new ArrayList<PackEntry>();
    private final List<PackMerger.Sel> bench = new ArrayList<PackMerger.Sel>();
    private final Set<String> benchFiles = new HashSet<String>();

    private int baseIdx = -1;
    private int browseIdx = -1;
    private List<PackTree.Node> treeRoots;

    private int targetIndex = -1;
    private File coverFile;
    private Uri dirUri;
    private String dirLabel;
    private boolean busy = false;

    private LinearLayout packList;
    private TextView browseValue;
    private LinearLayout treeBox;
    private LinearLayout benchBox;
    private TextView benchSummary;
    private EditText titleInput;
    private EditText descInput;
    private TextView versionBtn;
    private static final String[] POPULAR = {
            "1.8.9", "1.12.2", "1.16.5", "1.18.2", "1.20.1",
            "1.20.4", "1.21.1", "1.21.4", "1.21.8"
    };
    private TextView dirValue;
    private ImageView coverView;
    private ProgressBar progress;
    private TextView resultView;
    private Button mergeBtn;

    private EditText searchInput;
    private String query = "";
    private final LruCache<String, Bitmap> thumbCache = new LruCache<String, Bitmap>(80);

    private SharedPreferences prefs;
    private final Handler ui = new Handler(Looper.getMainLooper());

    private boolean dark;
    private int cardColor;
    private int accent;
    private int subColor;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Logger.init(this);
        prefs = getSharedPreferences("mcpack", MODE_PRIVATE);
        dark = (getResources().getConfiguration().uiMode
                & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
        accent = Theme.PRIMARY;
        cardColor = Theme.CARD;
        subColor = dark ? Color.parseColor("#9AA3AB") : Color.parseColor("#6B737A");

        targetIndex = defaultTargetIndex();
        buildUi();
        refreshPacks();
        refreshBench();
        refreshTree();
        updateVersionText();
        restoreDir();
    }

    // ------------------------------------------------------------- UI

    private void buildUi() {
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(Theme.BG);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(18), dp(46), dp(18), dp(28));
        scroll.addView(root, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView title = new TextView(this);
        title.setText("材质包缝合");
        title.setTextSize(25);
        title.setTypeface(null, Typeface.BOLD);
        title.setTextColor(accent);
        root.addView(title);

        TextView sub = new TextView(this);
        sub.setText("在树里挑内容放进合成台，再从底包补全");
        sub.setTextSize(13);
        sub.setTextColor(subColor);
        sub.setPadding(0, dp(4), 0, dp(4));
        root.addView(sub);

        TextView searchLabel = new TextView(this);
        searchLabel.setText("🔍 搜索（中文名 / 英文 ID 都行）");
        searchLabel.setTextSize(13);
        searchLabel.setTextColor(subColor);
        searchLabel.setPadding(0, dp(10), 0, dp(4));
        root.addView(searchLabel);
        searchInput = new EditText(this);
        searchInput.setHint("中文 / 英文 / 拼音首字母 都行：如 zsj=钻石剑");
        searchInput.setTextSize(15);
        searchInput.setSingleLine(true);
        searchInput.setPadding(dp(12), dp(8), dp(12), dp(8));
        searchInput.setBackground(boxBg(dark ? Color.parseColor("#2C3136")
                : Color.parseColor("#EEF2F0"), 10));
        searchInput.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            public void onTextChanged(CharSequence s, int a, int b, int c) { }
            public void afterTextChanged(Editable s) {
                query = s.toString().trim().toLowerCase();
                refreshTree();
            }
        });
        root.addView(searchInput);

        // ① 包列表
        LinearLayout c1 = card("① 材质包（点名字浏览，设底包做基础）");
        packList = new LinearLayout(this);
        packList.setOrientation(LinearLayout.VERTICAL);
        c1.addView(packList);
        Button add = button("＋ 添加材质包", false);
        add.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { pickPacks(); }
        });
        c1.addView(add);
        root.addView(c1);

        // ② 树状浏览器
        LinearLayout c2 = card("② 资源树");
        browseValue = new TextView(this);
        browseValue.setText("先添加材质包");
        browseValue.setTextSize(14);
        browseValue.setTextColor(subColor);
        browseValue.setPadding(0, dp(6), 0, dp(6));
        c2.addView(browseValue);
        treeBox = new LinearLayout(this);
        treeBox.setOrientation(LinearLayout.VERTICAL);
        c2.addView(treeBox);
        root.addView(c2);

        // ③ 合成台
        LinearLayout c3 = card("③ 合成台");
        benchSummary = new TextView(this);
        benchSummary.setTextSize(13);
        benchSummary.setTextColor(subColor);
        benchSummary.setPadding(0, dp(4), 0, dp(4));
        c3.addView(benchSummary);
        benchBox = new LinearLayout(this);
        benchBox.setOrientation(LinearLayout.VERTICAL);
        c3.addView(benchBox);
        Button clear = button("清空合成台", false);
        clear.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                bench.clear();
                benchFiles.clear();
                refreshBench();
            }
        });
        c3.addView(clear);
        root.addView(c3);

        // ④ 输出设置
        LinearLayout c4 = card("④ 输出设置");
        c4.addView(label("名称（zip 文件名）"));
        titleInput = new EditText(this);
        titleInput.setSingleLine(true);
        titleInput.setTextSize(15);
        titleInput.setHint("材质包名称");
        c4.addView(titleInput);

        c4.addView(label("描述"));
        descInput = new EditText(this);
        descInput.setSingleLine(false);
        descInput.setTextSize(15);
        descInput.setHint("材质包描述");
        c4.addView(descInput);

        c4.addView(label("版本"));
        versionBtn = new TextView(this);
        versionBtn.setTextSize(16);
        versionBtn.setTextColor(Theme.TEXT);
        versionBtn.setPadding(dp(14), dp(10), dp(14), dp(10));
        versionBtn.setBackground(boxBg(Theme.CARD3, 10));
        versionBtn.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { chooseVersion(); }
        });
        c4.addView(versionBtn);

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
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT);
            clp.rightMargin = dp(6);
            chip.setLayoutParams(clp);
            chip.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v2) {
                    if (idx >= 0) {
                        targetIndex = idx;
                        updateVersionText();
                    }
                }
            });
            chips.addView(chip);
        }
        hs.addView(chips);
        c4.addView(hs);

        c4.addView(label("封面（pack.png，可不选）"));
        coverView = new ImageView(this);
        coverView.setVisibility(View.GONE);
        LinearLayout.LayoutParams cvLp = new LinearLayout.LayoutParams(dp(96), dp(96));
        cvLp.topMargin = dp(8);
        coverView.setLayoutParams(cvLp);
        c4.addView(coverView);
        Button pickCover = button("选择封面图片", false);
        pickCover.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { pickCover(); }
        });
        c4.addView(pickCover);
        root.addView(c4);

        // ⑤ 导出目录
        LinearLayout c5 = card("⑤ 导出文件夹");
        Button dirBtn = button("选择文件夹", false);
        dirBtn.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { pickDir(); }
        });
        c5.addView(dirBtn);
        dirValue = new TextView(this);
        dirValue.setTextSize(14);
        dirValue.setTextColor(subColor);
        dirValue.setPadding(0, dp(8), 0, 0);
        c5.addView(dirValue);
        root.addView(c5);

        mergeBtn = button("开始缝合", true);
        mergeBtn.setTextSize(17);
        LinearLayout.LayoutParams btnLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(56));
        btnLp.topMargin = dp(20);
        mergeBtn.setLayoutParams(btnLp);
        mergeBtn.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { startMerge(); }
        });
        root.addView(mergeBtn);

        progress = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        progress.setMax(100);
        progress.setVisibility(View.GONE);
        root.addView(progress);

        resultView = new TextView(this);
        resultView.setTextSize(13);
        resultView.setTextColor(subColor);
        resultView.setPadding(0, dp(12), 0, 0);
        root.addView(resultView);

        setContentView(scroll);
    }

    private LinearLayout card(String title) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(16), dp(14), dp(16), dp(16));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(cardColor);
        bg.setCornerRadius(dp(16));
        box.setBackground(bg);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(14);
        box.setLayoutParams(lp);
        TextView t = new TextView(this);
        t.setText(title);
        t.setTextSize(13);
        t.setTextColor(accent);
        t.setTypeface(null, Typeface.BOLD);
        box.addView(t);
        return box;
    }

    private TextView label(String s) {
        TextView tv = new TextView(this);
        tv.setText(s);
        tv.setTextSize(13);
        tv.setTextColor(subColor);
        tv.setPadding(0, dp(12), 0, dp(2));
        return tv;
    }

    private Button button(String text, boolean filled) {
        Button b = new Button(this);
        b.setText(text);
        b.setTextSize(15);
        b.setAllCaps(false);
        if (filled) {
            b.setBackgroundTintList(ColorStateList.valueOf(accent));
            b.setTextColor(dark ? Color.parseColor("#0E1612") : Color.WHITE);
        } else {
            b.setBackgroundTintList(ColorStateList.valueOf(
                    Theme.CARD3));
            b.setTextColor(Theme.TEXT);
        }
        return b;
    }

    private Button tinyButton(String text) {
        Button b = new Button(this);
        b.setText(text);
        b.setTextSize(12);
        b.setAllCaps(false);
        b.setMinWidth(dp(40));
        b.setMinimumWidth(dp(40));
        b.setMinimumHeight(dp(32));
        b.setPadding(dp(6), 0, dp(6), 0);
        b.setBackgroundTintList(ColorStateList.valueOf(
                Theme.CARD3));
        b.setTextColor(Theme.TEXT);
        return b;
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

    // ------------------------------------------------------------- 包列表

    private void refreshPacks() {
        packList.removeAllViews();
        if (packs.isEmpty()) {
            TextView empty = new TextView(this);
            empty.setText("还没有材质包");
            empty.setTextSize(14);
            empty.setTextColor(subColor);
            empty.setPadding(0, dp(6), 0, dp(6));
            packList.addView(empty);
            return;
        }
        for (int i = 0; i < packs.size(); i++) {
            final int idx = i;
            PackEntry p = packs.get(i);
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(0, dp(6), 0, dp(6));

            String tag = idx == baseIdx ? "底包 " : "";
            TextView name = new TextView(this);
            name.setText(tag + p.name);
            name.setTextSize(15);
            name.setTextColor(idx == baseIdx ? accent : (Theme.TEXT));
            name.setTypeface(idx == baseIdx ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
            name.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) { browse(idx); }
            });
            LinearLayout.LayoutParams nlp = new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            row.addView(name, nlp);

            if (idx != baseIdx) {
                Button setBase = tinyButton("设为底包");
                setBase.setOnClickListener(new View.OnClickListener() {
                    public void onClick(View v) { setBase(idx); }
                });
                row.addView(setBase);
            }
            Button del = tinyButton("×");
            del.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) { removePack(idx); }
            });
            row.addView(del);
            packList.addView(row);

            TextView info = new TextView(this);
            info.setText(p.info == null ? "读取中…" : p.info.summary());
            info.setTextSize(12);
            info.setTextColor(subColor);
            packList.addView(info);
        }
    }

    private void browse(int idx) {
        browseIdx = idx;
        PackEntry p = packs.get(idx);
        browseValue.setText(query.isEmpty() ? "正在浏览：" + p.name : "搜索中…");
        treeRoots = null;
        refreshTree();
        refreshPacks();
    }

    private void setBase(int idx) {
        baseIdx = idx;
        browse(idx);
        PackEntry p = packs.get(idx);
        if (p.info != null) {
            if (p.info.major >= 0) {
                int ti = Versions.findIndex(p.info.major, p.info.minor);
                if (ti >= 0) targetIndex = ti;
                updateVersionText();
            }
            titleInput.setText(p.info.name);
            descInput.setText(p.info.description);
        }
    }

    private void removePack(int idx) {
        packs.remove(idx);
        if (baseIdx == idx) baseIdx = packs.isEmpty() ? -1 : 0;
        else if (idx < baseIdx) baseIdx--;
        if (browseIdx == idx) browseIdx = baseIdx;
        else if (browseIdx > idx) browseIdx--;
        bench.clear();
        benchFiles.clear();
        refreshBench();
        treeRoots = null;
        refreshPacks();
        refreshTree();
        if (browseIdx >= 0) browse(browseIdx);
    }

    // ------------------------------------------------------------- 树

    private void refreshTree() {
        treeBox.removeAllViews();
        if (browseIdx < 0 || browseIdx >= packs.size()) {
            browseValue.setText("先添加材质包并点名字浏览");
            return;
        }
        PackEntry p = packs.get(browseIdx);
        if (p.info == null) {
            browseValue.setText("正在读取…");
            return;
        }
        if (treeRoots == null) treeRoots = PackTree.build(p.info.files);
        if (p.info.files.isEmpty()) {
            TextView empty = new TextView(this);
            empty.setText("这个包里没有可分类的文件");
            empty.setTextSize(13);
            empty.setTextColor(subColor);
            treeBox.addView(empty);
            return;
        }
        if (!query.isEmpty()) {
            int found = 0;
            for (PackTree.Node n : treeRoots) found += countMatches(n);
            browseValue.setText("搜索「" + query + "」：找到 " + found + " 项");
            if (found == 0) {
                TextView empty = new TextView(this);
                empty.setText("没找到。可以少输几个字，或换个叫法（准心/准星、石头/stone 都认）");
                empty.setTextSize(13);
                empty.setTextColor(subColor);
                empty.setPadding(0, dp(8), 0, dp(8));
                treeBox.addView(empty);
                return;
            }
        }
        for (PackTree.Node n : treeRoots) renderNode(treeBox, n, browseIdx);
    }

    private void renderNode(LinearLayout parent, final PackTree.Node node, final int packIdx) {
        renderNode(parent, node, packIdx, false);
    }

    private void renderNode(LinearLayout parent, final PackTree.Node node, final int packIdx,
                            boolean showAll) {
        boolean filtering = !query.isEmpty();
        if (!showAll && filtering && !selfMatch(node) && !hasMatchingChild(node)) return;

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(14 * node.level), dp(2), 0, dp(2));

        boolean leaf = node.filePath != null;
        boolean expandable = !leaf && !node.children.isEmpty();
        String arrow = leaf ? "" : (node.children.isEmpty() ? "" : (node.expanded ? "▾ " : "▸ "));

        ImageView thumb = new ImageView(this);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(dp(28), dp(28));
        tlp.rightMargin = dp(6);
        thumb.setLayoutParams(tlp);
        if (!node.files.isEmpty()) bindThumb(thumb, packIdx, node.files.get(0));
        row.addView(thumb);

        TextView name = new TextView(this);
        String show = node.name;
        if (node.zhName != null && !node.zhName.equals(node.name)) {
            show = node.zhName;
        }
        String count = leaf ? "" : "  (" + node.files.size() + ")";
        name.setText(arrow + show + count);
        if (node.level == 0 && node.files.isEmpty()) {
            name.setTextColor(subColor);
        }
        name.setTextSize(node.level == 0 ? 15 : 13);
        name.setTextColor(node.level == 0
                ? (Theme.TEXT)
                : subColor);
        name.setTypeface(node.level == 0 ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
        if (expandable) {
            name.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    node.expanded = !node.expanded;
                    refreshTree();
                }
            });
        }
        LinearLayout.LayoutParams nlp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        row.addView(name, nlp);

        Button add = tinyButton("＋");
        add.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { addToBench(packIdx, node); }
        });
        row.addView(add);
        parent.addView(row);

        boolean selfMatched = filtering && selfMatch(node);
        boolean forceOpen = filtering && (selfMatched || hasMatchingChild(node));
        if (node.expanded || forceOpen) {
            boolean childrenAll = showAll || selfMatched;
            for (PackTree.Node c : node.children) {
                if (!filtering || childrenAll || selfMatch(c) || hasMatchingChild(c)) {
                    renderNode(parent, c, packIdx, childrenAll);
                }
            }
        }
    }

    private int countMatches(PackTree.Node n) {
        int c = selfMatch(n) ? 1 : 0;
        for (PackTree.Node ch : n.children) c += countMatches(ch);
        return c;
    }

    private boolean selfMatch(PackTree.Node n) {
        String q = query;
        if (q.isEmpty()) return true;
        if (scoreMatch(n.name, q) > 0) return true;
        if (scoreMatch(n.zhName, q) > 0) return true;
        if (scoreMatch(n.alias, q) > 0) return true;
        if (isAlpha(q)) {
            if (n.zhName != null && Pinyin.initials(n.zhName).contains(q)) return true;
            if (n.alias != null && Pinyin.initials(n.alias).contains(q)) return true;
        }
        for (String f : n.files) {
            if (scoreMatch(f, q) > 0) return true;
        }
        return false;
    }

    /** 0=不匹配，100=包含，60=子序列，30=差一个字符。 */
    private int scoreMatch(String target, String q) {
        if (target == null) return 0;
        String s = target.toLowerCase();
        if (s.contains(q)) return 100;
        if (q.length() >= 2 && hasCjk(s) && isSubsequence(q, s)) return 60;
        if (q.length() >= 2 && Math.abs(s.length() - q.length()) <= 1 && withinOneEdit(s, q)) return 30;
        return 0;
    }

    private boolean isAlpha(String s) {
        if (s.isEmpty()) return false;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (!((c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z'))) return false;
        }
        return true;
    }

    private boolean hasCjk(String s) {
        for (int i = 0; i < s.length(); i++) {
            if (s.charAt(i) >= 0x4E00 && s.charAt(i) <= 0x9FFF) return true;
        }
        return false;
    }

    /** q 的字符是否按顺序出现在 s 里（容错顺序打乱/漏字）。 */
    private boolean isSubsequence(String q, String s) {
        int j = 0;
        for (int i = 0; i < s.length() && j < q.length(); i++) {
            if (s.charAt(i) == q.charAt(j)) j++;
        }
        return j == q.length();
    }

    /** 编辑距离是否 <= 1（允许一个错字）。 */
    private boolean withinOneEdit(String a, String b) {
        int i = 0;
        int j = 0;
        int diff = 0;
        while (i < a.length() && j < b.length()) {
            if (a.charAt(i) == b.charAt(j)) {
                i++;
                j++;
                continue;
            }
            if (++diff > 1) return false;
            if (a.length() > b.length()) i++;
            else if (a.length() < b.length()) j++;
            else { i++; j++; }
        }
        if (i < a.length() || j < b.length()) diff++;
        return diff <= 1;
    }

    private boolean hasMatchingChild(PackTree.Node n) {
        for (PackTree.Node c : n.children) {
            if (selfMatch(c) || hasMatchingChild(c)) return true;
        }
        return false;
    }

    private void bindThumb(final ImageView iv, final int packIdx, final String entry) {
        if (!entry.toLowerCase().endsWith(".png")) return;
        final PackEntry p = packs.get(packIdx);
        if (p == null || p.file == null) return;
        final String key = packIdx + "|" + entry;
        // 点击事件必须先绑定：缩略图命中缓存时会提前 return，
        // 之前绑定语句放在缓存判断之后，导致已缓存的贴图点不开
        iv.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { showPreview(packIdx, entry); }
        });
        Bitmap cached = thumbCache.get(key);
        if (cached != null) {
            iv.setImageBitmap(cached);
            return;
        }
        iv.setTag(key);
        final String full = (p.info == null ? "" : p.info.prefix) + entry;
        new Thread(new Runnable() {
            public void run() {
                final Bitmap bmp = decodeThumb(p.file, full);
                if (bmp == null) return;
                thumbCache.put(key, bmp);
                ui.post(new Runnable() {
                    public void run() {
                        if (key.equals(iv.getTag())) iv.setImageBitmap(bmp);
                    }
                });
            }
        }).start();
    }

    private void showPreview(final int packIdx, final String entry) {
        final PackEntry p = packs.get(packIdx);
        if (p == null || p.file == null) return;
        final String full = (p.info == null ? "" : p.info.prefix) + entry;
        new Thread(new Runnable() {
            public void run() {
                final Bitmap bmp = decodePreview(p.file, full);
                ui.post(new Runnable() {
                    public void run() {
                        if (bmp == null) toast("这张图预览不了");
                        else showPreviewDialog(bmp, entry, packIdx);
                    }
                });
            }
        }).start();
    }

    private Bitmap decodePreview(File zip, String path) {
        try {
            ZipFile zf = new ZipFile(zip);
            try {
                ZipEntry e = zf.getEntry(path);
                if (e == null) {
                    Logger.e("预览", "找不到条目: " + path);
                    return null;
                }
                InputStream in = zf.getInputStream(e);
                ByteArrayOutputStream bos = new ByteArrayOutputStream();
                byte[] buf = new byte[8192];
                int n;
                while ((n = in.read(buf)) > 0) bos.write(buf, 0, n);
                in.close();
                byte[] data = bos.toByteArray();

                BitmapFactory.Options probe = new BitmapFactory.Options();
                probe.inJustDecodeBounds = true;
                BitmapFactory.decodeByteArray(data, 0, data.length, probe);
                int max = Math.max(getResources().getDisplayMetrics().widthPixels,
                        getResources().getDisplayMetrics().heightPixels);
                int sample = 1;
                while (probe.outWidth > 0 && probe.outWidth / (sample * 2) >= max) sample *= 2;

                BitmapFactory.Options o = new BitmapFactory.Options();
                o.inSampleSize = sample;
                return BitmapFactory.decodeByteArray(data, 0, data.length, o);
            } finally {
                zf.close();
            }
        } catch (Exception ex) {
            return null;
        }
    }

    /** 把贴图提取到缓存，交给像素编辑器修改。 */
    private void editTexture(int packIdx, String entry) {
        try {
            java.io.File src = new java.io.File(getCacheDir(), "edit_src.png");
            java.util.zip.ZipFile zf = new java.util.zip.ZipFile(packs.get(packIdx).file);
            java.util.zip.ZipEntry ze = zf.getEntry(entry);
            if (ze == null) {
                // 可能带外层目录前缀
                for (java.util.Enumeration<? extends java.util.zip.ZipEntry> en = zf.entries();
                     en.hasMoreElements(); ) {
                    java.util.zip.ZipEntry e = en.nextElement();
                    if (e.getName().endsWith(entry)) { ze = e; break; }
                }
            }
            if (ze == null) { zf.close(); toast("找不到该文件"); return; }
            java.io.InputStream in = zf.getInputStream(ze);
            java.io.FileOutputStream fos = new java.io.FileOutputStream(src);
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) fos.write(buf, 0, n);
            fos.close();
            in.close();
            // 同时提取动画元数据，编辑器据此分帧
            java.io.File metaOut = new java.io.File(getCacheDir(), "edit_src.png.mcmeta");
            if (metaOut.exists()) metaOut.delete();
            java.util.zip.ZipEntry me = zf.getEntry(entry + ".mcmeta");
            if (me == null) {
                for (java.util.Enumeration<? extends java.util.zip.ZipEntry> en = zf.entries();
                     en.hasMoreElements(); ) {
                    java.util.zip.ZipEntry e = en.nextElement();
                    if (e.getName().endsWith(entry + ".mcmeta")) { me = e; break; }
                }
            }
            if (me != null) {
                java.io.InputStream min = zf.getInputStream(me);
                java.io.FileOutputStream mout = new java.io.FileOutputStream(metaOut);
                byte[] mbuf = new byte[4096];
                int mn;
                while ((mn = min.read(mbuf)) > 0) mout.write(mbuf, 0, mn);
                mout.close();
                min.close();
            }
            zf.close();
            lastEditEntry = entry;
            android.content.Intent i = new android.content.Intent(this, PixelEditorActivity.class);
            i.putExtra("path", src.getAbsolutePath());
            i.putExtra("save", new java.io.File(getCacheDir(), "edit_dst.png").getAbsolutePath());
            startActivityForResult(i, REQ_EDIT);
        } catch (Throwable t) {
            toast("无法打开编辑：" + t.getMessage());
        }
    }

    private void showPreviewDialog(Bitmap bmp, String entry, final int packIdx) {
        final Dialog d = new Dialog(this);
        d.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER);
        box.setBackgroundColor(Color.parseColor("#F0000000"));

        ImageView iv = new ImageView(this);
        iv.setAdjustViewBounds(true);
        iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
        iv.setImageBitmap(bmp);
        LinearLayout.LayoutParams ivLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        box.addView(iv, ivLp);

        TextView tip = new TextView(this);
        String file = entry.substring(entry.lastIndexOf('/') + 1);
        tip.setText(file + "\n点击图片关闭");
        tip.setTextColor(Color.WHITE);
        tip.setTextSize(13);
        tip.setGravity(Gravity.CENTER);
        tip.setPadding(0, dp(10), 0, dp(16));
        box.addView(tip);

        iv.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { d.dismiss(); }
        });
        TextView editBtn = new TextView(this);
        editBtn.setText("编辑这张贴图");
        editBtn.setTextSize(15);
        editBtn.setTextColor(Color.WHITE);
        editBtn.setGravity(Gravity.CENTER);
        editBtn.setPadding(dp(18), dp(10), dp(18), dp(10));
        editBtn.setBackgroundColor(Theme.PRIMARY);
        editBtn.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                d.dismiss();
                editTexture(packIdx, entry);
            }
        });
        LinearLayout.LayoutParams btnLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        btnLp.bottomMargin = dp(24);
        box.addView(editBtn, btnLp);
        d.setContentView(box);
        if (d.getWindow() != null) {
            d.getWindow().setLayout(ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT);
            d.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        }
        d.show();
        if (d.getWindow() != null) {
            d.getWindow().setLayout(ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT);
        }
    }

    private Bitmap decodeThumb(File zip, String path) {
        try {
            ZipFile zf = new ZipFile(zip);
            try {
                ZipEntry e = zf.getEntry(path);
                if (e == null) return null;
                InputStream in = zf.getInputStream(e);
                ByteArrayOutputStream bos = new ByteArrayOutputStream();
                byte[] buf = new byte[8192];
                int n;
                while ((n = in.read(buf)) > 0) bos.write(buf, 0, n);
                in.close();
                byte[] data = bos.toByteArray();
                // 不设 inSampleSize：部分机型对小图采样会返回 null
                Bitmap bmp = BitmapFactory.decodeByteArray(data, 0, data.length);
                if (bmp == null) Logger.e("缩略图", "解码失败: " + path + " (" + data.length + " 字节)");
                return bmp;
            } finally {
                zf.close();
            }
        } catch (Exception ex) {
            Logger.e("预览", path + " 读取异常: " + ex);
            return null;
        }
    }

    // ------------------------------------------------------------- 合成台

    private void addToBench(int packIdx, PackTree.Node node) {
        List<String> fresh = new ArrayList<String>();
        for (String f : node.files) {
            if (!benchFiles.contains(f)) fresh.add(f);
        }
        if (fresh.isEmpty()) {
            toast("已经在合成台里了");
            return;
        }
        PackMerger.Sel sel = new PackMerger.Sel();
        sel.packIdx = packIdx;
        sel.label = packs.get(packIdx).name + " · " + node.name;
        sel.files.addAll(fresh);
        bench.add(sel);
        benchFiles.addAll(fresh);
        refreshBench();
    }

    private void refreshBench() {
        benchBox.removeAllViews();
        int total = 0;
        for (PackMerger.Sel s : bench) total += s.files.size();
        benchSummary.setText(bench.isEmpty() ? "空。在树上点 ＋ 放进来"
                : "已选 " + bench.size() + " 项，共 " + total + " 个文件");
        for (int i = 0; i < bench.size(); i++) {
            final int idx = i;
            PackMerger.Sel s = bench.get(i);
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(0, dp(3), 0, dp(3));
            TextView name = new TextView(this);
            name.setText(s.label + "  (" + s.files.size() + ")");
            name.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) { showSelDetail(idx); }
            });
            name.setTextSize(13);
            name.setTextColor(Theme.TEXT);
            LinearLayout.LayoutParams nlp = new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            row.addView(name, nlp);
            Button del = tinyButton("×");
            del.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) { removeSel(idx); }
            });
            row.addView(del);
            benchBox.addView(row);
        }
    }

    private void showSelDetail(final int idx) {
        if (idx < 0 || idx >= bench.size()) return;
        PackMerger.Sel s = bench.get(idx);
        String[] items = new String[s.files.size()];
        for (int i = 0; i < s.files.size(); i++) {
            String f = s.files.get(i);
            int cut = f.lastIndexOf('/');
            items[i] = cut < 0 ? f : f.substring(cut + 1);
        }
        new AlertDialog.Builder(this)
                .setTitle(s.label + "  ·  " + s.files.size() + " 个文件")
                .setItems(items, null)
                .setNegativeButton("关闭", null)
                .show();
    }

    private void removeSel(int idx) {
        PackMerger.Sel s = bench.remove(idx);
        benchFiles.removeAll(s.files);
        refreshBench();
    }

    // ------------------------------------------------------------- 选择器

    private void pickPacks() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("*/*");
        i.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
        startActivityForResult(i, REQ_ADD);
    }

    private void pickDir() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE);
        i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION
                | Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
        startActivityForResult(i, REQ_DIR);
    }

    private void pickCover() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("image/*");
        startActivityForResult(i, REQ_COVER);
    }

    private int findVersion(String v) {
        for (int i = 0; i < Versions.IDS.length; i++) {
            if (Versions.IDS[i].equals(v)) return i;
        }
        return -1;
    }

    private void chooseVersion() {
        final java.util.List<String> items = new java.util.ArrayList<String>();
        final java.util.List<Integer> ids = new java.util.ArrayList<Integer>();
        for (String v : POPULAR) {
            int i = findVersion(v);
            if (i >= 0) {
                items.add("\u2605 " + v + "    " + Versions.formatText(i) + "  （常用）");
                ids.add(i);
            }
        }
        items.add("\u2014\u2014\u2014  全部版本  \u2014\u2014\u2014");
        ids.add(-1);
        for (int i = 0; i < Versions.IDS.length; i++) {
            items.add(Versions.IDS[i] + "    " + Versions.formatText(i));
            ids.add(i);
        }
        new AlertDialog.Builder(this)
                .setTitle("选择目标版本")
                .setItems(items.toArray(new String[0]), new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface d, int which) {
                        int idx = ids.get(which);
                        if (idx < 0) return;
                        targetIndex = idx;
                        updateVersionText();
                    }
                })
                .setNegativeButton("取消", null)
                .show();
    }

    private int defaultTargetIndex() {
        for (int i = 0; i < Versions.IDS.length; i++) {
            if (Versions.IDS[i].equals("1.20.1")) return i;
        }
        return Versions.IDS.length - 1;
    }

    private void updateVersionText() {
        if (targetIndex < 0) { versionBtn.setText("点击选择版本"); return; }
        versionBtn.setText(Versions.IDS[targetIndex] + "    (格式 " + Versions.formatText(targetIndex) + ")");
    }

    private void restoreDir() {
        String d = prefs.getString("dir", null);
        String l = prefs.getString("dirLabel", null);
        if (d != null) {
            dirUri = Uri.parse(d);
            dirLabel = l;
            dirValue.setText("当前: " + (l == null ? "已选文件夹" : l));
        }
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        if (req == REQ_EDIT) {
            if (res == RESULT_OK && lastEditEntry != null) {
                try {
                    java.io.File src = new java.io.File(getCacheDir(), "edit_dst.png");
                    if (src.exists()) {
                        java.io.File dst = new java.io.File(getCacheDir(),
                                "edited_" + Math.abs(lastEditEntry.hashCode()) + ".png");
                        java.io.FileInputStream in = new java.io.FileInputStream(src);
                        java.io.FileOutputStream out = new java.io.FileOutputStream(dst);
                        byte[] buf = new byte[8192];
                        int n;
                        while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
                        out.close();
                        in.close();
                        edited.put(lastEditEntry, dst);
                        if (thumbCache != null) thumbCache.evictAll();
                        toast("已修改 " + lastEditEntry.substring(lastEditEntry.lastIndexOf('/') + 1)
                                + "，合并时生效");
                    }
                } catch (Throwable t) {
                    toast("保存修改失败：" + t.getMessage());
                }
            }
            return;
        }
        super.onActivityResult(req, res, data);
        if (res != RESULT_OK || data == null) return;

        if (req == REQ_ADD) {
            List<Uri> uris = new ArrayList<Uri>();
            if (data.getClipData() != null) {
                for (int i = 0; i < data.getClipData().getItemCount(); i++) {
                    uris.add(data.getClipData().getItemAt(i).getUri());
                }
            } else if (data.getData() != null) {
                uris.add(data.getData());
            }
            addPacks(uris);
        } else if (req == REQ_DIR && data.getData() != null) {
            dirUri = data.getData();
            try {
                getContentResolver().takePersistableUriPermission(dirUri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
            } catch (Exception ignored) { }
            dirLabel = treeLabel(dirUri);
            prefs.edit().putString("dir", dirUri.toString()).putString("dirLabel", dirLabel).apply();
            dirValue.setText("当前: " + dirLabel);
        } else if (req == REQ_COVER && data.getData() != null) {
            loadCover(data.getData());
        }
    }

    private void addPacks(final List<Uri> uris) {
        if (uris.isEmpty()) return;
        progress.setVisibility(View.VISIBLE);
        progress.setIndeterminate(true);
        new Thread(new Runnable() {
            public void run() {
                final List<PackEntry> added = new ArrayList<PackEntry>();
                for (Uri u : uris) {
                    try {
                        String name = queryName(u);
                        File dst = new File(getCacheDir(), "merge_" + System.currentTimeMillis()
                                + "_" + added.size() + ".zip");
                        copyUri(u, dst);
                        // 文件名大小写混淆的保护包：自动修复
                        if (ZipFixer.needsFix(dst)) {
                            File fixed = ZipFixer.fix(dst,
                                    new File(getCacheDir(), "fix_" + System.currentTimeMillis()
                                            + "_" + added.size() + ".zip"));
                            if (fixed != null) {
                                Logger.i("缝合", "检测到文件名混淆，已自动修复：" + name);
                                dst = fixed;
                            } else {
                                Logger.e("缝合", "自动修复失败（包过大或结构异常）：" + name);
                            }
                        }
                        PackEntry e = new PackEntry();
                        e.uri = u;
                        e.name = name;
                        e.file = dst;
                        e.info = PackMerger.readInfo(dst, name);
                        added.add(e);
                    } catch (final Exception ex) {
                        ui.post(new Runnable() {
                            public void run() { toast("读取失败: " + ex.getMessage()); }
                        });
                    }
                }
                ui.post(new Runnable() {
                    public void run() {
                        for (PackEntry e : added) packs.add(e);
                        if (baseIdx < 0 && !packs.isEmpty()) {
                            baseIdx = 0;
                            browseIdx = 0;
                            setBase(0);
                        } else if (browseIdx < 0 && !packs.isEmpty()) {
                            browse(0);
                        }
                        refreshPacks();
                        progress.setVisibility(View.GONE);
                        progress.setIndeterminate(false);
                    }
                });
            }
        }).start();
    }

    private void loadCover(Uri uri) {
        try {
            File dst = new File(getCacheDir(), "cover.png");
            copyUri(uri, dst);
            coverFile = dst;
            coverView.setImageBitmap(BitmapFactory.decodeFile(dst.getAbsolutePath()));
            coverView.setVisibility(View.VISIBLE);
        } catch (Exception e) {
            toast("封面读取失败: " + e.getMessage());
        }
    }

    private void copyUri(Uri u, File dst) throws Exception {
        InputStream in = getContentResolver().openInputStream(u);
        if (in == null) throw new Exception("打不开文件");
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

    private String queryName(Uri uri) {
        Cursor c = null;
        try {
            c = getContentResolver().query(uri, new String[]{OpenableColumns.DISPLAY_NAME}, null, null, null);
            if (c != null && c.moveToFirst()) {
                String n = c.getString(0);
                if (!TextUtils.isEmpty(n)) return n;
            }
        } catch (Exception ignored) {
        } finally { if (c != null) c.close(); }
        String p = uri.getLastPathSegment();
        return p == null ? "pack.zip" : p;
    }

    private String treeLabel(Uri uri) {
        try {
            return DocumentsContract.getTreeDocumentId(uri).replace("primary:", "").replace(":", "/");
        } catch (Exception e) {
            return uri.toString();
        }
    }

    // ------------------------------------------------------------- 缝合

    private void startMerge() {
        if (busy) return;
        if (packs.size() < 1) { toast("先添加材质包"); return; }
        if (baseIdx < 0) { toast("先选一个底包"); return; }
        if (bench.isEmpty()) { toast("合成台是空的，先在树上挑内容"); return; }
        if (targetIndex < 0) { toast("先选目标版本"); return; }
        if (dirUri == null) { toast("先选导出文件夹"); return; }
        String title = titleInput.getText().toString().trim();
        title = title.replaceAll("[\\\\/:*?\"<>|]", "_");
        if (title.isEmpty()) title = "缝合包";

        busy = true;
        mergeBtn.setEnabled(false);
        mergeBtn.setText("缝合中…");
        progress.setVisibility(View.VISIBLE);
        progress.setProgress(0);
        resultView.setText("");

        final String outName = title + ".zip";
        final String desc = descInput.getText().toString();
        final int major = Versions.MAJOR[targetIndex];
        final int minor = Versions.MINOR[targetIndex];
        final int bi = baseIdx;

        new Thread(new Runnable() {
            public void run() {
                final StringBuilder sb = new StringBuilder();
                boolean ok = true;
                try {
                    List<File> files = new ArrayList<File>();
                    for (PackEntry p : packs) files.add(p.file);
                    File tmp = new File(getCacheDir(), "merged.zip");
                    Logger.i("缝合", "开始：底包 " + bench.size() + " 项，输出 " + major + "." + minor);
                    PackMerger.Stats st = PackMerger.merge(files, bi, bench,
                            desc, major, minor, coverFile, tmp, edited,
                            new PackMerger.Progress() {
                                public void onProgress(final int pct, final String label) {
                                    ui.post(new Runnable() {
                                        public void run() {
                                            progress.setProgress(pct);
                                            resultView.setText(label);
                                        }
                                    });
                                }
                            });

                    File outFile = tmp;
                    PackEntry base = packs.get(bi);
                    if (base.info != null && base.info.major >= 0
                            && (base.info.major != major || base.info.minor != minor)) {
                        File converted = new File(getCacheDir(), "merged-converted.zip");
                        PackConverter.convert(tmp, converted,
                                base.info.major, base.info.minor, major, minor,
                                new PackConverter.Progress() {
                                    public void onProgress(final int pct, final String label) {
                                        ui.post(new Runnable() {
                                            public void run() {
                                                progress.setProgress(pct);
                                                resultView.setText("转换 " + label);
                                            }
                                        });
                                    }
                                });
                        outFile = converted;
                    }
                    writeToDir(dirUri, outName, outFile);
                    sb.append("完成 ✓\n");
                    sb.append("输出: ").append(outName).append('\n');
                    sb.append("目录: ").append(dirLabel == null ? "" : dirLabel).append('\n');
                    sb.append(st.summary());
                    if (outFile != tmp) outFile.delete();
                    tmp.delete();
                } catch (Exception e) {
                    ok = false;
                    sb.append("失败: ").append(e.getMessage());
                }
                final boolean fok = ok;
                ui.post(new Runnable() {
                    public void run() {
                        busy = false;
                        mergeBtn.setEnabled(true);
                        mergeBtn.setText("开始缝合");
                        progress.setVisibility(View.GONE);
                        resultView.setText(sb.toString());
                        resultView.setTextColor(fok ? accent : Color.parseColor("#D9534F"));
                    }
                });
            }
        }).start();
    }

    private Uri writeToDir(Uri tree, String fileName, File src) throws Exception {
        Uri doc = DocumentsContract.buildDocumentUriUsingTree(tree,
                DocumentsContract.getTreeDocumentId(tree));
        Uri file = DocumentsContract.createDocument(getContentResolver(), doc,
                "application/zip", fileName);
        if (file == null) throw new Exception("无法创建文件");
        InputStream in = new java.io.FileInputStream(src);
        OutputStream out = getContentResolver().openOutputStream(file, "w");
        if (out == null) throw new Exception("无法写入");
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
