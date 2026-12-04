package com.mcpack.converter;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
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
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(Theme.BG);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(Theme.dp(this, 20), Theme.dp(this, 46),
                Theme.dp(this, 20), Theme.dp(this, 28));
        scroll.addView(root, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // 顶栏
        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        TextView back = new TextView(this);
        back.setText("←");
        back.setTextSize(24);
        back.setTextColor(Theme.TEXT);
        back.setPadding(0, 0, Theme.dp(this, 14), 0);
        back.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { finish(); }
        });
        top.addView(back, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        TextView topTitle = new TextView(this);
        topTitle.setText("关于");
        topTitle.setTextSize(22);
        topTitle.setTypeface(null, Typeface.BOLD);
        topTitle.setTextColor(Theme.TEXT);
        top.addView(topTitle, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(top);

        // 图标
        ImageView icon = new ImageView(this);
        try {
            icon.setImageDrawable(getPackageManager().getApplicationIcon(getPackageName()));
        } catch (Throwable ignored) { }
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(
                Theme.dp(this, 92), Theme.dp(this, 92));
        ilp.topMargin = Theme.dp(this, 28);
        ilp.gravity = Gravity.CENTER_HORIZONTAL;
        icon.setLayoutParams(ilp);
        root.addView(icon);

        // 名称与版本
        TextView name = new TextView(this);
        name.setText("材质包转换器");
        name.setTextSize(24);
        name.setTypeface(null, Typeface.BOLD);
        name.setTextColor(Theme.TEXT);
        name.setGravity(Gravity.CENTER);
        name.setPadding(0, Theme.dp(this, 14), 0, 0);
        root.addView(name);

        String ver = "";
        try {
            ver = getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
        } catch (Throwable ignored) { }
        TextView version = new TextView(this);
        version.setText("v" + ver);
        version.setTextSize(13);
        version.setTextColor(Theme.TEXT2);
        version.setGravity(Gravity.CENTER);
        version.setPadding(0, Theme.dp(this, 4), 0, 0);
        root.addView(version);

        TextView desc = new TextView(this);
        desc.setText("Minecraft 资源包跨版本转换与缝合工具");
        desc.setTextSize(13);
        desc.setTextColor(Theme.TEXT2);
        desc.setGravity(Gravity.CENTER);
        desc.setPadding(0, Theme.dp(this, 6), 0, 0);
        root.addView(desc);

        // 关于软件
        root.addView(card("关于软件",
                "用于处理 Minecraft Java 版资源包：支持 1.7.10 至 26.4 共 80 个版本的跨版本转换，"
                        + "可合并多个资源包的指定内容，并内置支持笔画绘制、选区、调色与动画帧的像素编辑器。\n\n"
                        + "转换覆盖格式号、目录结构、纹理文件名、动画元数据、JSON 引用、天空资源、"
                        + "GUI 精灵、版式变更的旧纹理等项。"));

        // 功能
        root.addView(card("功能",
                "· 跨版本转换：80 个版本，自动处理路径与命名变更\n"
                        + "· 多包缝合：树状分类浏览，合成台按路径覆盖\n"
                        + "· GUI 精灵：1.20.2 前后双向拆分与合并\n"
                        + "· 天空格式：OptiFine / FabricSkyBoxes / Nuit 互转\n"
                        + "· 像素编辑：画笔、橡皮、油漆桶、魔棒、选区、调色、动画帧\n"
                        + "· 中文名与搜索：支持拼音首字母与容错匹配"));

        // GitHub
        LinearLayout repo = card("开源仓库",
                "github.com/Relyonovo/mcpack-converter");
        repo.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                try {
                    startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(REPO)));
                } catch (Throwable ignored) { }
            }
        });
        root.addView(repo);

        // 运行日志
        LinearLayout logCard = card("运行日志",
                "查看转换、缝合与编辑记录，可复制或分享给他人排查问题。");
        logCard.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                startActivity(new Intent(AboutActivity.this, LogActivity.class));
            }
        });
        root.addView(logCard);

        // 版本更新
        LinearLayout updateCard = card("版本更新",
                "从 GitHub 检查最新版本，直接下载并安装。");
        updateCard.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                UpdateChecker.check(AboutActivity.this);
            }
        });
        root.addView(updateCard);

        // 免责声明
        root.addView(card("免责声明",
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

        setContentView(scroll);
    }

    /** 卡片：标题 + 正文。 */
    private LinearLayout card(String title, String body) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(Theme.dp(this, 18), Theme.dp(this, 16),
                Theme.dp(this, 18), Theme.dp(this, 18));
        box.setBackground(Theme.shape(Theme.CARD, 16, Theme.BORDER, this));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Theme.dp(this, 16);
        box.setLayoutParams(lp);

        TextView t = new TextView(this);
        t.setText(title);
        t.setTextSize(15);
        t.setTypeface(null, Typeface.BOLD);
        t.setTextColor(Theme.PRIMARY);
        box.addView(t);

        TextView c = new TextView(this);
        c.setText(body);
        c.setTextSize(13);
        c.setTextColor(Theme.TEXT2);
        c.setLineSpacing(Theme.dp(this, 3), 1f);
        c.setPadding(0, Theme.dp(this, 8), 0, 0);
        box.addView(c);
        return box;
    }
}
