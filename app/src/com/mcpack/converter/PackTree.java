package com.mcpack.converter;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/** 把包内文件组织成「分类 → 子类/物品 → 文件」的树。 */
public final class PackTree {

    public static final class Node {
        public String name;
        public String zhName;
        public String alias;
        public int level;
        public boolean expanded;
        public String filePath; // 非空表示这是一个文件叶
        public final List<String> files = new ArrayList<String>();
        public final List<Node> children = new ArrayList<Node>();

        public Node(String name, int level) {
            this.name = name;
            this.level = level;
        }
    }

    private PackTree() { }

    public static List<Node> build(List<String> paths) {
        List<Node> roots = new ArrayList<Node>();
        Map<Integer, List<String>> byCat = new TreeMap<Integer, List<String>>();
        for (String p : paths) {
            int c = PackCategory.classify(p);
            List<String> list = byCat.get(c);
            if (list == null) {
                list = new ArrayList<String>();
                byCat.put(c, list);
            }
            list.add(p);
        }
        java.util.List<String> legacyIcons = new ArrayList<String>();
        for (String p : paths) {
            if (p.endsWith("/textures/gui/icons.png")) legacyIcons.add(p);
        }
        for (int cat = 0; cat < PackCategory.NAMES.length; cat++) {
            List<String> list = byCat.get(cat);
            if (cat == PackCategory.CROSSHAIR && list == null && !legacyIcons.isEmpty()) {
                list = new ArrayList<String>();
            }
            Node root = new Node(PackCategory.NAMES[cat], 0);
            if (cat < PackCategory.ALIASES.length) root.alias = PackCategory.ALIASES[cat];
            if (list == null) {
                roots.add(root);
                continue;
            }
            root.files.addAll(list);

            Map<String, List<String>> groups = new LinkedHashMap<String, List<String>>();
            for (String p : list) {
                String g = groupName(cat, p);
                List<String> gl = groups.get(g);
                if (gl == null) {
                    gl = new ArrayList<String>();
                    groups.put(g, gl);
                }
                gl.add(p);
            }
            for (Map.Entry<String, List<String>> ge : groups.entrySet()) {
                Node gn = new Node(ge.getKey(), 1);
                gn.zhName = NameZh.of(ge.getKey());
                gn.files.addAll(ge.getValue());
                if (ge.getValue().size() > 1) {
                    java.util.Set<String> names = new java.util.HashSet<String>();
                    boolean dup = false;
                    for (String f : ge.getValue()) {
                        if (!names.add(fileName(f))) dup = true;
                    }
                    for (String f : ge.getValue()) {
                        String label = dup ? parentName(f) + "/" + fileName(f) : fileName(f);
                        Node leaf = new Node(label, 2);
                        leaf.filePath = f;
                        leaf.files.add(f);
                        gn.children.add(leaf);
                    }
                }
                root.children.add(gn);
            }
            if (cat == PackCategory.CROSSHAIR) {
                for (String f : legacyIcons) {
                    Node gn = new Node("旧版图集(含准星)", 1);
                    gn.files.add(f);
                    gn.filePath = f;
                    root.children.add(gn);
                    root.files.add(f);
                }
            }
            roots.add(root);
        }
        return roots;
    }

    private static String parentName(String p) {
        int i = p.lastIndexOf('/');
        if (i <= 0) return "";
        String dir = p.substring(0, i);
        int j = dir.lastIndexOf('/');
        return j < 0 ? dir : dir.substring(j + 1);
    }

    private static String fileName(String p) {
        int i = p.lastIndexOf('/');
        return i < 0 ? p : p.substring(i + 1);
    }

    private static String stem(String p) {
        String n = fileName(p);
        if (n.endsWith(".mcmeta")) n = n.substring(0, n.length() - 7);
        int dot = n.lastIndexOf('.');
        return dot < 0 ? n : n.substring(0, dot);
    }

