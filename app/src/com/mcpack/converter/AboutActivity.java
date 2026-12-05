package com.mcpack.converter;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Outline;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** 关于页：版本信息、功能简介、GitHub 仓库、免责声明。 */
public class AboutActivity extends Activity {

    private static final String REPO = "https://github.com/Relyonovo/mcpack-converter";

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        LinearLayout page = Theme.page(this);
        page.addView(Theme.topBar(this, "关于"));

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(Theme.dp(this, 16), 0, Theme.dp(this, 16), Theme.dp(this, 24));
        scroll.addView(root, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        page.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        // 图标 + 名称 + 版本
        ImageView icon = new ImageView(this);
        try {
            icon.setImageDrawable(getPackageManager().getApplicationIcon(getPackageName()));
        } catch (Throwable ignored) { }
        icon.setClipToOutline(true);
        icon.setOutlineProvider(new ViewOutlineProvider() {
            public void getOutline(View v, Outline o) {
                o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), Theme.dp(v.getContext(), 22));
            }
        });
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(
                Theme.dp(this, 84), Theme.dp(this, 84));
        ilp.gravity = Gravity.CENTER_HORIZONTAL;
        ilp.topMargin = Theme.dp(this, 18);
        root.addView(icon, ilp);

        TextView name = new TextView(this);
        name.setText("材质包转换器");
        name.setTextSize(22);
        name.setTypeface(null, android.graphics.Typeface.BOLD);
        name.setTextColor(Theme.TEXT);
        name.setGravity(Gravity.CENTER);
        name.setPadding(0, Theme.dp(this, 14), 0, 0);
        root.addView(name);

        String ver = "";
        try {
            ver = getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
        } catch (Throwable ignored) { }
        TextView version = Theme.chip(this, "v" + ver, false);
        LinearLayout.LayoutParams vlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        vlp.gravity = Gravity.CENTER_HORIZONTAL;
        vlp.topMargin = Theme.dp(this, 8);
        root.addView(version, vlp);

        TextView desc = new TextView(this);
        desc.setText("Minecraft 资源包跨版本转换与缝合工具");
        desc.setTextSize(13);
        desc.setTextColor(Theme.TEXT2);
        desc.setGravity(Gravity.CENTER);
        desc.setPadding(0, Theme.dp(this, 10), 0, 0);
        root.addView(desc);

        // 关于软件
        root.addView(textCard("关于软件",
                "用于处理 Minecraft Java 版资源包：支持 1.7.10 至 26.4 共 80 个版本的跨版本转换，"
                        + "可合并多个资源包的指定内容，并内置支持笔画绘制、选区、调色与动画帧的像素编辑器。\n\n"
                        + "转换覆盖格式号、目录结构、纹理文件名、动画元数据、JSON 引用、天空资源、"
                        + "GUI 精灵、版式变更的旧纹理等项。"));

        // 功能
        root.addView(textCard("功能",
                "· 跨版本转换：80 个版本，自动处理路径与命名变更\n"
                        + "· 多包缝合：树状分类浏览，合成台按路径覆盖\n"
                        + "· GUI 精灵：1.20.2 前后双向拆分与合并\n"
                        + "· 天空格式：OptiFine / FabricSkyBoxes / Nuit 互转\n"
                        + "· 像素编辑：画笔、橡皮、油漆桶、魔棒、选区、调色、动画帧\n"
                        + "· 中文名与搜索：支持拼音首字母与容错匹配"));

        // 入口
        LinearLayout links = Theme.card(this);
        links.setPadding(Theme.dp(this, 6), Theme.dp(this, 6),
                Theme.dp(this, 6), Theme.dp(this, 6));
        Theme.Row log = Theme.row(this, R.drawable.ic_history,
                "运行日志", "转换、缝合与编辑记录", true).plain();
        log.view.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                startActivity(new Intent(AboutActivity.this, LogActivity.class));
            }
        });
        links.addView(log.view);
        View dv = Theme.divider(this);
        Theme.margin(dv, 10, 2, 10, 2);
        links.addView(dv);
        Theme.Row update = Theme.row(this, R.drawable.ic_cloud,
                "检查版本更新", "从 GitHub 获取最新版本", true).plain();
        update.view.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                UpdateChecker.check(AboutActivity.this);
            }
        });
        links.addView(update.view);
        View dv2 = Theme.divider(this);
        Theme.margin(dv2, 10, 2, 10, 2);
        links.addView(dv2);
        Theme.Row repo = Theme.row(this, R.drawable.ic_open_in_new,
                "开源仓库", "github.com/Relyonovo/mcpack-converter", true).plain();
        repo.view.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                try {
                    startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(REPO)));
                } catch (Throwable ignored) { }
            }
        });
        links.addView(repo.view);
        root.addView(links);

        // 免责声明
        root.addView(textCard("免责声明",
                "本应用仅供个人学习与技术交流使用，请勿用于任何商业用途。"
                        + "处理的资源包内容版权归原作者所有。"
                        + "本应用基于 GNU General Public License v3.0 开源。"));

        // 底部
        TextView footer = new TextView(this);
        footer.setText("Made with ❤ and DeepSeek");
        footer.setTextSize(11);
        footer.setTextColor(Theme.TEXT3);
        footer.setGravity(Gravity.CENTER);
        footer.setPadding(0, Theme.dp(this, 26), 0, 0);
        root.addView(footer);

        setContentView(page);
    }

    /** 卡片：小标题 + 正文。 */
    private LinearLayout textCard(String title, String body) {
        LinearLayout box = Theme.card(this);
        box.addView(Theme.cardTitle(this, title));
        TextView c = new TextView(this);
        c.setText(body);
        c.setTextSize(13);
        c.setTextColor(Theme.TEXT2);
        c.setLineSpacing(Theme.dp(this, 4), 1f);
        box.addView(c);
        return box;
    }
}
