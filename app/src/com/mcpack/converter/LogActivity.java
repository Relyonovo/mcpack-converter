package com.mcpack.converter;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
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

        ImageView copy = Theme.iconButton(this, R.drawable.ic_content_copy, Theme.TEXT2);
        copy.setContentDescription("复制全部");
        copy.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
                if (cm != null) {
                    cm.setPrimaryClip(ClipData.newPlainText("mcpack-log", Logger.dump()));
                    Toast.makeText(LogActivity.this, "已复制到剪贴板", Toast.LENGTH_SHORT).show();
                }
            }
        });
        ImageView share = Theme.iconButton(this, R.drawable.ic_share, Theme.TEXT2);
        share.setContentDescription("分享");
        share.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { shareLog(); }
        });
        ImageView clear = Theme.iconButton(this, R.drawable.ic_delete, Theme.TEXT2);
        clear.setContentDescription("清空");
        clear.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                Logger.clear();
                refresh();
                Toast.makeText(LogActivity.this, "日志已清空", Toast.LENGTH_SHORT).show();
            }
        });

        LinearLayout page = Theme.page(this);
        page.addView(Theme.topBar(this, "运行日志", copy, share, clear));

        // 日志正文
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackground(Theme.shape(Theme.CARD, 18, Theme.BORDER, this));
        ScrollView scroll = new ScrollView(this);
        body = new TextView(this);
        body.setTextSize(12);
        body.setTextColor(Theme.TEXT2);
        body.setTypeface(Typeface.MONOSPACE);
        body.setPadding(Theme.dp(this, 14), Theme.dp(this, 12),
                Theme.dp(this, 14), Theme.dp(this, 12));
        body.setTextIsSelectable(true);
        scroll.addView(body, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        box.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        blp.leftMargin = Theme.dp(this, 16);
        blp.rightMargin = Theme.dp(this, 16);
        blp.topMargin = Theme.dp(this, 4);
        blp.bottomMargin = Theme.dp(this, 16);
        page.addView(box, blp);

        setContentView(page);
        refresh();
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
