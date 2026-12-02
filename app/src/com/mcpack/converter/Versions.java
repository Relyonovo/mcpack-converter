package com.mcpack.converter;

/** 由 Fast-Pack assets/versions.json 自动生成，请勿手改。 */
public final class Versions {
    private Versions() { }

    public static final String[] IDS = {
        "1.7.10", "1.8", "1.8.1", "1.8.2", "1.8.3", "1.8.4",
        "1.8.5", "1.8.6", "1.8.7", "1.8.8", "1.8.9", "1.9",
        "1.9.1", "1.9.2", "1.9.3", "1.9.4", "1.10", "1.10.1",
        "1.10.2", "1.11", "1.11.1", "1.11.2", "1.12", "1.12.1",
        "1.12.2", "1.13", "1.13.1", "1.13.2", "1.14", "1.14.1",
        "1.14.2", "1.14.3", "1.14.4", "1.15", "1.15.1", "1.15.2",
        "1.16", "1.16.1", "1.16.2", "1.16.3", "1.16.4", "1.16.5",
        "1.17", "1.17.1", "1.18", "1.18.1", "1.18.2", "1.19",
        "1.19.1", "1.19.2", "1.19.3", "1.19.4", "1.20", "1.20.1",
        "1.20.2", "1.20.3", "1.20.4", "1.20.5", "1.20.6", "1.21",
        "1.21.1", "1.21.2", "1.21.3", "1.21.4", "1.21.5", "1.21.6",
        "1.21.7", "1.21.8", "1.21.9", "1.21.10", "1.21.11", "26.1",
        "26.1.1", "26.1.2", "26.2", "26.3", "26.4-snapshot-1", "26.4-snapshot-2",
        "26.4-snapshot-3", "26.4",
    };

    public static final int[] MAJOR = {
        1, 1, 1, 1, 1, 1,
        1, 1, 1, 1, 1, 2,
        2, 2, 2, 2, 2, 2,
        2, 3, 3, 3, 3, 3,
        3, 4, 4, 4, 4, 4,
        4, 4, 4, 5, 5, 5,
        5, 5, 6, 6, 6, 6,
        7, 7, 8, 8, 8, 9,
        9, 9, 12, 13, 15, 15,
        18, 22, 22, 32, 32, 34,
        34, 42, 42, 46, 55, 63,
        64, 64, 69, 69, 75, 84,
        84, 84, 88, 97, 98, 99,
        100, 100,
    };

    public static final int[] MINOR = {
        0, 0, 0, 0, 0, 0,
        0, 0, 0, 0, 0, 0,
        0, 0, 0, 0, 0, 0,
        0, 0, 0, 0, 0, 0,
        0, 0, 0, 0, 0, 0,
        0, 0, 0, 0, 0, 0,
        0, 0, 0, 0, 0, 0,
        0, 0, 0, 0, 0, 0,
        0, 0, 0, 0, 0, 0,
        0, 0, 0, 0, 0, 0,
        0, 0, 0, 0, 0, 0,
        0, 0, 0, 0, 0, 0,
        0, 0, 0, 1, 0, 0,
        0, 0,
    };

    public static String formatText(int i) {
        return formatText(MAJOR[i], MINOR[i]);
    }

    public static String formatText(int major, int minor) {
        return minor == 0 ? String.valueOf(major) : major + "." + minor;
    }

    /** 找出与该格式号匹配的最新版本名。 */
    public static String describe(int major, int minor) {
        for (int i = IDS.length - 1; i >= 0; i--) {
            if (MAJOR[i] == major && MINOR[i] == minor) return IDS[i];
        }
        return "格式 " + formatText(major, minor);
    }

    /** 找出与该格式号匹配的最新版本下标，找不到返回 -1。 */
    public static int findIndex(int major, int minor) {
        for (int i = IDS.length - 1; i >= 0; i--) {
            if (MAJOR[i] == major && MINOR[i] == minor) return i;
        }
        return -1;
    }
}
