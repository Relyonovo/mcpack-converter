package com.mcpack.converter;

/** 1.21.1 原版纹理（旧版布局不兼容时替换用）。 */
public final class MiscTextures {
    private MiscTextures() { }

    /** 1.7.10 原版粒子图集（128×128，钓鱼浮标在 (1,2) 格）。 */
    private static final String PARTICLES_1710 = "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";

    /** 资源路径 -> base64 PNG */
    public static final String[][] DATA = {
        {"assets/minecraft/textures/entity/bat.png", "iVBORw0KGgoAAAANSUhEUgAAACAAAAAgBAMAAACBVGfHAAAAJ1BMVEUAAAD///+CX39mSWRfUEZaP1hDNy8xKCInIh8mIR8eGxkbFxUAAACOD9xhAAAAAXRSTlMAQObYZgAAAORJREFUeNrdkDFOw0AQRb8ExIAvwE3SpuMKEaJIhbVyYwnksUUDBaxDReVktU0aJETlytFqOk6WvxsluUPe1zSvehpAVRG5BGaItH4v7heTFxBbiF2hqCd9b8yCopPmU+CD6Z0zPYWu/FYQvBmdK5NwPrQUpZajjlEEVY98qPLX7ZCBWOscIlWGRN2uk5jFFCJPtYjUBSOYQvH+/3hnm+AZwRSKdWOXy84HRjAFB1QZYcaTGHJGMAUnGMEUEBHEZSmFdz2V6tnK8S24mHfVx7TDt7tB4urh9+1n/oUjtxvub4NzZAc7+1zhJy3o3AAAAABJRU5ErkJggg=="},
        {"assets/minecraft/textures/gui/container/villager.png", "iVBORw0KGgoAAAANSUhEUgAAAgAAAAEABAMAAAA3vtNUAAAAFVBMVEUAAAD////GxsaLi4tVVVU3NzcAAADfJpm/AAAAAXRSTlMAQObYZgAAAaZJREFUeNrt20Fqg0AYgNFZZe+E9gAxOUBnyA1CL1DcWyi5/xGahQTdFAvCTJz3gTCzfWjUPxjCvY7GUKhDV0fvoVDfXR3FsRjAqYrOn6UAIgAAAAAAAAAAAAAAAAA0CTD8s7Q3gK+8vuvjiAAAAAAAAAAAAAAAAAAAAACA1V2GWalFgDwrAtgFwPLUTotNQwB5Ki42AJ6l1gFy8wCpdYDcPEBqHSA3CpCfpdYBsjPAb4C7gOcAT4LeBbwN7hKg76biYmMkBgAAAADz+m5W9NcYAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAOAlAC7D1HWjRXo1gDz1ttEiAgAAAAAAAAAAAAAAAAAAAABqB+i7qeNGi2gi5BIAAAAAAAAAAAAAAAAAAAAAAJgImQi5BAAAAAAAAAAAAAAAAAAAAAAAJkI+mwMAAICpsNsgAAAAAAAAAAAAAAAAAAAAAGADgI9ufcfHsbup8KmGAABoHeBWCuBwvlVRMYDwUwnAGAp1uNdRkCRJkiRJkiRJkiRJkiRJkiRJkiRJkiRJkiRJkiRJkiRJkv7qFzywpVv7gu+nAAAAAElFTkSuQmCC"},
        {"assets/minecraft/textures/entity/illager/vex.png", "iVBORw0KGgoAAAANSUhEUgAAACAAAAAgBAMAAACBVGfHAAAAMFBMVEUAAABthJtgeY9Ta4H////z+Pzg6fHG2eqivNWUrMOGn7eCl6t5kqp6j6RthJtgcoMKluMvAAAABHRSTlMAoKCgEjok+wAAAPlJREFUeNq1yL1Kw1AAhuE3hxYrRYm5gmivQL0Hwa1LnAtCFpdOjuKY4KBjfnYhIUPWEnIBhgxZRSjHC8hp3KWxkg5ndfD5pu8FDqNAKQkwKXIE9Fuj3zCQjECYDCaPs4tOQP9pDME4B1MAbIwTgJEwv2yixPcCPw2igGkcljlZ3YfP33WSJTB9yhG25HaJPLUBtkCdvl5fpVlVVRy3ntdQZW+eX6e77UIcNqAke0eq+JCgGvam4apoUGqtHtC067K9Q1O+l2WMJl9RvPAnl7+0L5Ao9NBB16GxZpZloTGFeWYC47l7DzrXcUF3sHTQjW9YoHMW4zn/5QeNK1xt8XQSVQAAAABJRU5ErkJggg=="},
        {"assets/minecraft/textures/entity/illager/vex_charging.png", "iVBORw0KGgoAAAANSUhEUgAAACAAAAAgCAMAAABEpIrGAAAARVBMVEUAAABthJtgeY+sUGpTa4GXIjj////z+Pzp6eng6fHG2eqivNXsmrGUrMOGn7fbepaCl6t5kqp6j6TSXn9thJusUGqXIjiTyIdEAAAABnRSTlMAoKCgoKDyQ8NjAAABCUlEQVR42tWP0W7DIAxFDU2aEmJsbOD/P3W2oqSaOva2h50oV8A9QhjAQSyYmwM3mZnfG8yITUS+CwgXR8lHVhP0rnOW1iRfAuFB2nu/BWR0Aa8tqZIatyDM1je2TgnzoXpQxlLQAv1eRkZkMaFUpTHIo6oWLLUgOJzPKSqpDjP8p1pLfQt4CrWQvp76fKl66x8A+ASGAHhfScmT1AyzTsFfYYKvG3wgrTELe+MyfOAzoClW9z6k9bE3+Jkmon20nngidBmdhc2aCAwdLfuAP2O5mQphXZYYpkJcH8v6CJYTITziEqIpcSYAxAAxrtfBtkFKe4IpVm9bMmHOvvs1M6xLAOnX3gP+FV85ChLOrKhH1QAAAABJRU5ErkJggg=="},
        {"assets/minecraft/textures/entity/conduit/closed_eye.png", "iVBORw0KGgoAAAANSUhEUgAAABAAAAAQCAYAAAAf8/9hAAAAY0lEQVQ4y2NggALFhoX/kTEDKQCkQX7axv+yhy6CMYhNtCHYNMMwUYbwesT/hxmCrhkkR5QBIMwfUYqCYeJEGQDSIJvbi4JBYhwKIcSFA0ghyCCYZhCbaM3IhiBjhlEwCkgAAHDyaoeQ8XUdAAAAAElFTkSuQmCC"},
        {"assets/minecraft/textures/entity/conduit/open_eye.png", "iVBORw0KGgoAAAANSUhEUgAAABAAAAAQCAYAAAAf8/9hAAAAiklEQVQ4y2NQrJzDAMKyhy7+B2HFhoUwzPD//38GggBZs/y0jWCMbAhBANIA09xapfU/VUX+v2xu73/+iFIwJuwCoE0wm2EGAF1FmgEK7cvAmkoDVMEGgDTyesSDMUEDYDaBDABpBmGYZg6FEKIMYAAphBmErBmIGYgyAGYIMgYawkCUAaNgFAABAP+ddXJFs9COAAAAAElFTkSuQmCC"},
        {"assets/minecraft/textures/entity/conduit/wind.png", "iVBORw0KGgoAAAANSUhEUgAAAEAAAALAAgMAAABeKJy8AAAACVBMVEUAAAC/8/+Z5fdLfId1AAAAAXRSTlMAQObYZgAAALBJREFUeNrt2LENwjAURdHnFBkiFaNklNSewiMwQkrkKRE0SEaypXwanu+Z4ekm/gLw71IR5rDrgo19+IqXIFfBU7wEudb6EBzFS5DqyykYipcg1Td+PyzFS5DJh694CdbhOHbBwMUSbKM9rXx5DHRKEHvtJB42BjolGDjUtXIXMRC4gBZ1JM4iPg79XGYePoqCkhoLV5GZ7e0c1FjIx8zuw32Qj5mdX/sAPm4CAMDVE/J6N449XkScAAAAAElFTkSuQmCC"},
        {"assets/minecraft/textures/entity/conduit/wind_vertical.png", "iVBORw0KGgoAAAANSUhEUgAAAEAAAALAAgMAAABeKJy8AAAACVBMVEUAAAC/8/+Z5fdLfId1AAAAAXRSTlMAQObYZgAAALhJREFUeNrt2L0KwjAUhuGvEgI6OZZOjtKr6lh6FbkUx3KuUlxsqSSh2MXj+0wZQqaP8xMBAAAAwIGuAvIGAVnxISCnsyQgEw4zE5xo9L2gxWRmNgtOjCoKO9+Y7IXxw4loKmtV16XlaJQPR5r5gEVkWu40hMOVUWXdvG9XiXQWT2JS0WRJFdES/x5eDburx1Ub/ayVKPjRVLtL0MZNG33SShD8CNXZ9FzNx134U610+cwH8HYS8GOeFaslDk5ghgQAAAAASUVORK5CYII="},
    };

