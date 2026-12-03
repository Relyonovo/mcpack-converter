package com.mcpack.converter;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

/** 运行日志页：查看、复制、分享、清空。 */
public class LogActivity extends Activity {

    private TextView body;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Logger.init(this);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Theme.BG);
        root.setPadding(Theme.dp(this, 18), Theme.dp(this, 46),
                Theme.dp(this, 18), Theme.dp(this, 16));

        // 顶栏
        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);

        TextView back = new TextView(this);
        back.setText("←");
        back.setTextSize(24);
        back.setTextColor(Theme.TEXT);
        back.setPadding(0, 0, Theme.dp(this, 12), 0);
        back.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { finish(); }
        });
        top.addView(back, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView title = new TextView(this);
        title.setText("运行日志");
        title.setTextSize(22);
        title.setTypeface(null, Typeface.BOLD);
        title.setTextColor(Theme.TEXT);
        top.addView(title, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView share = new TextView(this);
        share.setText("分享");
        share.setTextSize(13);
        share.setTextColor(Theme.PRIMARY_TEXT);
        share.setBackground(Theme.shape(Theme.PRIMARY, 10, 0, this));
        share.setPadding(Theme.dp(this, 14), Theme.dp(this, 8),
                Theme.dp(this, 14), Theme.dp(this, 8));
        share.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { shareLog(); }
        });
        top.addView(share, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        root.addView(top, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // 工具行
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setPadding(0, Theme.dp(this, 12), 0, Theme.dp(this, 8));

        TextView copy = small("复制全部");
        copy.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
                if (cm != null) {
                    cm.setPrimaryClip(ClipData.newPlainText("mcpack-log", Logger.dump()));
                    Toast.makeText(LogActivity.this, "已复制到剪贴板", Toast.LENGTH_SHORT).show();
                }
            }
        });
        bar.addView(copy);

        TextView clear = small("清空");
        clear.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                Logger.clear();
                refresh();
                Toast.makeText(LogActivity.this, "日志已清空", Toast.LENGTH_SHORT).show();
            }
        });
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        clp.leftMargin = Theme.dp(this, 8);
        bar.addView(clear, clp);
        root.addView(bar);

        // 日志正文
        ScrollView scroll = new ScrollView(this);
        scroll.setBackground(Theme.shape(Theme.CARD, 12, Theme.BORDER, this));
        body = new TextView(this);
        body.setTextSize(11);
        body.setTextColor(Theme.TEXT2);
        body.setTypeface(Typeface.MONOSPACE);
        body.setPadding(Theme.dp(this, 12), Theme.dp(this, 10),
                Theme.dp(this, 12), Theme.dp(this, 10));
        body.setTextIsSelectable(true);
        scroll.addView(body, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        setContentView(root);
        refresh();
    }

    private TextView small(String text) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextSize(12);
        t.setTextColor(Theme.TEXT);
        t.setBackground(Theme.shape(Theme.CARD3, 8, Theme.BORDER, this));
        t.setPadding(Theme.dp(this, 10), Theme.dp(this, 6),
                Theme.dp(this, 10), Theme.dp(this, 6));
        return t;
    }

    private void refresh() {
        body.setText(Logger.dump());
    }

    private void shareLog() {
        String text = Logger.dump();
        Intent i = new Intent(Intent.ACTION_SEND);
        i.setType("text/plain");
        i.putExtra(Intent.EXTRA_SUBJECT, "材质包转换器运行日志");
        i.putExtra(Intent.EXTRA_TEXT, text);
        try {
            startActivity(Intent.createChooser(i, "分享日志"));
        } catch (Throwable t) {
            Toast.makeText(this, "无法分享：" + t.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }
}
