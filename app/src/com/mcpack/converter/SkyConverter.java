package com.mcpack.converter;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;

import java.io.ByteArrayOutputStream;

/**
 * 天空资源跨版本迁移（1.21.9 前后）。
 *
 * 旧版： textures/environment/sun.png + moon_phases.png（4x2 月相图集）
 * 新版： textures/environment/celestial/sun.png + celestial/moon/{8 张}.png
 */
public final class SkyConverter {

    public static final String[] MOON_NAMES = {
            "full_moon", "waning_gibbous", "third_quarter", "waning_crescent",
            "new_moon", "waxing_crescent", "first_quarter", "waxing_gibbous"
    };

    private SkyConverter() { }

    public static boolean isModern(int major) {
        return major >= 69;
    }

    /** 路径迁移（sun 与月相目录），不需要图片处理。 */
    public static String mapPath(String path, boolean toModern) {
        if (toModern) {
            if (path.endsWith("/textures/environment/sun.png")) {
                return path.substring(0, path.length() - "/textures/environment/sun.png".length())
                        + "/textures/environment/celestial/sun.png";
            }
        } else {
            if (path.endsWith("/textures/environment/celestial/sun.png")) {
                return path.substring(0, path.length() - "/textures/environment/celestial/sun.png".length())
                        + "/textures/environment/sun.png";
            }
        }
        return path;
    }

    public static boolean isMoonAtlas(String path) {
        return path.endsWith("/textures/environment/moon_phases.png");
    }

    /** 返回 0-7 的月相序号，不是月相贴图返回 -1。 */
    public static int moonTileIndex(String path) {
        if (!path.contains("/textures/environment/celestial/moon/") || !path.endsWith(".png")) return -1;
        String file = path.substring(path.lastIndexOf('/') + 1);
        String base = file.substring(0, file.length() - 4);
        for (int i = 0; i < MOON_NAMES.length; i++) {
            if (MOON_NAMES[i].equals(base)) return i;
        }
        return -1;
    }

    public static String moonTilePath(String path, int index) {
        String dir = path.substring(0, path.lastIndexOf('/') + 1);
        return dir + MOON_NAMES[index] + ".png";
    }

    /** 图集拆 8 张，失败返回 null（例如非 Android 环境）。 */
    public static byte[][] splitAtlas(byte[] png) {
        try {
            Bitmap bmp = BitmapFactory.decodeByteArray(png, 0, png.length);
            if (bmp == null) return null;
            int w = bmp.getWidth() / 4;
            int h = bmp.getHeight() / 2;
            if (w <= 0 || h <= 0) { bmp.recycle(); return null; }
            byte[][] out = new byte[8][];
            for (int i = 0; i < 8; i++) {
                int col = i % 4;
                int row = i / 4;
                Bitmap tile = Bitmap.createBitmap(bmp, col * w, row * h, w, h);
                ByteArrayOutputStream bos = new ByteArrayOutputStream();
                tile.compress(Bitmap.CompressFormat.PNG, 100, bos);
                out[i] = bos.toByteArray();
                tile.recycle();
            }
            bmp.recycle();
            return out;
        } catch (Throwable t) {
            return null;
        }
    }

    /** 8 张月相拼图集，失败返回 null。 */
    public static byte[] joinTiles(byte[][] tiles) {
        try {
            Bitmap[] bmps = new Bitmap[8];
            int w = 0;
            int h = 0;
            for (int i = 0; i < 8; i++) {
                if (tiles[i] == null) return null;
                bmps[i] = BitmapFactory.decodeByteArray(tiles[i], 0, tiles[i].length);
                if (bmps[i] == null) return null;
                w = Math.max(w, bmps[i].getWidth());
                h = Math.max(h, bmps[i].getHeight());
            }
            Bitmap out = Bitmap.createBitmap(w * 4, h * 2, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(out);
            for (int i = 0; i < 8; i++) {
                c.drawBitmap(bmps[i], (i % 4) * w, (i / 4) * h, null);
                bmps[i].recycle();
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