    public static byte[] find(String path) {
        for (String[] e : DATA) {
            if (e[0].equals(path)) {
                try {
                    return android.util.Base64.decode(e[1], android.util.Base64.DEFAULT);
                } catch (Throwable t) {
                    return null;
                }
            }
        }
        return null;
    }

    /** 内置 1.7.10 原版粒子图集。 */
    public static byte[] particles1710() {
        try {
            return android.util.Base64.decode(PARTICLES_1710, android.util.Base64.DEFAULT);
        } catch (Throwable t) {
            return null;
        }
    }

    /**
     * 只改 1.7.10 粒子图集的 (1,2) 格：清空后贴浮标图（缩到格尺寸），其他像素不动。
     * 图集须宽=高且为 16 的倍数；失败返回 null（调用方原样输出）。
     */
    public static byte[] paintBobber(byte[] atlas, byte[] hook) {
        try {
            if (atlas == null || hook == null) return null;
            android.graphics.BitmapFactory.Options opt = new android.graphics.BitmapFactory.Options();
            opt.inScaled = false;
            android.graphics.Bitmap src = android.graphics.BitmapFactory
                    .decodeByteArray(atlas, 0, atlas.length, opt);
            android.graphics.Bitmap bob = android.graphics.BitmapFactory
                    .decodeByteArray(hook, 0, hook.length, opt);
            if (src == null || bob == null) return null;
            int w = src.getWidth();
            if (w != src.getHeight() || w % 16 != 0) return null;
            int cell = w / 16;
            android.graphics.Bitmap canvas = src.copy(android.graphics.Bitmap.Config.ARGB_8888, true);
            if (canvas == null) return null;
            android.graphics.Canvas c = new android.graphics.Canvas(canvas);
            android.graphics.Paint paint = new android.graphics.Paint();
            paint.setFilterBitmap(false);
            android.graphics.Paint clear = new android.graphics.Paint();
            clear.setXfermode(new android.graphics.PorterDuffXfermode(
                    android.graphics.PorterDuff.Mode.CLEAR));
            c.drawRect(cell, cell * 2, cell * 2, cell * 3, clear);
            c.drawBitmap(android.graphics.Bitmap.createScaledBitmap(bob, cell, cell, false),
                    cell, cell * 2, paint);
            java.io.ByteArrayOutputStream bos = new java.io.ByteArrayOutputStream();
            canvas.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, bos);
            return bos.toByteArray();
        } catch (Throwable t) {
            return null;
        }
    }
}
