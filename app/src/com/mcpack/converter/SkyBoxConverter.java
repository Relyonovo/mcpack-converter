package com.mcpack.converter;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.util.ArrayList;
import java.util.List;

/**
 * 天空格式互转：OptiFine 六面天空盒 <-> FabricSkyBoxes / Nuit。
 *
 * OptiFine： assets/minecraft/optifine/sky/worldN/skybox/{north,south,east,west,up,down}.png
 * FSB     ： assets/minecraft/fabricskyboxes/sky/*.json（textures 里 6 个引用）
 * Nuit    ： assets/nuit/sky/*.json（texture 指向一张 3:2 图集）
 */
public final class SkyBoxConverter {

    public static final int KEEP = 0;
    public static final int OPTIFINE = 1;
    public static final int FSB = 2;
    public static final int NUIT = 3;

    public static final String[] NAMES = {"保留原样", "OptiFine", "FabricSkyBoxes", "Nuit"};
    public static final String[] FACES = {"north", "south", "east", "west", "up", "down"};

    public static final class Box {
        public String world = "world0";
        public String dir = "skybox";
        /** 6 个面的资源包内路径，顺序同 FACES。 */
        public final String[] faces = new String[6];
        public String name = "skybox";
        public boolean alwaysOn = true;
        public String blend = "alpha";

        public boolean hasAllFaces() {
            for (String f : faces) if (f == null) return false;
            return true;
        }
    }

    private SkyBoxConverter() { }

    public static boolean isSkyPath(String path) {
        return path.startsWith("assets/minecraft/optifine/sky/")
                || path.startsWith("assets/minecraft/fabricskyboxes/")
                || path.startsWith("assets/nuit/")
                || path.contains("/nuit/sky/");
    }

    // ---------------------------------------------------------------- 检测

    /** 从包内路径列表里找 OptiFine 天空盒。找不到返回 null。 */
    public static Box detectOptiFine(List<String> paths) {
        java.util.Map<String, Box> boxes = new java.util.LinkedHashMap<String, Box>();
        for (String p : paths) {
            String[] m = optifineParts(p);
            if (m == null) continue;
            String key = m[0] + "/" + m[1];
            Box b = boxes.get(key);
            if (b == null) {
                b = new Box();
                b.world = m[0];
                b.dir = m[1];
                b.name = "skybox_" + m[0];
                boxes.put(key, b);
            }
            int face = faceIndex(m[2]);
            if (face >= 0) b.faces[face] = p;
        }
        for (Box b : boxes.values()) {
            if (b.hasAllFaces()) return b;
        }
        return null;
    }

    /** 解析 optifine/sky/worldN/dir/file.png，返回 {world, dir, stem}。 */
    static String[] optifineParts(String path) {
        int i = path.indexOf("/optifine/sky/");
        if (i < 0) return null;
        String rest = path.substring(i + "/optifine/sky/".length());
        String[] parts = rest.split("/");
        if (parts.length != 3) return null;
        int dot = parts[2].lastIndexOf('.');
        if (dot < 0) return null;
        return new String[]{parts[0], parts[1], parts[2].substring(0, dot)};
    }

    private static int faceIndex(String stem) {
        String s = stem.toLowerCase();
        for (int i = 0; i < FACES.length; i++) {
            if (FACES[i].equals(s)) return i;
        }
        return -1;
    }

    // ---------------------------------------------------------------- 生成

    /** 生成 FSB 的 JSON（引用 6 张图，不搬图）。 */
    public static String buildFabricJson(Box box) {
        try {
            JSONObject root = new JSONObject();
            root.put("schemaVersion", 2);
            root.put("type", "square-textured");
            JSONObject tex = new JSONObject();
            for (int i = 0; i < FACES.length; i++) {
                tex.put(FACES[i], toId(box.faces[i]));
            }
            root.put("textures", tex);
            JSONObject blend = new JSONObject();
            blend.put("type", box.blend);
            root.put("blend", blend);
            JSONObject fade = new JSONObject();
            fade.put("alwaysOn", box.alwaysOn);
            root.put("fade", fade);
            JSONObject cond = new JSONObject();
            JSONArray worlds = new JSONArray();
            worlds.put(worldId(box.world));
            cond.put("worlds", worlds);
            root.put("conditions", cond);
            return root.toString(2);
        } catch (Exception e) {
            return "{}";
        }
    }

    /** Nuit 3:2 图集的六面排布（0=bottom 1=top 2=south / 3=west 4=north 5=east）。 */
    private static final int[] ATLAS_LAYOUT = {4, 3, 5, 2, 1, 0};
    // 上面数组含义：3x2 图集从左到右、从上到下依次是 north,west,east,south,top,bottom

