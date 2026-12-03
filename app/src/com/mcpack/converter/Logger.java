package com.mcpack.converter;

import android.content.Context;

import java.io.File;
import java.io.FileOutputStream;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** 运行日志：内存 + 文件，供日志页查看与分享。 */
public final class Logger {

    private static final int MAX_LINES = 500;
    private static final List<String> lines = new ArrayList<String>();
    private static File logFile;
    private static final SimpleDateFormat FMT =
            new SimpleDateFormat("MM-dd HH:mm:ss", Locale.US);

    private Logger() { }

    public static synchronized void init(Context c) {
        if (logFile != null) return;
        try {
            logFile = new File(c.getFilesDir(), "run.log");
            if (logFile.exists()) {
                java.io.BufferedReader r = new java.io.BufferedReader(
                        new java.io.FileReader(logFile));
                String line;
                while ((line = r.readLine()) != null) {
                    lines.add(line);
                }
                r.close();
                while (lines.size() > MAX_LINES) lines.remove(0);
            }
        } catch (Throwable ignored) { }
    }

    public static synchronized void i(String tag, String msg) {
        add("[" + FMT.format(new Date()) + "] " + tag + "  " + msg);
    }

    public static synchronized void e(String tag, String msg) {
        add("[" + FMT.format(new Date()) + "] [错误] " + tag + "  " + msg);
    }

    private static void add(String line) {
        lines.add(line);
        while (lines.size() > MAX_LINES) lines.remove(0);
        save();
    }

    private static void save() {
        if (logFile == null) return;
        try {
            FileOutputStream fos = new FileOutputStream(logFile);
            StringBuilder sb = new StringBuilder();
            for (String l : lines) sb.append(l).append('\n');
            fos.write(sb.toString().getBytes("UTF-8"));
            fos.close();
        } catch (Throwable ignored) { }
    }

    public static synchronized String dump() {
        if (lines.isEmpty()) return "（暂无日志）";
        StringBuilder sb = new StringBuilder();
        for (String l : lines) sb.append(l).append('\n');
        return sb.toString();
    }

    public static synchronized void clear() {
        lines.clear();
        save();
    }

    public static synchronized int count() {
        return lines.size();
    }
}
