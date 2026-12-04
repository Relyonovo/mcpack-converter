package com.mcpack.converter;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ContentValues;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.provider.MediaStore;
import android.provider.Settings;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedInputStream;
import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;

/** 检查 GitHub Release 并下载安装新版本（界面参考云析 YunX）。 */
public final class UpdateChecker {

    private static final String REPO = "Relyonovo/mcpack-converter";
    private static final String LATEST = "https://api.github.com/repos/" + REPO + "/releases/latest";
    /** GitHub 下载加速镜像站（国内直连不稳时用）。 */
    private static final String MIRROR = "https://cdn.gh-proxy.org/";

    private UpdateChecker() { }

    /** 进入检查更新流程：查最新 Release，有新版就弹下载对话框。 */
    public static void check(final Activity act) {
        final AlertDialog loading = new AlertDialog.Builder(act)
                .setTitle("检查更新")
                .setMessage("正在获取最新版本…")
                .setCancelable(false)
                .create();
        loading.show();
        new Thread(new Runnable() {
            public void run() {
                String err = null, tag = null, body = null, url = null;
                try {
                    HttpURLConnection c = (HttpURLConnection) new URL(LATEST).openConnection();
                    c.setConnectTimeout(12000);
                    c.setReadTimeout(12000);
                    c.setRequestProperty("Accept", "application/vnd.github+json");
                    c.setRequestProperty("User-Agent", "mcpack-converter");
                    int code = c.getResponseCode();
                    if (code != 200) {
                        err = "GitHub 返回 HTTP " + code
                                + (code == 403 ? "（请求过于频繁，稍后再试）" : "");
                    } else {
                        StringBuilder sb = new StringBuilder();
                        BufferedReader br = new BufferedReader(
                                new InputStreamReader(c.getInputStream(), "UTF-8"));
                        String line;
                        while ((line = br.readLine()) != null) sb.append(line);
                        br.close();
                        JSONObject root = new JSONObject(sb.toString());
                        tag = root.optString("tag_name", "");
                        body = root.optString("body", "");
                        JSONArray assets = root.optJSONArray("assets");
                        if (assets != null) {
                            for (int i = 0; i < assets.length(); i++) {
                                JSONObject a = assets.getJSONObject(i);
                                String n = a.optString("name", "");
                                if (n.endsWith(".apk")) {
                                    url = a.optString("browser_download_url", "");
                                    break;
                                }
                            }
                        }
                    }
                } catch (Throwable t) {
                    err = t.getMessage() == null ? t.toString() : t.getMessage();
                }
                final String ferr = err, ftag = tag, fbody = body, furl = url;
                act.runOnUiThread(new Runnable() {
                    public void run() {
                        loading.dismiss();
                        if (ferr != null) {
                            new AlertDialog.Builder(act)
                                    .setTitle("检查失败")
                                    .setMessage(ferr + "\n\n可以直接去 GitHub 查看最新版本。")
                                    .setPositiveButton("打开 GitHub", new DialogInterface.OnClickListener() {
                                        public void onClick(DialogInterface d, int w) {
                                            openUrl(act, "https://github.com/" + REPO + "/releases");
                                        }
                                    })
                                    .setNegativeButton("关闭", null)
                                    .show();
                            return;
                        }
                        String cur = currentVersion(act);
                        if (ftag == null || ftag.isEmpty() || !isNewer(ftag, cur)) {
                            new AlertDialog.Builder(act)
                                    .setTitle("检查更新")
                                    .setMessage("已是最新版本（当前 " + cur + "）。")
                                    .setPositiveButton("好", null)
                                    .show();
                            return;
                        }
                        showRelease(act, ftag, fbody, furl, cur);
                    }
                });
            }
        }).start();
    }

