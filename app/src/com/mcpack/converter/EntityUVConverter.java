package com.mcpack.converter;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;

import java.io.ByteArrayOutputStream;

/** 实体贴图 UV 重排（当前支持箱子）。 */
public final class EntityUVConverter {

    private EntityUVConverter() { }

    /** 按箱子 UV 表重排一张纹理。mode: "single" / "left" / "right"。失败返回 null。 */
    public static byte[] remapChest(byte[] png, String mode) {
        int[][] regions;
        if ("left".equals(mode)) regions = ChestRegions.LEFT;
        else if ("right".equals(mode)) regions = ChestRegions.RIGHT;
        else regions = ChestRegions.SINGLE;
        try {
            Bitmap src = BitmapFactory.decodeByteArray(png, 0, png.length);
            if (src == null) return null;
            int w = src.getWidth();
            int h = src.getHeight();
            int[] pixels = new int[w * h];
            src.getPixels(pixels, 0, w, 0, 0, w, h);
            src.recycle();

            double scaleX = w / 64.0;
            double scaleY = h / 64.0;
            int[] out = new int[w * h];
            for (int[] r : regions) {
                int osx = (int) Math.round(r[0] * scaleX);
                int osy = (int) Math.round(r[1] * scaleY);
                int odx = (int) Math.round(r[2] * scaleX);
                int ody = (int) Math.round(r[3] * scaleY);
                int rw = (int) Math.round(r[4] * scaleX);
                int rh = (int) Math.round(r[5] * scaleY);
                boolean flipY = r[7] == 1;
                for (int y = 0; y < rh; y++) {
                    for (int x = 0; x < rw; x++) {
                        int px = osx + x;
                        int py = osy + (flipY ? rh - 1 - y : y);
                        int qx = odx + x;
                        int qy = ody + y;
                        if (px < 0 || py < 0 || px >= w || py >= h) continue;
                        if (qx < 0 || qy < 0 || qx >= w || qy >= h) continue;
                        out[qy * w + qx] = pixels[py * w + px];
                    }
                }
            }
            Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
            bmp.setPixels(out, 0, w, 0, 0, w, h);
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            bmp.compress(Bitmap.CompressFormat.PNG, 100, bos);
            bmp.recycle();
            return bos.toByteArray();
        } catch (Throwable t) {
            return null;
        }
    }

    public static boolean isChestTexture(String path) {
        return path.startsWith("assets/minecraft/textures/entity/chest/") && path.endsWith(".png");
    }
}
