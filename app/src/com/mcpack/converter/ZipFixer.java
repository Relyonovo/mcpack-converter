package com.mcpack.converter;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.zip.Inflater;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipOutputStream;

/**
 * 修复"文件名大小写混淆"的 ZIP：中央目录用一套名字、本地头用另一套，
 * 导致 Java 的 ZipFile 读取时抛 BadZipFile。这里按中央目录重写一份标准 ZIP。
 */
public final class ZipFixer {

    private ZipFixer() { }

    /** 检测是否需要修复：比较中央目录与本地头的文件名是否一致。 */
    public static boolean needsFix(File zip) {
        if (zip == null || !zip.exists()) return false;
        try {
            byte[] all = readAll(zip);
            int eocd = findEocd(all);
            if (eocd < 0) return false;
            int cd = findCdStart(all, u32(all, eocd + 16));
            if (cd < 0) return false;
            int nlen = u16(all, cd + 28);
            if (cd + 46 + nlen > all.length) return false;
            String cdName = new String(all, cd + 46, nlen, "UTF-8");
            int localOff = u32(all, cd + 42);
            if (localOff + 30 > all.length) return false;
            int lnlen = u16(all, localOff + 26);
            if (localOff + 30 + lnlen > all.length) return false;
            String localName = new String(all, localOff + 30, lnlen, "UTF-8");
            return !cdName.equals(localName);
        } catch (Throwable t) {
            return false;
        }
    }

    /** 从 hint 附近找中央目录起点（EOCD 偏移可能被故意改乱）。 */
    private static int findCdStart(byte[] all, int hint) {
        if (hint < 0 || hint >= all.length - 4) return -1;
        if (u32(all, hint) == 0x02014b50) return hint;
        int end = Math.min(all.length - 4, hint + 128);
        for (int i = hint; i < end; i++) {
            if (all[i] == 0x50 && all[i + 1] == 0x4b && all[i + 2] == 0x01 && all[i + 3] == 0x02) {
                return i;
            }
        }
        return -1;
    }

    /**
     * 重写 ZIP：不信任中央目录的 localOffset（可能被故意改乱），
     * 先扫描全部本地头建立「小写文件名 -> 位置」映射，再按中央目录写数据。
     */
    public static File fix(File src, File dst) {
        try {
            // 整个 ZIP 读进内存做修复，过大的包直接跳过，避免 OOM
            if (src.length() > 64L * 1024 * 1024) return null;
            byte[] all = readAll(src);
            int eocd = findEocd(all);
            if (eocd < 0) return null;
            int cd = findCdStart(all, u32(all, eocd + 16));
            if (cd < 0) return null;
            int count = u16(all, eocd + 10);

            // 扫描本地头
            java.util.Map<String, int[]> local = new java.util.HashMap<String, int[]>();
            for (int i = 0; i + 30 <= all.length; i++) {
                if (all[i] == 0x50 && all[i + 1] == 0x4b && all[i + 2] == 0x03 && all[i + 3] == 0x04) {
                    int lnlen = u16(all, i + 26);
                    int lelen = u16(all, i + 28);
                    if (i + 30 + lnlen > all.length) continue;
                    String name = new String(all, i + 30, lnlen, "UTF-8");
                    int method = u16(all, i + 8);
                    int csize = u32(all, i + 18);
                    String key = name.toLowerCase();
                    if (!local.containsKey(key)) {
                        local.put(key, new int[]{i, method, i + 30 + lnlen + lelen, csize});
                    }
                }
            }

            ZipOutputStream zos = new ZipOutputStream(new FileOutputStream(dst));
            int pos = cd;
            for (int i = 0; i < count; i++) {
                if (pos + 46 > all.length) break;
                if (u32(all, pos) != 0x02014b50) break;
                int method = u16(all, pos + 10);
                int csize = u32(all, pos + 20);
                int nlen = u16(all, pos + 28);
                int elen = u16(all, pos + 30);
                int clen = u16(all, pos + 32);
                String name = new String(all, pos + 46, nlen, "UTF-8");
                pos += 46 + nlen + elen + clen;

                if (name.endsWith("/")) {
                    zos.putNextEntry(new ZipEntry(name));
                    zos.closeEntry();
                    continue;
                }
                int[] loc = local.get(name.toLowerCase());
                if (loc == null) continue;
                int localMethod = loc[1];
                int dataStart = loc[2];
                // 优先用本地头的压缩长度：中央目录里的 csize 也可能被改乱
                int size = loc[3] > 0 ? loc[3] : csize;
                if (dataStart + size > all.length || size <= 0) continue;
                byte[] data;
                if (localMethod == 0) {
                    data = new byte[size];
                    System.arraycopy(all, dataStart, data, 0, size);
                } else if (localMethod == 8) {
                    Inflater inf = new Inflater(true);
                    try {
                        inf.setInput(all, dataStart, size);
                        ByteArrayOutputStream bos = new ByteArrayOutputStream();
                        byte[] tmp = new byte[1 << 16];
                        int n;
                        while ((n = inf.inflate(tmp)) > 0) bos.write(tmp, 0, n);
                        data = bos.toByteArray();
                    } catch (java.util.zip.DataFormatException dfe) {
                        continue;
                    } finally {
                        inf.end();
                    }
                } else {
                    continue;
                }
                // 保护包会改 PNG 的 chunk CRC 并塞尾部垃圾
                data = fixPng(trimPng(data));
                zos.putNextEntry(new ZipEntry(name));
                zos.write(data);
                zos.closeEntry();
            }
            zos.close();
            return dst;
        } catch (Throwable t) {
            try { dst.delete(); } catch (Throwable ignored) { }
            return null;
        }
    }