    /** 有新版本时的对话框：更新说明 + 直连/镜像下载。 */
    private static void showRelease(final Activity act, final String tag, String body,
                                    final String url, final String cur) {
        String text = clean(body);
        if (text.isEmpty()) text = "（这个版本没有写更新说明）";
        AlertDialog.Builder b = new AlertDialog.Builder(act)
                .setTitle("发现新版本 " + tag)
                .setMessage("当前版本 " + cur + "\n\n" + text)
                .setPositiveButton("GitHub 下载", new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface d, int w) {
                        downloadAndInstall(act, url, tag);
                    }
                })
                .setNeutralButton("镜像下载", new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface d, int w) {
                        downloadAndInstall(act, MIRROR + url, tag);
                    }
                })
                .setNegativeButton("稍后", null);
        if (url == null || url.isEmpty()) {
            b.setMessage("当前版本 " + cur + "\n\n" + text
                    + "\n\n这个 Release 没有附带 APK，请到 GitHub 页面下载。")
                    .setPositiveButton("打开 GitHub", new DialogInterface.OnClickListener() {
                        public void onClick(DialogInterface d, int w) {
                            openUrl(act, "https://github.com/" + REPO + "/releases");
                        }
                    })
                    .setNeutralButton(null, null)
                    .setNegativeButton("关闭", null);
        }
        b.show();
    }

    /** 下载 APK 到系统下载目录，完成后拉起安装器。 */
    private static void downloadAndInstall(final Activity act, final String url, final String tag) {
        final ProgressBar bar = new ProgressBar(act, null, android.R.attr.progressBarStyleHorizontal);
        bar.setMax(100);
        final TextView msg = new TextView(act);
        msg.setText("正在下载…");
        LinearLayout box = new LinearLayout(act);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(Theme.dp(act, 24), Theme.dp(act, 10), Theme.dp(act, 24), Theme.dp(act, 10));
        box.addView(bar, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        box.addView(msg);
        final AlertDialog dialog = new AlertDialog.Builder(act)
                .setTitle("下载 " + tag)
                .setView(box)
                .setCancelable(false)
                .create();
        dialog.show();
        new Thread(new Runnable() {
            public void run() {
                InputStream in = null;
                OutputStream out = null;
                Uri item = null;
                String err = null;
                try {
                    HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
                    c.setConnectTimeout(15000);
                    c.setReadTimeout(30000);
                    c.setInstanceFollowRedirects(true);
                    c.setRequestProperty("User-Agent", "mcpack-converter");
                    int code = c.getResponseCode();
                    if (code != 200) throw new Exception("HTTP " + code);
                    long total = c.getContentLength();
                    String name = "mcpack-converter-" + tag + ".apk";
                    ContentValues cv = new ContentValues();
                    cv.put(MediaStore.Downloads.DISPLAY_NAME, name);
                    cv.put(MediaStore.Downloads.MIME_TYPE, "application/vnd.android.package-archive");
                    cv.put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS);
                    item = act.getContentResolver()
                            .insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, cv);
                    if (item == null) throw new Exception("无法写入下载目录");
                    out = act.getContentResolver().openOutputStream(item);
                    in = new BufferedInputStream(c.getInputStream());
                    byte[] buf = new byte[1 << 16];
                    long done = 0;
                    int n;
                    while ((n = in.read(buf)) > 0) {
                        out.write(buf, 0, n);
                        done += n;
                        final int pct = total > 0 ? (int) (done * 100 / total) : -1;
                        final long fd = done, ft = total;
                        act.runOnUiThread(new Runnable() {
                            public void run() {
                                if (pct >= 0) bar.setProgress(pct);
                                msg.setText(ft > 0
                                        ? "正在下载 " + (fd >> 20) + " MB / " + (ft >> 20) + " MB"
                                        : "正在下载 " + (fd >> 20) + " MB");
                            }
                        });
                    }
                } catch (Throwable t) {
                    err = t.getMessage() == null ? t.toString() : t.getMessage();
                } finally {
                    try { if (in != null) in.close(); } catch (Throwable ignored) { }
                    try { if (out != null) out.close(); } catch (Throwable ignored) { }
                }
                final String ferr = err;
                final Uri fitem = item;
                act.runOnUiThread(new Runnable() {
                    public void run() {
                        dialog.dismiss();
                        if (ferr != null || fitem == null) {
                            new AlertDialog.Builder(act)
                                    .setTitle("下载失败")
                                    .setMessage(ferr == null ? "未知错误" : ferr)
                                    .setPositiveButton("好", null)
                                    .show();
                            return;
                        }
                        install(act, fitem);
                    }
                });
            }
        }).start();
    }

    /** 拉起系统安装器；没有「安装未知应用」权限时先引导去设置。 */
    private static void install(final Activity act, final Uri apk) {
        if (Build.VERSION.SDK_INT >= 26 && !act.getPackageManager().canRequestPackageInstalls()) {
            new AlertDialog.Builder(act)
                    .setTitle("需要安装权限")
                    .setMessage("请在系统设置里允许本应用安装应用，然后回来重新下载。")
                    .setPositiveButton("去设置", new DialogInterface.OnClickListener() {
                        public void onClick(DialogInterface d, int w) {
                            try {
                                act.startActivity(new Intent(
                                        Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                                        Uri.parse("package:" + act.getPackageName())));
                            } catch (Throwable ignored) { }
                        }
                    })
                    .setNegativeButton("取消", null)
                    .show();
            return;
        }
        Intent i = new Intent(Intent.ACTION_VIEW);
        i.setDataAndType(apk, "application/vnd.android.package-archive");
        i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        try {
            act.startActivity(i);
        } catch (Throwable t) {
            new AlertDialog.Builder(act)
                    .setTitle("无法打开安装器")
                    .setMessage("APK 已保存到下载目录，请手动安装：\n" + apk)
                    .setPositiveButton("好", null)
                    .show();
        }
    }

    private static void openUrl(Activity act, String url) {
        try {
            act.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
        } catch (Throwable ignored) { }
    }

    static String currentVersion(Activity act) {
        try {
            PackageInfo pi = act.getPackageManager().getPackageInfo(act.getPackageName(), 0);
            return pi.versionName == null ? "?" : pi.versionName;
        } catch (Throwable t) {
            return "?";
        }
    }

    /** v3.1.1 / 3.2.3 这类版本号逐段比较。 */
    static boolean isNewer(String latest, String current) {
        int[] a = parseVersion(latest), b = parseVersion(current);
        for (int i = 0; i < a.length; i++) {
            if (a[i] > b[i]) return true;
            if (a[i] < b[i]) return false;
        }
        return false;
    }

    private static int[] parseVersion(String v) {
        int[] out = new int[4];
        if (v == null) return out;
        String s = v.trim().toLowerCase();
        if (s.startsWith("v")) s = s.substring(1);
        String[] parts = s.split("[^0-9]+");
        int k = 0;
        for (String p : parts) {
            if (p.isEmpty() || k >= out.length) continue;
            try { out[k++] = Integer.parseInt(p); } catch (Throwable ignored) { }
        }
        return out;
    }

    /** 更新说明去掉 HTML/图片/链接装饰，保留可读文本。 */
    static String clean(String s) {
        if (s == null) return "";
        s = s.replaceAll("(?is)<img[^>]*>", "");
        s = s.replaceAll("(?s)<!--.*?-->", "");
        s = s.replaceAll("<[^>]+>", "");
        s = s.replaceAll("\\[([^\\]]*)\\]\\([^)]*\\)", "$1");
        s = s.replaceAll("(?m)^[#>\\s]*[-*]\\s+", "· ");
        s = s.replaceAll("[#>*`]", "");
        s = s.replaceAll("\\n{3,}", "\\n\\n");
        if (s.length() > 1800) s = s.substring(0, 1800) + "…";
        return s.trim();
    }
}
