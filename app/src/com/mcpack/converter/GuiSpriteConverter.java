package com.mcpack.converter;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;

import java.io.ByteArrayOutputStream;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * GUI 图集拆分：1.20.1 的 textures/gui/icons.png 等图集 → 1.20.2+ 的 gui/sprites/*.png。
 * 布局数据来自 Fast-Pack 的 gui-sprites.json。
 */
public final class GuiSpriteConverter {

    private GuiSpriteConverter() { }

    /** 判断某张图是否有拆分条目。 */
    public static boolean hasAtlas(String source) {
        for (String[] e : GuiSprites.DATA) {
            if (e[0].equals(source)) return true;
        }
        return false;
    }

    /**
     * 把图集拆成精灵。
     *
     * @param source 图集相对路径（如 gui/icons.png）
     * @param png    图集 PNG 字节
     * @return target 相对路径 -> PNG 字节；失败返回 null
     */
    public static Map<String, byte[]> split(String source, byte[] png) {
        try {
            Bitmap bmp = BitmapFactory.decodeByteArray(png, 0, png.length);
            if (bmp == null) return null;
            Map<String, byte[]> out = new LinkedHashMap<String, byte[]>();
            for (String[] e : GuiSprites.DATA) {
                if (!e[0].equals(source)) continue;
                int x = Integer.parseInt(e[4]);
                int y = Integer.parseInt(e[5]);
                int w = Integer.parseInt(e[6]);
                int h = Integer.parseInt(e[7]);
                if (x < 0 || y < 0 || x + w > bmp.getWidth() || y + h > bmp.getHeight()) continue;
                Bitmap tile = Bitmap.createBitmap(bmp, x, y, w, h);
                // 全透明的精灵不生成：让游戏继续用原版图标，避免"图标消失"
                int[] px = new int[w * h];
                tile.getPixels(px, 0, w, 0, 0, w, h);
                boolean empty = true;
                for (int v : px) {
                    if ((v >>> 24) != 0) { empty = false; break; }
                }
                if (empty) { tile.recycle(); continue; }
                ByteArrayOutputStream bos = new ByteArrayOutputStream();
                tile.compress(Bitmap.CompressFormat.PNG, 100, bos);
                tile.recycle();
                out.put(e[1], bos.toByteArray());
            }
            bmp.recycle();
            return out.isEmpty() ? null : out;
        } catch (Throwable t) {
            return null;
        }
    }

    /**
     * 把精灵拼回图集：用 1.20.1 原版图集打底，再覆盖精灵。
     * 自动检测高清比例（128x 材质包是 2 倍），底图和坐标一起放大。
     */
    public static byte[] merge(String source, Map<String, byte[]> tiles) {
        try {
            String b64 = null;
            if ("gui/icons.png".equals(source)) b64 = GuiBaseImages.ICONS;
            else if ("gui/widgets.png".equals(source)) b64 = GuiBaseImages.WIDGETS;
            else if ("gui/container/inventory.png".equals(source)) b64 = GuiBaseImages.INVENTORY;
            if (b64 == null) return null;
            byte[] base = android.util.Base64.decode(b64, android.util.Base64.DEFAULT);
            Bitmap decoded = BitmapFactory.decodeByteArray(base, 0, base.length);
            if (decoded == null) return null;

            // 检测高清比例：第一个精灵宽 / 布局宽
            int scale = 1;
            for (String[] e : GuiSprites.DATA) {
                if (!e[0].equals(source)) continue;
                byte[] d = tiles.get(e[1]);
                if (d == null) continue;
                Bitmap t = BitmapFactory.decodeByteArray(d, 0, d.length);
                if (t == null) continue;
                int lw = Integer.parseInt(e[6]);
                scale = Math.max(1, Math.round((float) t.getWidth() / lw));
                t.recycle();
                break;
            }

            int outW = decoded.getWidth() * scale;
            int outH = decoded.getHeight() * scale;
            Bitmap out = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888);
            Canvas canvas = new Canvas(out);
            canvas.drawBitmap(decoded, null, new android.graphics.Rect(0, 0, outW, outH), null);
            decoded.recycle();

            for (String[] e : GuiSprites.DATA) {
                if (!e[0].equals(source)) continue;
                byte[] data = tiles.get(e[1]);
                if (data == null) continue;
                Bitmap tile = BitmapFactory.decodeByteArray(data, 0, data.length);
                if (tile == null) continue;
                int w = tile.getWidth();
                int h = tile.getHeight();
                int x = Integer.parseInt(e[4]) * scale;
                int y = Integer.parseInt(e[5]) * scale;
                if (x + w > outW || y + h > outH) { tile.recycle(); continue; }
                int[] px = new int[w * h];
                tile.getPixels(px, 0, w, 0, 0, w, h);
                out.setPixels(px, 0, w, x, y, w, h);
                tile.recycle();
            }
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            out.compress(Bitmap.CompressFormat.PNG, 100, bos);
            out.recycle();
            return bos.toByteArray();
        } catch (Throwable t) {
            return null;
        }
    }
}