    /** 生成 Nuit 的 JSON（texture 指向拼好的 3:2 图集）。 */
    public static String buildNuitJson(Box box, String atlasId) {
        try {
            JSONObject root = new JSONObject();
            root.put("schemaVersion", 1);
            root.put("type", "square-textured");
            root.put("texture", atlasId);
            JSONObject props = new JSONObject();
            props.put("layer", 1);
            props.put("blend", "add".equals(box.blend) ? "add" : "normal");
            JSONObject cond = new JSONObject();
            JSONObject dims = new JSONObject();
            JSONArray entries = new JSONArray();
            entries.put(worldId(box.world));
            dims.put("entries", entries);
            cond.put("dimensions", dims);
            root.put("conditions", cond);
            root.put("properties", props);
            return root.toString(2);
        } catch (Exception e) {
            return "{}";
        }
    }

    /** 把 6 张图拼成 3:2 图集（3 列 2 行）。失败返回 null。 */
    public static byte[] buildAtlas(byte[][] facePngs) {
        try {
            Bitmap[] bmps = new Bitmap[6];
            int w = 0;
            int h = 0;
            for (int i = 0; i < 6; i++) {
                if (facePngs[i] == null) return null;
                bmps[i] = BitmapFactory.decodeByteArray(facePngs[i], 0, facePngs[i].length);
                if (bmps[i] == null) return null;
                w = Math.max(w, bmps[i].getWidth());
                h = Math.max(h, bmps[i].getHeight());
            }
            Bitmap out = Bitmap.createBitmap(w * 3, h * 2, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(out);
            // 布局：上排 [north][west][east]  下排 [south][top][bottom]
            int[][] pos = {{0, 0}, {1, 0}, {2, 0}, {0, 1}, {1, 1}, {2, 1}};
            for (int i = 0; i < 6; i++) {
                c.drawBitmap(bmps[i], pos[i][0] * w, pos[i][1] * h, null);
            }
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            out.compress(Bitmap.CompressFormat.PNG, 100, bos);
            for (Bitmap b : bmps) b.recycle();
            out.recycle();
            return bos.toByteArray();
        } catch (Throwable t) {
            return null;
        }
    }

    /** 把 3:2 图集切成 6 张，返回顺序同 FACES。失败返回 null。 */
    public static byte[][] splitAtlas(byte[] png) {
        try {
            Bitmap bmp = BitmapFactory.decodeByteArray(png, 0, png.length);
            if (bmp == null) return null;
            int w = bmp.getWidth() / 3;
            int h = bmp.getHeight() / 2;
            if (w <= 0 || h <= 0) return null;
            int[][] pos = {{0, 0}, {1, 0}, {2, 0}, {0, 1}, {1, 1}, {2, 1}};
            byte[][] out = new byte[6][];
            for (int i = 0; i < 6; i++) {
                Bitmap tile = Bitmap.createBitmap(bmp, pos[i][0] * w, pos[i][1] * h, w, h);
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

    // ---------------------------------------------------------------- 解析（反向）

    /** 解析 FSB JSON，得到 6 面引用。失败返回 null。 */
    public static Box parseFabric(String json) {
        try {
            JSONObject root = new JSONObject(json);
            if (!"square-textured".equals(root.optString("type"))) return null;
            JSONObject tex = root.optJSONObject("textures");
            if (tex == null) return null;
            Box b = new Box();
            b.name = "skybox";
            for (int i = 0; i < FACES.length; i++) {
                String v = tex.optString(FACES[i], "");
                if (v.isEmpty()) return null;
                b.faces[i] = fromId(v);
            }
            return b;
        } catch (Exception e) {
            return null;
        }
    }

    /** 解析 Nuit JSON 里的图集路径。失败返回 null。 */
    public static String parseNuitAtlas(String json) {
        try {
            JSONObject root = new JSONObject(json);
            if (!"square-textured".equals(root.optString("type"))) return null;
            String t = root.optString("texture", "");
            if (t.isEmpty()) return null;
            return fromId(t);
        } catch (Exception e) {
            return null;
        }
    }

    /** minecraft:optifine/sky/x.png -> assets/minecraft/optifine/sky/x.png */
    public static String fromId(String id) {
        int c = id.indexOf(':');
        if (c < 0) return "assets/minecraft/" + id;
        return "assets/" + id.substring(0, c) + "/" + id.substring(c + 1);
    }

    // ---------------------------------------------------------------- 工具

    public static String toId(String path) {
        // assets/minecraft/textures/xyz → minecraft:textures/xyz
        if (path.startsWith("assets/")) {
            int i = path.indexOf('/', 7);
            if (i > 0) return path.substring(7, i) + ":" + path.substring(i + 1);
        }
        return path;
    }

    public static String worldId(String world) {
        String w = world.toLowerCase().replace("world", "");
        if (w.isEmpty()) return "minecraft:overworld";
        if (w.equals("1")) return "minecraft:the_end";
        if (w.equals("-1")) return "minecraft:the_nether";
        return "minecraft:overworld";
    }
}
