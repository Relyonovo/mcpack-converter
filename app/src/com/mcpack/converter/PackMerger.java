package com.mcpack.converter;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedOutputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.Deflater;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipOutputStream;

/** 多个材质包按分类缝合。 */
public final class PackMerger {

    public interface Progress {
        void onProgress(int pct, String label);
    }

    public static final class PackInfo {
        public String name = "";
        public int major = -1;
        public int minor = 0;
        public String description = "";
        public String prefix = "";
        public int[] counts = new int[PackCategory.NAMES.length];
        public final List<String> files = new ArrayList<String>();

        public String summary() {
            StringBuilder sb = new StringBuilder();
            sb.append(PackConverter.formatText(major, minor));
            for (int i = 0; i < counts.length; i++) {
                if (counts[i] > 0 && i != PackCategory.MISC) {
                    sb.append(" · ").append(PackCategory.NAMES[i]).append(' ').append(counts[i]);
                }
            }
            return sb.toString();
        }
    }

    /** 合成台里的一项：来自某个包的若干文件。 */
    public static final class Sel {
        public int packIdx;
        public String label;
        public final List<String> files = new ArrayList<String>();
    }

    public static final class Stats {
        public int files;
        public int overridden;
        public int metaWritten;
        public long bytes;

        public String summary() {
            StringBuilder sb = new StringBuilder();
            sb.append("共 ").append(files).append(" 个文件");
            if (overridden > 0) sb.append("，其中 ").append(overridden).append(" 个被覆盖");
            return sb.toString();
        }
    }

    private PackMerger() { }

    /** 探测解压后套在外面的一层目录。 */
    private static String detectPrefix(ZipFile zf) {
        for (Enumeration<? extends ZipEntry> en = zf.entries(); en.hasMoreElements(); ) {
            String n = en.nextElement().getName();
            if (n.endsWith("pack.mcmeta")) {
                String pfx = n.substring(0, n.length() - "pack.mcmeta".length());
                if (pfx.endsWith("/") && pfx.indexOf('/') == pfx.length() - 1) return pfx;
                return "";
            }
        }
        return "";
    }

    public static boolean isJunk(String path) {
        String n = path.toLowerCase();
        return n.endsWith("/.ds_store") || n.equals(".ds_store")
                || n.endsWith("/thumbs.db") || n.equals("thumbs.db")
                || n.contains("desktop.ini")
                || n.startsWith("__macosx/");
    }

    public static boolean isMetaFile(String path) {
        return "pack.mcmeta".equals(path) || "pack.png".equals(path);
    }

    /** 读取包的格式号、描述和分类文件数。 */
    public static PackInfo readInfo(File zip, String displayName) throws Exception {
        PackInfo info = new PackInfo();
        info.name = displayName;
        ZipFile zf = new ZipFile(zip);
        try {
            String prefix = detectPrefix(zf);
            info.prefix = prefix;
            for (Enumeration<? extends ZipEntry> en = zf.entries(); en.hasMoreElements(); ) {
                ZipEntry ze = en.nextElement();
                if (ze.isDirectory()) continue;
                String n = ze.getName();
                if (n.startsWith("__MACOSX/")) continue;
                if (!prefix.isEmpty() && n.startsWith(prefix)) n = n.substring(prefix.length());
                if ("pack.mcmeta".equals(n)) {
                    ByteArrayOutputStream bos = new ByteArrayOutputStream();
                    InputStream in = zf.getInputStream(ze);
                    byte[] buf = new byte[4096];
                    int k;
                    while ((k = in.read(buf)) > 0) bos.write(buf, 0, k);
                    String text = new String(bos.toByteArray(), "UTF-8");
                    int[] minor = new int[1];
                    info.major = parseFormat(text, minor);
                    info.minor = minor[0];
                    info.description = parseDescription(text);
                } else if (!isMetaFile(n) && !isJunk(n)) {
                    info.counts[PackCategory.classify(n)]++;
                    info.files.add(n);
                }
            }
        } finally {
            zf.close();
        }
        return info;
    }

    private static int parseFormat(String text, int[] minor) {
        try {
            JSONObject root = new JSONObject(text.startsWith("\uFEFF") ? text.substring(1) : text);
            JSONObject pack = root.optJSONObject("pack");
            if (pack == null) return -1;
            Object f = pack.opt("pack_format");
            if (f == null) f = pack.opt("max_format");
            if (f == null) f = pack.opt("min_format");
            if (f == null) return -1;
            return PackConverter.splitFormat(f, minor);
        } catch (Exception e) {
            return -1;
        }
    }

    private static String parseDescription(String text) {
        try {
            JSONObject root = new JSONObject(text.startsWith("\uFEFF") ? text.substring(1) : text);
            JSONObject pack = root.optJSONObject("pack");
            if (pack == null) return "";
            Object d = pack.opt("description");
            if (d == null) return "";
            if (d instanceof JSONObject) {
                JSONObject o = (JSONObject) d;
                if (o.has("text")) return o.optString("text", "");
                return o.toString();
            }
            if (d instanceof JSONArray) {
                JSONArray a = (JSONArray) d;
                StringBuilder sb = new StringBuilder();
                for (int i = 0; i < a.length(); i++) sb.append(a.optString(i, ""));
                return sb.toString();
            }
            return String.valueOf(d);
        } catch (Exception e) {
            return "";
        }
    }

    /**
     * 缝合。
     *
     * @param packs      所有材质包（缓存到本地的 zip）
     * @param baseIdx    底包下标
     * @param catSource  每个分类由哪个包提供，-1 或等于 baseIdx 表示用底包
     */
    public static Stats merge(List<File> packs, int baseIdx, List<Sel> sels,
                              String description, int major, int minor,
                              File coverPng, File out, Progress progress) throws Exception {
        return merge(packs, baseIdx, sels, description, major, minor, coverPng, out,
                new java.util.HashMap<String, File>(), progress);
    }