    /**
     * 把 8 位调色板 PNG（color type 3）转成 RGBA（color type 6）。
     * Android 的 BitmapFactory 对部分调色板 PNG 不兼容，RGBA 最稳。
     */
    private static byte[] paletteToRgba(byte[] d, byte[] raw, byte[] idat) {
        try {
            int pos = 8;
            int w = 0, h = 0, bitDepth = 0, colorType = -1;
            byte[] plte = null, trns = null;
            while (pos + 12 <= d.length) {
                int len = ((d[pos] & 0xFF) << 24) | ((d[pos + 1] & 0xFF) << 16)
                        | ((d[pos + 2] & 0xFF) << 8) | (d[pos + 3] & 0xFF);
                if (len < 0 || pos + 12 + len > d.length) break;
                String type = "" + (char) d[pos + 4] + (char) d[pos + 5]
                        + (char) d[pos + 6] + (char) d[pos + 7];
                if ("IHDR".equals(type)) {
                    w = ((d[pos + 8] & 0xFF) << 24) | ((d[pos + 9] & 0xFF) << 16)
                            | ((d[pos + 10] & 0xFF) << 8) | (d[pos + 11] & 0xFF);
                    h = ((d[pos + 12] & 0xFF) << 24) | ((d[pos + 13] & 0xFF) << 16)
                            | ((d[pos + 14] & 0xFF) << 8) | (d[pos + 15] & 0xFF);
                    bitDepth = d[pos + 16] & 0xFF;
                    colorType = d[pos + 17] & 0xFF;
                } else if ("PLTE".equals(type)) {
                    plte = new byte[len];
                    System.arraycopy(d, pos + 8, plte, 0, len);
                } else if ("tRNS".equals(type)) {
                    trns = new byte[len];
                    System.arraycopy(d, pos + 8, trns, 0, len);
                } else if ("IEND".equals(type)) {
                    break;
                }
                pos += 12 + len;
            }
            if (colorType != 3 || bitDepth != 8 || plte == null || w <= 0 || h <= 0) return null;
            int rowLen = 1 + w;  // filter 字节 + 每像素 1 字节索引
            if (raw.length < (long) rowLen * h) return null;
            // 反 filter
            byte[] idx = new byte[w * h];
            byte[] prev = new byte[w];
            for (int y = 0; y < h; y++) {
                int ft = raw[y * rowLen] & 0xFF;
                byte[] cur = new byte[w];
                for (int x = 0; x < w; x++) {
                    int a = x > 0 ? (cur[x - 1] & 0xFF) : 0;
                    int b = prev[x] & 0xFF;
                    int c = x > 0 ? (prev[x - 1] & 0xFF) : 0;
                    int v = raw[y * rowLen + 1 + x] & 0xFF;
                    int out;
                    switch (ft) {
                        case 0: out = v; break;
                        case 1: out = v + a; break;
                        case 2: out = v + b; break;
                        case 3: out = v + ((a + b) >> 1); break;
                        case 4: out = v + paeth(a, b, c); break;
                        default: return null;
                    }
                    cur[x] = (byte) out;
                }
                System.arraycopy(cur, 0, idx, y * w, w);
                prev = cur;
            }
            // 编码 RGBA（filter 0）
            byte[] scan = new byte[h * (1 + w * 4)];
            for (int y = 0; y < h; y++) {
                int base = y * (1 + w * 4);
                scan[base] = 0;
                for (int x = 0; x < w; x++) {
                    int i = idx[y * w + x] & 0xFF;
                    int o = base + 1 + x * 4;
                    if (i * 3 + 2 < plte.length) {
                        scan[o] = plte[i * 3];
                        scan[o + 1] = plte[i * 3 + 1];
                        scan[o + 2] = plte[i * 3 + 2];
                    }
                    scan[o + 3] = trns != null && i < trns.length ? trns[i] : (byte) 0xFF;
                }
            }
            byte[] comp = deflateZlib(scan);
            if (comp == null) return null;
            java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
            out.write(new byte[]{(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A});
            // IHDR
            byte[] ihdr = new byte[13];
            ihdr[0] = (byte) (w >>> 24); ihdr[1] = (byte) (w >>> 16);
            ihdr[2] = (byte) (w >>> 8); ihdr[3] = (byte) w;
            ihdr[4] = (byte) (h >>> 24); ihdr[5] = (byte) (h >>> 16);
            ihdr[6] = (byte) (h >>> 8); ihdr[7] = (byte) h;
            ihdr[8] = 8;   // bit depth
            ihdr[9] = 6;   // RGBA
            ihdr[10] = 0; ihdr[11] = 0; ihdr[12] = 0;
            writeChunk(out, "IHDR", ihdr);
            writeChunk(out, "IDAT", comp);
            writeChunk(out, "IEND", new byte[0]);
            return out.toByteArray();
        } catch (Throwable t) {
            return null;
        }
    }

    private static int paeth(int a, int b, int c) {
        int p = a + b - c;
        int pa = Math.abs(p - a);
        int pb = Math.abs(p - b);
        int pc = Math.abs(p - c);
        if (pa <= pb && pa <= pc) return a;
        if (pb <= pc) return b;
        return c;
    }

    /**
     * 修复 PNG：保护包会改 chunk CRC、塞尾部垃圾、并破坏 zlib 的 Adler-32。
     * 做法：解析 chunk，解压 IDAT 原始数据后重新压缩，重建整张 PNG。
     */
    private static byte[] fixPng(byte[] d) {
        if (d.length < 8 || d[0] != (byte) 0x89 || d[1] != 'P' || d[2] != 'N' || d[3] != 'G') {
            return d;
        }
        int pos = 8;
        java.util.List<int[]> chunks = new java.util.ArrayList<int[]>();
        int idatStart = -1, idatEnd = -1;
        while (pos + 12 <= d.length) {
            int len = readU32BE(d, pos);
            if (len < 0 || pos + 12 + len > d.length) break;
            boolean idat = d[pos + 4] == 'I' && d[pos + 5] == 'D' && d[pos + 6] == 'A' && d[pos + 7] == 'T';
            boolean iend = d[pos + 4] == 'I' && d[pos + 5] == 'E' && d[pos + 6] == 'N' && d[pos + 7] == 'D';
            chunks.add(new int[]{pos, len});
            if (idat) {
                if (idatStart < 0) idatStart = pos + 8;
                idatEnd = pos + 8 + len;
            }
            pos += 12 + len;
            if (iend) break;
        }
        if (idatStart < 0 || idatEnd <= idatStart) return d;
        byte[] idat = new byte[idatEnd - idatStart];
        System.arraycopy(d, idatStart, idat, 0, idat.length);
        byte[] raw = inflateRaw(idat, 2);
        if (raw == null) return d;
        // 不重新压缩：只把 zlib 尾部的 Adler-32 改成正确值，压缩数据保持原样
        int adler = adler32(raw);
        int n = idat.length;
        if (n >= 6) {
            idat[n - 4] = (byte) (adler >>> 24);
            idat[n - 3] = (byte) (adler >>> 16);
            idat[n - 2] = (byte) (adler >>> 8);
            idat[n - 1] = (byte) adler;
        }
        // 调色板 PNG 在部分 Android 机型上 BitmapFactory 解不了，转成 RGBA
        byte[] rgba = paletteToRgba(d, raw, idat);
        if (rgba != null) return rgba;
        byte[] newIdat = idat;
        try {
            java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream(d.length + 64);
            out.write(d, 0, 8);
            for (int[] c : chunks) {
                int p = c[0], len = c[1];
                boolean idatChunk = d[p + 4] == 'I' && d[p + 5] == 'D' && d[p + 6] == 'A' && d[p + 7] == 'T';
                boolean iend = d[p + 4] == 'I' && d[p + 5] == 'E' && d[p + 6] == 'N' && d[p + 7] == 'D';
                if (idatChunk) continue;
                if (iend) writeChunk(out, "IDAT", newIdat);
                // 所有 chunk 都要重算 CRC：保护包把 CRC 全改坏了，
                // Android 的 BitmapFactory 会严格校验，JVM 的 ImageIO 不校验
                String type = "" + (char) d[p + 4] + (char) d[p + 5]
                        + (char) d[p + 6] + (char) d[p + 7];
                byte[] body = new byte[len];
                System.arraycopy(d, p + 8, body, 0, len);
                writeChunk(out, type, body);
            }
            return out.toByteArray();
        } catch (Throwable t) {
            return d;
        }
    }

    private static void writeChunk(java.io.ByteArrayOutputStream out, String type, byte[] body) {
        try {
            byte[] t = type.getBytes("US-ASCII");
            out.write((body.length >>> 24) & 0xFF);
            out.write((body.length >>> 16) & 0xFF);
            out.write((body.length >>> 8) & 0xFF);
            out.write(body.length & 0xFF);
            out.write(t);
            out.write(body);
            java.util.zip.CRC32 crc = new java.util.zip.CRC32();
            crc.update(t);
            crc.update(body);
            int v = (int) crc.getValue();
            out.write((v >>> 24) & 0xFF);
            out.write((v >>> 16) & 0xFF);
            out.write((v >>> 8) & 0xFF);
            out.write(v & 0xFF);
        } catch (Throwable ignored) { }
    }

    private static byte[] inflateRaw(byte[] d, int skip) {
        try {
            Inflater inf = new Inflater(true);
            try {
                inf.setInput(d, skip, d.length - skip);
                java.io.ByteArrayOutputStream bos = new java.io.ByteArrayOutputStream();
                byte[] tmp = new byte[1 << 15];
                int n;
                while ((n = inf.inflate(tmp)) > 0) bos.write(tmp, 0, n);
                return bos.toByteArray();
            } finally {
                inf.end();
            }
        } catch (Throwable t) {
            return null;
        }
    }

    private static int adler32(byte[] d) {
        int a = 1, b = 0;
        for (byte x : d) {
            a = (a + (x & 0xFF)) % 65521;
            b = (b + a) % 65521;
        }
        return (b << 16) | a;
    }

    private static byte[] deflateZlib(byte[] d) {
        try {
            java.util.zip.Deflater def = new java.util.zip.Deflater(
                    java.util.zip.Deflater.DEFAULT_COMPRESSION, false);
            def.setInput(d);
            def.finish();
            java.io.ByteArrayOutputStream bos = new java.io.ByteArrayOutputStream();
            byte[] tmp = new byte[1 << 15];
            while (!def.finished()) {
                int n = def.deflate(tmp);
                bos.write(tmp, 0, n);
            }
            def.end();
            return bos.toByteArray();
        } catch (Throwable t) {
            return null;
        }
    }

    private static int readU32BE(byte[] d, int off) {
        return ((d[off] & 0xFF) << 24) | ((d[off + 1] & 0xFF) << 16)
                | ((d[off + 2] & 0xFF) << 8) | (d[off + 3] & 0xFF);
    }

    private static int readU32(byte[] d, int off) {
        return (d[off] & 0xFF) | ((d[off + 1] & 0xFF) << 8)
                | ((d[off + 2] & 0xFF) << 16) | ((d[off + 3] & 0xFF) << 24);
    }

    /** 按 IEND chunk 截断 PNG，去掉尾部多余字节。 */
    private static byte[] trimPng(byte[] d) {
        if (d.length < 8 || d[0] != (byte) 0x89 || d[1] != 'P' || d[2] != 'N' || d[3] != 'G') {
            return d;
        }
        int pos = 8;
        while (pos + 8 <= d.length) {
            int len = ((d[pos] & 0xFF) << 24) | ((d[pos + 1] & 0xFF) << 16)
                    | ((d[pos + 2] & 0xFF) << 8) | (d[pos + 3] & 0xFF);
            if (len < 0 || pos + 12 + len > d.length) return d;
            boolean iend = d[pos + 4] == 'I' && d[pos + 5] == 'E'
                    && d[pos + 6] == 'N' && d[pos + 7] == 'D';
            int end = pos + 12 + len;
            if (iend) {
                if (end < d.length) {
                    byte[] out = new byte[end];
                    System.arraycopy(d, 0, out, 0, end);
                    return out;
                }
                return d;
            }
            pos = end;
        }
        return d;
    }

    private static int findEocd(byte[] b) {
        for (int i = b.length - 22; i >= 0 && i >= b.length - 65558; i--) {
            if (b[i] == 0x50 && b[i + 1] == 0x4b && b[i + 2] == 0x05 && b[i + 3] == 0x06) {
                return i;
            }
        }
        return -1;
    }

    private static int u16(byte[] b, int off) {
        return (b[off] & 0xFF) | ((b[off + 1] & 0xFF) << 8);
    }

    private static int u32(byte[] b, int off) {
        return (b[off] & 0xFF) | ((b[off + 1] & 0xFF) << 8)
                | ((b[off + 2] & 0xFF) << 16) | ((b[off + 3] & 0xFF) << 24);
    }

    private static byte[] readAll(File f) throws Exception {
        FileInputStream in = new FileInputStream(f);
        ByteArrayOutputStream bos = new ByteArrayOutputStream((int) f.length());
        byte[] buf = new byte[1 << 16];
        int n;
        while ((n = in.read(buf)) > 0) bos.write(buf, 0, n);
        in.close();
        return bos.toByteArray();
    }
}
