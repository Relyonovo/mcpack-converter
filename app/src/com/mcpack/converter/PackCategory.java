package com.mcpack.converter;

/** 材质包内容分类（缝合用）。 */
public final class PackCategory {

    public static final int BLOCK = 0;
    public static final int ITEM = 1;
    public static final int ENTITY = 2;
    public static final int GUI = 3;
    public static final int CROSSHAIR = 4;
    public static final int PARTICLE = 5;
    public static final int ENV = 6;
    public static final int FONT = 7;
    public static final int LANG = 8;
    public static final int MODEL = 9;
    public static final int BLOCKSTATE = 10;
    public static final int SOUND = 11;
    public static final int SHADER = 12;
    public static final int OPTIFINE = 13;
    public static final int MISC = 14;

    public static final String[] NAMES = {
            "方块材质", "物品材质", "实体材质", "界面 GUI", "准星", "粒子效果", "环境天空",
            "字体", "语言", "模型", "方块状态", "音效", "着色器", "OptiFine", "其他"
    };

    /** 搜索用的别名，方便用不同叫法找到分类。 */
    public static final String[] ALIASES = {
            "方块 block blocks", "物品 item items", "实体 entity mob 怪物",
            "界面 gui 图标 按钮 背包 物品栏", "准心 十字准星 crosshair",
            "粒子 particle particles 特效", "天空 sky 环境 environment 太阳 月亮",
            "字体 font 彩色字体 文字", "语言 lang 汉化 翻译 语言文件 字体效果", "模型 model", "方块状态 blockstate",
            "音效 sound 声音", "着色器 shader 光影", "optifine 材质扩展", "杂项 misc 其他"
    };

    private PackCategory() { }

    public static int classify(String path) {
        if (path == null || !path.startsWith("assets/")) return MISC;
        int ns = path.indexOf('/', 7);
        if (ns < 0) return MISC;
        // 跳过 assets/<命名空间>/，剩下的是包内相对路径
        String sub = path.substring(ns + 1);

        if (sub.startsWith("textures/block/")) return BLOCK;
        if (sub.startsWith("textures/item/")) return ITEM;
        if (sub.startsWith("textures/entity/") || sub.startsWith("textures/equipment/")
                || sub.startsWith("textures/trims/") || sub.startsWith("textures/misc/")
                || sub.startsWith("textures/effect/") || sub.startsWith("textures/painting/")) {
            return ENTITY;
        }
        if (sub.startsWith("textures/mob_effect/") || sub.startsWith("textures/map/")) return GUI;
        if (sub.startsWith("items/")) return ITEM;
        if (sub.toLowerCase().contains("crosshair")) return CROSSHAIR;
        if (sub.startsWith("textures/gui/") || sub.startsWith("gui/sprites/")) return GUI;
        if (sub.startsWith("textures/particle/") || sub.startsWith("particles/")) return PARTICLE;
        if (sub.startsWith("textures/environment/") || sub.startsWith("textures/colormap/")) return ENV;
        if (sub.startsWith("textures/font/") || sub.startsWith("font/")) return FONT;
        if (sub.startsWith("lang/")) return LANG;
        if (sub.startsWith("models/") || sub.startsWith("textures/models/")) return MODEL;
        if (sub.startsWith("blockstates/")) return BLOCKSTATE;
        if (sub.startsWith("sounds/") || sub.equals("sounds.json")) return SOUND;
        if (sub.startsWith("shaders/") || sub.startsWith("post_effect/")) return SHADER;
        if (sub.startsWith("optifine/")) return OPTIFINE;
        // 兼容 1.12 及以前的旧目录
        if (sub.startsWith("textures/blocks/")) return BLOCK;
        if (sub.startsWith("textures/items/")) return ITEM;
        return MISC;
    }
}
