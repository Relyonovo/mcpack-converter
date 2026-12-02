package com.mcpack.converter;

/** 1.21.1 原版纹理（旧版布局不兼容时替换用）。 */
public final class MiscTextures {
    private MiscTextures() { }

    /** 资源路径 -> base64 PNG */
    public static final String[][] DATA = {
        {"assets/minecraft/textures/entity/bat.png", "iVBORw0KGgoAAAANSUhEUgAAACAAAAAgBAMAAACBVGfHAAAAJ1BMVEUAAAD///+CX39mSWRfUEZaP1hDNy8xKCInIh8mIR8eGxkbFxUAAACOD9xhAAAAAXRSTlMAQObYZgAAAORJREFUeNrdkDFOw0AQRb8ExIAvwE3SpuMKEaJIhbVyYwnksUUDBaxDReVktU0aJETlytFqOk6WvxsluUPe1zSvehpAVRG5BGaItH4v7heTFxBbiF2hqCd9b8yCopPmU+CD6Z0zPYWu/FYQvBmdK5NwPrQUpZajjlEEVY98qPLX7ZCBWOscIlWGRN2uk5jFFCJPtYjUBSOYQvH+/3hnm+AZwRSKdWOXy84HRjAFB1QZYcaTGHJGMAUnGMEUEBHEZSmFdz2V6tnK8S24mHfVx7TDt7tB4urh9+1n/oUjtxvub4NzZAc7+1zhJy3o3AAAAABJRU5ErkJggg=="},
        {"assets/minecraft/textures/gui/container/villager.png", "iVBORw0KGgoAAAANSUhEUgAAAgAAAAEABAMAAAA3vtNUAAAAFVBMVEUAAAD////GxsaLi4tVVVU3NzcAAADfJpm/AAAAAXRSTlMAQObYZgAAAaZJREFUeNrt20Fqg0AYgNFZZe+E9gAxOUBnyA1CL1DcWyi5/xGahQTdFAvCTJz3gTCzfWjUPxjCvY7GUKhDV0fvoVDfXR3FsRjAqYrOn6UAIgAAAAAAAAAAAAAAAAA0CTD8s7Q3gK+8vuvjiAAAAAAAAAAAAAAAAAAAAACA1V2GWalFgDwrAtgFwPLUTotNQwB5Ki42AJ6l1gFy8wCpdYDcPEBqHSA3CpCfpdYBsjPAb4C7gOcAT4LeBbwN7hKg76biYmMkBgAAAADz+m5W9NcYAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAOAlAC7D1HWjRXo1gDz1ttEiAgAAAAAAAAAAAAAAAAAAAABqB+i7qeNGi2gi5BIAAAAAAAAAAAAAAAAAAAAAAJgImQi5BAAAAAAAAAAAAAAAAAAAAAAAJkI+mwMAAICpsNsgAAAAAAAAAAAAAAAAAAAAAGADgI9ufcfHsbup8KmGAABoHeBWCuBwvlVRMYDwUwnAGAp1uNdRkCRJkiRJkiRJkiRJkiRJkiRJkiRJkiRJkiRJkiRJkiRJkv7qFzywpVv7gu+nAAAAAElFTkSuQmCC"},
        {"assets/minecraft/textures/entity/illager/vex.png", "iVBORw0KGgoAAAANSUhEUgAAACAAAAAgBAMAAACBVGfHAAAAMFBMVEUAAABthJtgeY9Ta4H////z+Pzg6fHG2eqivNWUrMOGn7eCl6t5kqp6j6RthJtgcoMKluMvAAAABHRSTlMAoKCgEjok+wAAAPlJREFUeNq1yL1Kw1AAhuE3hxYrRYm5gmivQL0Hwa1LnAtCFpdOjuKY4KBjfnYhIUPWEnIBhgxZRSjHC8hp3KWxkg5ndfD5pu8FDqNAKQkwKXIE9Fuj3zCQjECYDCaPs4tOQP9pDME4B1MAbIwTgJEwv2yixPcCPw2igGkcljlZ3YfP33WSJTB9yhG25HaJPLUBtkCdvl5fpVlVVRy3ntdQZW+eX6e77UIcNqAke0eq+JCgGvam4apoUGqtHtC067K9Q1O+l2WMJl9RvPAnl7+0L5Ao9NBB16GxZpZloTGFeWYC47l7DzrXcUF3sHTQjW9YoHMW4zn/5QeNK1xt8XQSVQAAAABJRU5ErkJggg=="},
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
}