    private static String groupName(int cat, String path) {
        String s = stem(path);
        switch (cat) {
            case PackCategory.BLOCK:
            case PackCategory.ITEM: {
                // grass_block_top / grass_block_side → grass_block
                return s.replaceAll("_(top|bottom|side|front|back|inner|outer|end|open|closed|off|on|lit|powered|"
                        + "stage\\d+|overlay|base|cracked|carried|animated)$", "");
            }
            case PackCategory.ENTITY: {
                // entity/zombie/zombie.png → zombie；entity/cow/cow.png → cow
                int i = path.lastIndexOf('/');
                String dir = i < 0 ? "" : path.substring(0, i);
                int j = dir.lastIndexOf('/');
                String parent = j < 0 ? dir : dir.substring(j + 1);
                if (parent.equals("entity") || parent.isEmpty()) return s;
                return parent;
            }
            case PackCategory.PARTICLE:
                return s;
            case PackCategory.CROSSHAIR:
                return s;
            case PackCategory.GUI:
                return guiGroup(path.toLowerCase());
            case PackCategory.ENV: {
                String p = path.toLowerCase();
                if (p.contains("sun")) return "太阳";
                if (p.contains("moon")) return "月亮";
                if (p.contains("cloud")) return "云";
                if (p.contains("star")) return "星星";
                if (p.contains("rain") || p.contains("snow")) return "天气";
                if (p.contains("end_sky") || p.contains("end_portal")) return "末地天空";
                if (p.contains("colormap")) return "植被颜色";
                return s;
            }
            case PackCategory.FONT:
                return s;
            case PackCategory.LANG: {
                String low = s.toLowerCase();
                if (low.equals("zh_cn")) return "简体中文";
                if (low.equals("zh_tw")) return "繁体中文";
                if (low.equals("en_us")) return "英文(US)";
                if (low.equals("en_gb")) return "英文(UK)";
                if (low.equals("ja_jp")) return "日文";
                if (low.equals("ko_kr")) return "韩文";
                if (low.equals("ru_ru")) return "俄文";
                if (low.equals("de_de")) return "德文";
                if (low.equals("fr_fr")) return "法文";
                if (low.equals("es_es")) return "西班牙文";
                return s;
            }
            case PackCategory.SOUND:
                return s;
            case PackCategory.SHADER:
                return s;
            case PackCategory.OPTIFINE: {
                int i = path.lastIndexOf('/');
                String dir = i < 0 ? "" : path.substring(0, i);
                int j = dir.lastIndexOf('/');
                return j < 0 ? "OptiFine" : dir.substring(j + 1);
            }
            case PackCategory.MODEL:
            case PackCategory.BLOCKSTATE:
                return s;
            default:
                return fileName(path);
        }
    }

    private static String guiGroup(String p) {
        if (p.endsWith("/gui/icons.png")) return "旧版图集(含准星)";
        if (p.contains("crosshair")) return "准星";
        if (p.contains("hotbar")) return "快捷栏";
        if (p.contains("container/inventory") || p.contains("container/creative_inventory")) return "背包界面";
        if (p.contains("container/") && (p.contains("generic") || p.contains("chest")
                || p.contains("furnace") || p.contains("crafting") || p.contains("anvil")
                || p.contains("enchanting") || p.contains("brewing") || p.contains("beacon"))) {
            return "容器界面";
        }
        if (p.contains("container")) return "容器界面";
        if (p.contains("widget") || p.contains("button") || p.contains("slider") || p.contains("toggle")) {
            return "按钮控件";
        }
        if (p.contains("icons") || p.contains("icon.png") || p.contains("heart") || p.contains("hunger")
                || p.contains("armor") || p.contains("experience") || p.contains("bubble")
                || p.contains("food")) {
            return "状态图标";
        }
        if (p.contains("title") || p.contains("menu") || p.contains("background")
                || p.contains("panorama") || p.contains("splash")) {
            return "菜单背景";
        }
        if (p.contains("boss") || p.contains("bar")) return "血条/进度条";
        if (p.contains("advancement") || p.contains("toast") || p.contains("recipe")) return "提示/成就";
        if (p.contains("map") || p.contains("spectator") || p.contains("effect")) return "地图/旁观/效果";
        return "其他界面";
    }
}