    public static Stats merge(List<File> packs, int baseIdx, List<Sel> sels,
                              String description, int major, int minor,
                              File coverPng, File out,
                              java.util.Map<String, File> overrides,
                              Progress progress) throws Exception {
        Stats st = new Stats();
        ZipFile[] zfs = new ZipFile[packs.size()];
        try {
            for (int i = 0; i < zfs.length; i++) zfs[i] = new ZipFile(packs.get(i));

            List<List<String>> entries = new ArrayList<List<String>>();
            String[] prefixes = new String[zfs.length];
            for (int i = 0; i < zfs.length; i++) {
                ZipFile zf = zfs[i];
                String prefix = detectPrefix(zf);
                prefixes[i] = prefix;
                List<String> list = new ArrayList<String>();
                for (Enumeration<? extends ZipEntry> en = zf.entries(); en.hasMoreElements(); ) {
                    ZipEntry ze = en.nextElement();
                    if (ze.isDirectory()) continue;
                    String n = ze.getName();
                    if (n.startsWith("__MACOSX/")) continue;
                    if (!prefix.isEmpty() && n.startsWith(prefix)) n = n.substring(prefix.length());
                    if (isMetaFile(n) || isJunk(n)) continue;
                    list.add(n);
                }
                entries.add(list);
            }

            LinkedHashMap<String, Integer> finalMap = new LinkedHashMap<String, Integer>();
            for (String p : entries.get(baseIdx)) finalMap.put(p, baseIdx);

            for (Sel sel : sels) {
                if (sel.packIdx < 0 || sel.packIdx >= zfs.length) continue;
                for (String p : sel.files) {
                    if (isMetaFile(p)) continue;
                    if (finalMap.containsKey(p)) st.overridden++;
                    finalMap.put(p, sel.packIdx);
                }
            }

            ZipOutputStream zos = new ZipOutputStream(
                    new BufferedOutputStream(new FileOutputStream(out), 1 << 16));
            zos.setLevel(Deflater.BEST_COMPRESSION);
            byte[] buf = new byte[1 << 16];
            int done = 0;
            int lastPct = -1;
            try {
                for (Map.Entry<String, Integer> e : finalMap.entrySet()) {
                    String path = e.getKey();
                    int pi = e.getValue();
                    String orig = prefixes[pi] + path;
                    // 用户在编辑器里改过的贴图优先
                    File override = overrides == null ? null : overrides.get(path);
                    if (override != null && override.exists()) {
                        zos.putNextEntry(new ZipEntry(path));
                        java.io.InputStream oin = new java.io.FileInputStream(override);
                        int n;
                        while ((n = oin.read(buf)) > 0) {
                            zos.write(buf, 0, n);
                            st.bytes += n;
                        }
                        oin.close();
                        zos.closeEntry();
                        st.files++;
                        done++;
                        int pct = (int) (done * 100L / Math.max(finalMap.size(), 1));
                        if (pct != lastPct && progress != null) {
                            lastPct = pct;
                            progress.onProgress(pct, "正在写入 " + path);
                        }
                        continue;
                    }
                    ZipEntry src = zfs[pi].getEntry(orig);
                    if (src == null) continue;
                    zos.putNextEntry(new ZipEntry(path));
                    InputStream in = zfs[pi].getInputStream(src);
                    int n;
                    while ((n = in.read(buf)) > 0) {
                        zos.write(buf, 0, n);
                        st.bytes += n;
                    }
                    zos.closeEntry();
                    st.files++;
                    done++;
                    int pct = (int) (done * 100L / Math.max(finalMap.size(), 1));
                    if (pct != lastPct && progress != null) {
                        lastPct = pct;
                        progress.onProgress(pct, "正在写入 " + path);
                    }
                }

                // 封面
                if (coverPng != null && coverPng.exists()) {
                    zos.putNextEntry(new ZipEntry("pack.png"));
                    InputStream in = new java.io.FileInputStream(coverPng);
                    int n;
                    while ((n = in.read(buf)) > 0) zos.write(buf, 0, n);
                    in.close();
                    zos.closeEntry();
                } else if (zfs[baseIdx].getEntry(prefixes[baseIdx] + "pack.png") != null) {
                    zos.putNextEntry(new ZipEntry("pack.png"));
                    InputStream in = zfs[baseIdx].getInputStream(
                            zfs[baseIdx].getEntry(prefixes[baseIdx] + "pack.png"));
                    int n;
                    while ((n = in.read(buf)) > 0) zos.write(buf, 0, n);
                    in.close();
                    zos.closeEntry();
                }

                // pack.mcmeta
                JSONObject root = new JSONObject();
                JSONObject pack = new JSONObject();
                pack.put("pack_format", minor == 0 ? (Object) Integer.valueOf(major) : (Object) (major + "." + minor));
                pack.put("description", description == null ? "" : description);
                if (major >= 69) {
                    pack.put("min_format", minor == 0 ? (Object) Integer.valueOf(major) : (Object) (major + "." + minor));
                    JSONArray range = new JSONArray();
                    range.put(major);
                    range.put(minor);
                    pack.put("max_format", range);
                }
                root.put("pack", pack);
                zos.putNextEntry(new ZipEntry("pack.mcmeta"));
                zos.write(root.toString(2).getBytes("UTF-8"));
                zos.closeEntry();
                st.metaWritten = 1;
            } finally {
                zos.close();
            }
        } finally {
            for (ZipFile zf : zfs) {
                try { if (zf != null) zf.close(); } catch (Exception ignored) { }
            }
        }
        if (progress != null) progress.onProgress(100, "完成");
        return st;
    }
}
