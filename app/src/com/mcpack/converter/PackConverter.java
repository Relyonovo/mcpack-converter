package com.mcpack.converter;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.Deflater;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

/**
 * 材质包跨版本转换核心。
 *
 * 支持范围（第一版）：
 *  - 重写 pack.mcmeta 的 pack_format（含主次格式号）
 *  - 1.12 及更早 <-> 1.13+ 的纹理目录 / 文件名迁移
 *  - 模型、方块状态 JSON 里的纹理引用同步改名
 */
public final class PackConverter {

    public interface Progress {
        void onProgress(int pct, String label);
    }

    public static final class Stats {
        public int total;
        public int movedDirs;
        public int renamedFiles;
        public int jsonFixed;
        public int skyLayers;
        public int guiSprites;
        public int entityUV;
        public int skipped;
        public String metaInfo = "";

        public String summary() {
            StringBuilder sb = new StringBuilder();
            sb.append("条目 ").append(total);
            if (movedDirs > 0) sb.append("  ·  路径迁移 ").append(movedDirs);
            if (renamedFiles > 0) sb.append("  ·  文件改名 ").append(renamedFiles);
            if (jsonFixed > 0) sb.append("  ·  JSON 引用修正 ").append(jsonFixed);
            if (skyLayers > 0) sb.append("  ·  天空层 ").append(skyLayers);
            if (guiSprites > 0) sb.append("  ·  GUI 精灵 ").append(guiSprites);
            if (entityUV > 0) sb.append("  ·  实体 UV ").append(entityUV);
            if (skipped > 0) sb.append("  ·  跳过 ").append(skipped);
            return sb.append('\n').append(metaInfo).toString();
        }
    }

    private PackConverter() { }

    // ------------------------------------------------------------ 读取

    /** 读取 pack.mcmeta 的格式号，返回主号，次号写入 outMinor[0]。读不到返回 -1。 */
    public static int readPackFormat(InputStream in, int[] outMinor) throws Exception {
        ZipInputStream zin = new ZipInputStream(new BufferedInputStream(in));
        ZipEntry e;
        try {
            while ((e = zin.getNextEntry()) != null) {
                String en = e.getName();
                if (!en.equals("pack.mcmeta") && !en.endsWith("/pack.mcmeta")) continue;
                ByteArrayOutputStream bos = new ByteArrayOutputStream();
                byte[] buf = new byte[8192];
                int n;
                while ((n = zin.read(buf)) > 0) bos.write(buf, 0, n);
                return parseFormat(new String(bos.toByteArray(), "UTF-8"), outMinor);
            }
        } finally {
            try { zin.close(); } catch (Exception ignored) { }
        }
        return -1;
    }

    private static int parseFormat(String text, int[] outMinor) {
        try {
            JSONObject root = new JSONObject(stripBom(text));
            JSONObject pack = root.optJSONObject("pack");
            if (pack == null) return -1;
            Object f = pack.opt("pack_format");
            if (f == null) f = pack.opt("max_format");
            if (f == null) f = pack.opt("min_format");
            if (f == null) return -1;
            return splitFormat(f, outMinor);
        } catch (Exception e) {
            return -1;
        }
    }

    static int splitFormat(Object f, int[] outMinor) {
        try {
            if (f instanceof Number) {
                outMinor[0] = 0;
                return ((Number) f).intValue();
            }
            if (f instanceof JSONArray) {
                JSONArray a = (JSONArray) f;
                outMinor[0] = a.length() > 1 ? a.getInt(1) : 0;
                return a.getInt(0);
            }
            String s = String.valueOf(f).trim();
            int dot = s.indexOf('.');
            if (dot >= 0) {
                outMinor[0] = Integer.parseInt(s.substring(dot + 1));
                return Integer.parseInt(s.substring(0, dot));
            }
            outMinor[0] = 0;
            return Integer.parseInt(s);
        } catch (Exception e) {
            return -1;
        }
    }

    private static String stripBom(String s) {
        return s.startsWith("\uFEFF") ? s.substring(1) : s;
    }

    // ------------------------------------------------------------ 转换

    public static Stats convert(File in, File out,
                                int srcMajor, int srcMinor,
                                int dstMajor, int dstMinor,
                                Progress progress) throws Exception {
        return convert(in, out, srcMajor, srcMinor, dstMajor, dstMinor,
                SkyBoxConverter.KEEP, progress);
    }

    public static Stats convert(File in, File out,
                                int srcMajor, int srcMinor,
                                int dstMajor, int dstMinor,
                                int skyTarget, Progress progress) throws Exception {
        Stats st = new Stats();
        boolean modernize = srcMajor < 4 && dstMajor >= 4;
        boolean legacy = srcMajor >= 4 && dstMajor < 4;

        ZipFile zf = new ZipFile(in);
        List<ZipEntry> entries = new ArrayList<ZipEntry>();
        long totalBytes = 0;
        for (Enumeration<? extends ZipEntry> en = zf.entries(); en.hasMoreElements(); ) {
            ZipEntry ze = en.nextElement();
            if (ze.isDirectory()) continue;
            String n = ze.getName();
            String lower = n.toLowerCase();
            if (n.startsWith("__MACOSX/") || n.startsWith(".")
                    || lower.endsWith("thumbs.db") || lower.endsWith("desktop.ini")) continue;
            entries.add(ze);
            totalBytes += Math.max(ze.getSize(), 1);
        }

        boolean sawMeta = false;
        // 先算外层目录前缀（有些包解压后多套一层）
        String prefix = "";
        for (ZipEntry ze : entries) {
            String n = ze.getName();
            if (n.endsWith("pack.mcmeta") && !n.equals("pack.mcmeta")) {
                String pfx = n.substring(0, n.length() - "pack.mcmeta".length());
                if (pfx.endsWith("/") && pfx.indexOf('/', 0) == pfx.length() - 1) {
                    prefix = pfx;
                }
                break;
            }
        }

        // 预计算改名冲突：多个源文件映射到同一个目标名时，优先保留本来就叫这个名字的
        java.util.Map<String, String> renameWinner = new java.util.HashMap<String, String>();
        {
            Stats tmp = new Stats();
            for (ZipEntry ze : entries) {
                String n = ze.getName();
                if (!prefix.isEmpty() && n.startsWith(prefix)) n = n.substring(prefix.length());
                if (n.startsWith("__MACOSX/")) continue;
                String lower = n.toLowerCase();
                if (lower.endsWith("thumbs.db") || lower.endsWith("desktop.ini")) continue;
                if (n.endsWith("pack.mcmeta")) continue;
                String mapped = mapPath(n, (dstMajor >= 4 && srcMajor < 4), (dstMajor < 4 && srcMajor >= 4), tmp);
                String cur = renameWinner.get(mapped);
                if (cur == null || (!cur.equals(mapped) && n.equals(mapped))) {
                    renameWinner.put(mapped, n);
                }
            }
        }

        // 天空格式转换：先看包里有什么（名字已剥前缀）
        java.util.List<String> allNames = new java.util.ArrayList<String>();
        for (ZipEntry ze : entries) {
            String n = ze.getName();
            if (!prefix.isEmpty() && n.startsWith(prefix)) n = n.substring(prefix.length());
            allNames.add(n);
        }
        SkyBoxConverter.Box skySource = null;
        boolean skyConvert = false;
        if (skyTarget != SkyBoxConverter.KEEP) {
            skySource = SkyBoxConverter.detectOptiFine(allNames);
            if (skySource != null) {
                boolean alreadyTarget = skyTarget == SkyBoxConverter.OPTIFINE;
                if (skyTarget == SkyBoxConverter.FSB) {
                    for (String n : allNames) {
                        if (n.startsWith("assets/minecraft/fabricskyboxes/sky/") && n.endsWith(".json")) {
                            alreadyTarget = true;
                            break;
                        }
                    }
                }
                skyConvert = !alreadyTarget;
            }
        }

        ZipOutputStream zos = new ZipOutputStream(
                new BufferedOutputStream(new FileOutputStream(out), 1 << 16));
        zos.setLevel(Deflater.BEST_COMPRESSION);
        byte[] buf = new byte[1 << 16];
        long done = 0;
        int lastPct = -1;
        boolean skyModern = dstMajor >= 69;
        boolean splitGui = dstMajor >= 18 && srcMajor < 18;
        boolean mergeGui = srcMajor >= 18 && dstMajor < 18;
        // 1.7.10/1.8 的附魔闪光只认 textures/misc/enchanted_item_glint.png；
        // 1.16+ 拆成 enchanted_glint_item/entity/armor，源包没有旧名时补一份。
        boolean legacyGlint = dstMajor <= 1 && srcMajor >= 4;
        boolean srcHasGlintOld = false;
        if (legacyGlint) {
            for (ZipEntry ze : entries) {
                String n = ze.getName();
                if (!prefix.isEmpty() && n.startsWith(prefix)) n = n.substring(prefix.length());
                if (n.equals("assets/minecraft/textures/misc/enchanted_item_glint.png")) {
                    srcHasGlintOld = true;
                    break;
                }
            }
        }
        boolean glintOldWritten = false;
        boolean glintOldMetaWritten = false;
        // 1.7.10/1.8 浮标：RenderFish 读 particles.png 的 (1,2) 格，entity/fishing_hook 只当素材
        boolean legacyBobber = dstMajor <= 1 && srcMajor >= 4;
        byte[] bobberHook = null;
        byte[] bobberAtlas = null;
        // 旧版马纹理（128x128）在 1.13+ 不兼容，直接换原版 64x64
        boolean replaceHorse = srcMajor < 4 && dstMajor >= 4;
        // 各纹理的真实变化边界（用官方 jar 对比得出）：
        //   vex 1.16 起变 32x32；villager 1.20.2 起变 512x256；bat 1.21 起变 32x32
        // 1.19.2（格式 9）的 vex 还是 64x64，1.19.4（格式 13）才是 32x32
        boolean replaceVex = srcMajor < 13 && dstMajor >= 13;
        boolean replaceVillager = srcMajor < 18 && dstMajor >= 18;
        boolean replaceBat = srcMajor < 34 && dstMajor >= 34;
        boolean replaceVexCharging = srcMajor < 13 && dstMajor >= 13;
        boolean replaceConduit = srcMajor < 7 && dstMajor >= 7;
        // 箱子 UV 重排已停用：实测 1.8.9 与 1.13.2 的官方箱子纹理完全相同，不需要重排，
        // 套用映射表反而会把正确纹理搞乱。保留代码，等有确切的旧版数据再启用。
        boolean remapEntity = false;
        java.util.Map<String, byte[]> guiTiles = mergeGui
                ? new java.util.HashMap<String, byte[]>() : null;
        byte[][] moonTiles = new byte[8][];
        String[] moonPaths = new String[8];
        String moonBase = null;

        try {
            for (ZipEntry ze : entries) {
                String name = ze.getName();
                if (!prefix.isEmpty() && name.startsWith(prefix)) {
                    name = name.substring(prefix.length());
                }
                // 天空：月相图集拆成 8 张（1.21.9+）
                if (skyModern && SkyConverter.isMoonAtlas(name)) {
                    byte[] atlas = readAll(zf.getInputStream(ze), buf);
                    byte[][] tiles = SkyConverter.splitAtlas(atlas);
                    String dir = name.substring(0, name.lastIndexOf('/') + 1) + "celestial/moon/";
                    if (tiles != null) {
                        for (int i = 0; i < 8; i++) {
                            zos.putNextEntry(new ZipEntry(dir + SkyConverter.MOON_NAMES[i] + ".png"));
                            zos.write(tiles[i]);
                            zos.closeEntry();
                        }
                        st.skyLayers++;
                    } else {
                        zos.putNextEntry(new ZipEntry(name));
                        zos.write(atlas);
                        zos.closeEntry();
                    }
                    st.total++;
                    continue;
                }
                // 天空：8 张月相收集，最后拼回图集（<1.21.9）
                if (!skyModern) {
                    int mi = SkyConverter.moonTileIndex(name);
                    if (mi >= 0) {
                        moonTiles[mi] = readAll(zf.getInputStream(ze), buf);
                        moonPaths[mi] = name;
                        if (moonBase == null) {
                            moonBase = name.substring(0, name.indexOf("/celestial/moon/"));
                        }
                        st.total++;
                        continue;
                    }
                }
                if (splitGui && name.startsWith("assets/minecraft/textures/")) {
                    String rel = name.substring("assets/minecraft/textures/".length());
                    if (GuiSpriteConverter.hasAtlas(rel)) {
                        byte[] atlas = readAll(zf.getInputStream(ze), buf);
                        java.util.Map<String, byte[]> tiles = GuiSpriteConverter.split(rel, atlas);
                        if (tiles != null) {
                            for (java.util.Map.Entry<String, byte[]> te : tiles.entrySet()) {
                                zos.putNextEntry(new ZipEntry("assets/minecraft/" + te.getKey()));
                                zos.write(te.getValue());
                                zos.closeEntry();
                            }
                            st.guiSprites += tiles.size();
                        }
                        zos.putNextEntry(new ZipEntry(name));
                        zos.write(atlas);
                        zos.closeEntry();
                        st.total++;
                        continue;
                    }
                }
                boolean needNative = (replaceVex && name.endsWith("entity/illager/vex.png"))
                        || (replaceVexCharging && name.endsWith("entity/illager/vex_charging.png"))
                        || (replaceVillager && name.endsWith("gui/container/villager.png"))
                        || (replaceBat && name.endsWith("entity/bat.png"))
                        || (replaceConduit && name.contains("entity/conduit/"));
                if (needNative) {
                    byte[] nativeTex = MiscTextures.find(name);
                    if (nativeTex != null) {
                        zos.putNextEntry(new ZipEntry(name));
                        zos.write(nativeTex);
                        zos.closeEntry();
                        st.entityUV++;
                        st.total++;
                        continue;
                    }
                }
                if (replaceHorse && name.startsWith("assets/minecraft/textures/entity/horse/")
                        && name.endsWith(".png")) {
                    String fname = name.substring(name.lastIndexOf('/') + 1);
                    byte[] nativePng = HorseTextures.find(fname);
                    if (nativePng != null) {
                        zos.putNextEntry(new ZipEntry(name));
                        zos.write(nativePng);
                        zos.closeEntry();
                        st.entityUV++;
                    } else {
                        byte[] orig = readAll(zf.getInputStream(ze), buf);
                        zos.putNextEntry(new ZipEntry(name));
                        zos.write(orig);
                        zos.closeEntry();
                    }
                    st.total++;
                    continue;
                }
                if (remapEntity && EntityUVConverter.isChestTexture(name)) {
                    byte[] chest = readAll(zf.getInputStream(ze), buf);
                    byte[] single = EntityUVConverter.remapChest(chest, "single");
                    byte[] left = EntityUVConverter.remapChest(chest, "left");
                    byte[] right = EntityUVConverter.remapChest(chest, "right");
                    if (single != null && left != null && right != null) {
                        zos.putNextEntry(new ZipEntry(name));
                        zos.write(single);
                        zos.closeEntry();
                        String basePath = name.substring(0, name.length() - 4);
                        zos.putNextEntry(new ZipEntry(basePath + "_left.png"));
                        zos.write(left);
                        zos.closeEntry();
                        zos.putNextEntry(new ZipEntry(basePath + "_right.png"));
                        zos.write(right);
                        zos.closeEntry();
                        st.entityUV++;
                    } else {
                        zos.putNextEntry(new ZipEntry(name));
                        zos.write(chest);
                        zos.closeEntry();
                    }
                    st.total++;
                    continue;
                }
                // 着色器（OptiFine / Iris）整体保留：不做路径迁移、不改内容
                if (name.startsWith("assets/minecraft/shaders/")
                        || name.startsWith("shaders/")) {
                    byte[] data = readAll(zf.getInputStream(ze), buf);
                    zos.putNextEntry(new ZipEntry(name));
                    zos.write(data);
                    zos.closeEntry();
                    st.total++;
                    continue;
                }
                if (mergeGui && (name.startsWith("assets/minecraft/gui/sprites/")
                        || name.startsWith("assets/minecraft/textures/gui/sprites/"))) {
                    String rel;
                    if (name.startsWith("assets/minecraft/gui/sprites/")) {
                        rel = name.substring("assets/minecraft/".length());
                    } else {
                        rel = "gui/sprites/" + name.substring(
                                "assets/minecraft/textures/gui/sprites/".length());
                    }
                    guiTiles.put(rel, readAll(zf.getInputStream(ze), buf));
                    st.total++;
                    continue;
                }
                // 1.7.10/1.8 浮标：hook 只当素材不输出；图集留到最后只改 (1,2) 格
                if (legacyBobber && name.endsWith("textures/entity/fishing_hook.png")) {
                    bobberHook = readAll(zf.getInputStream(ze), buf);
                    st.total++;
                    continue;
                }
                if (legacyBobber && name.endsWith("textures/particle/particles.png")) {
                    bobberAtlas = readAll(zf.getInputStream(ze), buf);
                    st.total++;
                    continue;
                }
                // 1.7.10 附魔闪光：源包只有新名时，补一份旧名（物品优先）
                if (legacyGlint && !srcHasGlintOld && !glintOldWritten
                        && name.endsWith("textures/misc/enchanted_glint_item.png")) {
                    zos.putNextEntry(new ZipEntry(
                            "assets/minecraft/textures/misc/enchanted_item_glint.png"));
                    zos.write(readAll(zf.getInputStream(ze), buf));
                    zos.closeEntry();
                    glintOldWritten = true;
                    st.entityUV++;
                }
                if (legacyGlint && !srcHasGlintOld && !glintOldMetaWritten
                        && name.endsWith("textures/misc/enchanted_glint_item.png.mcmeta")) {
                    zos.putNextEntry(new ZipEntry(
                            "assets/minecraft/textures/misc/enchanted_item_glint.png.mcmeta"));
                    zos.write(readAll(zf.getInputStream(ze), buf));
                    zos.closeEntry();
                    glintOldMetaWritten = true;
                }
                boolean isMeta = "pack.mcmeta".equals(name);
                String newName = mapPath(name, modernize, legacy, st);
                newName = SkyConverter.mapPath(newName, skyModern);
                // 改名冲突：非赢家跳过，避免 ZIP 重复条目
                String win = renameWinner.get(newName);
                if (win != null && !win.equals(name))
                    {
                    st.skipped++;
                    continue;
                }
                boolean isJson = newName.endsWith(".json");
                boolean isProps = newName.endsWith(".properties");
                boolean needRewrite = isMeta || (isJson && (modernize || legacy))
                        || (isProps && (modernize || legacy));

                if (!needRewrite && newName.equals(name)) {
                    zos.putNextEntry(new ZipEntry(name));
                    InputStream is = zf.getInputStream(ze);
                    int n;
                    while ((n = is.read(buf)) > 0) zos.write(buf, 0, n);
                    zos.closeEntry();
                } else {
                    byte[] data = readAll(zf.getInputStream(ze), buf);
                    if (isMeta) {
                        sawMeta = true;
                        data = rewriteMeta(new String(data, "UTF-8"),
                                srcMajor, srcMinor, dstMajor, dstMinor);
                    } else if (isJson) {
                        String text = new String(data, "UTF-8");
                        String fixed = fixJson(text, modernize, legacy);
                        if (!fixed.equals(text)) {
                            st.jsonFixed++;
                            data = fixed.getBytes("UTF-8");
                        }
                    } else if (isProps) {
                        // OptiFine CIT/CTM 的 properties 里引用的纹理路径也要跟着迁移
                        String text = new String(data, "ISO-8859-1");
                        String fixed = modernize
                                ? text.replace("textures/blocks/", "textures/block/")
                                      .replace("textures/items/", "textures/item/")
                                : text.replace("textures/block/", "textures/blocks/")
                                      .replace("textures/item/", "textures/items/");
                        if (!fixed.equals(text)) {
                            st.jsonFixed++;
                            data = fixed.getBytes("ISO-8859-1");
                        }
                    }
                    zos.putNextEntry(new ZipEntry(newName));
                    zos.write(data);
                    zos.closeEntry();
                }
                st.total++;
                done += Math.max(ze.getSize(), 1);
                int pct = (int) (done * 100 / Math.max(totalBytes, 1));
                if (pct != lastPct && progress != null) {
                    lastPct = pct;
                    progress.onProgress(pct, "正在处理 " + newName);
                }
            }
        // 天空格式转换输出
        if (skyConvert && skySource != null) {
            byte[][] faceData = new byte[6][];
            for (int i = 0; i < 6; i++) {
                ZipEntry fe = zf.getEntry(prefix + skySource.faces[i]);
                if (fe != null) faceData[i] = readAll(zf.getInputStream(fe), buf);
            }
            if (skyTarget == SkyBoxConverter.FSB) {
                zos.putNextEntry(new ZipEntry("assets/minecraft/fabricskyboxes/sky/skybox.json"));
                zos.write(SkyBoxConverter.buildFabricJson(skySource).getBytes("UTF-8"));
                zos.closeEntry();
                st.skyLayers++;
            } else if (skyTarget == SkyBoxConverter.NUIT) {
                byte[] atlas = SkyBoxConverter.buildAtlas(faceData);
                if (atlas != null) {
                    zos.putNextEntry(new ZipEntry("assets/nuit/sky/skybox.png"));
                    zos.write(atlas);
                    zos.closeEntry();
                    zos.putNextEntry(new ZipEntry("assets/nuit/sky/skybox.json"));
                    zos.write(SkyBoxConverter.buildNuitJson(skySource, "nuit:sky/skybox.png").getBytes("UTF-8"));
                    zos.closeEntry();
                    st.skyLayers++;
                }
            }
        }

        // 反向：FSB / Nuit -> OptiFine
        if (!skyConvert && skyTarget == SkyBoxConverter.OPTIFINE) {
            String fsbJson = null;
            String nuitJson = null;
            for (String n : allNames) {
                if (n.startsWith("assets/minecraft/fabricskyboxes/sky/") && n.endsWith(".json")) fsbJson = n;
                if (n.startsWith("assets/nuit/sky/") && n.endsWith(".json")) nuitJson = n;
            }
            if (fsbJson != null) {
                ZipEntry je = zf.getEntry(prefix + fsbJson);
                String text = new String(readAll(zf.getInputStream(je), buf), "UTF-8");
                SkyBoxConverter.Box b = SkyBoxConverter.parseFabric(text);
                if (b != null) {
                    for (int i = 0; i < 6; i++) {
                        ZipEntry fe = zf.getEntry(prefix + b.faces[i]);
                        if (fe == null) continue;
                        byte[] data = readAll(zf.getInputStream(fe), buf);
                        zos.putNextEntry(new ZipEntry("assets/minecraft/optifine/sky/world0/skybox/"
                                + SkyBoxConverter.FACES[i] + ".png"));
                        zos.write(data);
                        zos.closeEntry();
                    }
                    st.skyLayers++;
                }
            } else if (nuitJson != null) {
                ZipEntry je = zf.getEntry(prefix + nuitJson);
                String text = new String(readAll(zf.getInputStream(je), buf), "UTF-8");
                String atlasPath = SkyBoxConverter.parseNuitAtlas(text);
                if (atlasPath != null) {
                    ZipEntry ae = zf.getEntry(prefix + atlasPath);
                    if (ae != null) {
                        byte[] atlas = readAll(zf.getInputStream(ae), buf);
                        byte[][] faces = SkyBoxConverter.splitAtlas(atlas);
                        if (faces != null) {
                            for (int i = 0; i < 6; i++) {
                                zos.putNextEntry(new ZipEntry("assets/minecraft/optifine/sky/world0/skybox/"
                                        + SkyBoxConverter.FACES[i] + ".png"));
                                zos.write(faces[i]);
                                zos.closeEntry();
                            }
                            st.skyLayers++;
                        }
                    }
                }
            }
        }

        // GUI 精灵反向合并：sprites -> 1.20.1 图集（原版底图打底）
        if (mergeGui && guiTiles != null && !guiTiles.isEmpty()) {
            java.util.Set<String> existing = new java.util.HashSet<String>();
            for (String n : allNames) {
                if (n.startsWith("assets/minecraft/textures/gui/")) {
                    existing.add(n.substring("assets/minecraft/textures/".length()));
                }
            }
            String[] atlases = {"gui/icons.png", "gui/widgets.png", "gui/container/inventory.png"};
            for (String src : atlases) {
                if (existing.contains(src)) {
                    // 包里已有完整图集：优先用它，但精灵也要原样保留（不能丢）
                    for (String[] e : GuiSprites.DATA) {
                        if (!e[0].equals(src)) continue;
                        byte[] data = guiTiles.get(e[1]);
                        if (data == null) continue;
                        zos.putNextEntry(new ZipEntry("assets/minecraft/" + e[1]));
                        zos.write(data);
                        zos.closeEntry();
                    }
                    continue;
                }
                boolean any = false;
                for (String[] e : GuiSprites.DATA) {
                    if (e[0].equals(src) && guiTiles.containsKey(e[1])) { any = true; break; }
                }
                if (!any) continue;
                byte[] atlas = GuiSpriteConverter.merge(src, guiTiles);
                if (atlas != null) {
                    zos.putNextEntry(new ZipEntry("assets/minecraft/textures/" + src));
                    zos.write(atlas);
                    zos.closeEntry();
                    st.guiSprites++;
                } else {
                    // 合并失败（比如没有图形环境）就原样写回精灵，别把资源弄丢
                    for (String[] e : GuiSprites.DATA) {
                        if (!e[0].equals(src)) continue;
                        byte[] data = guiTiles.get(e[1]);
                        if (data == null) continue;
                        zos.putNextEntry(new ZipEntry("assets/minecraft/" + e[1]));
                        zos.write(data);
                        zos.closeEntry();
                    }
                }
            }
        }

        // 天空：把 8 张月相拼回 moon_phases.png
        if (!skyModern && moonBase != null) {
            boolean all = true;
            for (int i = 0; i < 8; i++) if (moonTiles[i] == null) { all = false; break; }
            byte[] atlas = all ? SkyConverter.joinTiles(moonTiles) : null;
            if (atlas != null) {
                zos.putNextEntry(new ZipEntry(moonBase + "/moon_phases.png"));
                zos.write(atlas);
                zos.closeEntry();
                st.skyLayers++;
            } else {
                // 拼不了（或不满 8 张）就按原样写回，别丢文件
                for (int i = 0; i < 8; i++) {
                    if (moonTiles[i] == null) continue;
                    zos.putNextEntry(new ZipEntry(moonPaths[i]));
                    zos.write(moonTiles[i]);
                    zos.closeEntry();
                }
            }
        }
        // 1.7.10 浮标：只改 particles.png 的 (1,2) 格；源包没图集时用内置原版图集
        if (legacyBobber) {
            byte[] atlas = bobberAtlas;
            if (atlas == null && bobberHook != null) atlas = MiscTextures.particles1710();
            if (atlas != null) {
                if (bobberHook != null) {
                    byte[] patched = MiscTextures.paintBobber(atlas, bobberHook);
                    if (patched != null) atlas = patched;
                }
                zos.putNextEntry(new ZipEntry("assets/minecraft/textures/particle/particles.png"));
                zos.write(atlas);
                zos.closeEntry();
                st.entityUV++;
            }
        }
        if (!sawMeta) {
            zos.putNextEntry(new ZipEntry("pack.mcmeta"));
            zos.write(rewriteMeta("{\"pack\":{}}", srcMajor, srcMinor, dstMajor, dstMinor));
            zos.closeEntry();
        }
        } finally {
            try { zos.close(); } catch (Exception ignored) { }
            try { zf.close(); } catch (Exception ignored) { }
        }
        if (progress != null) progress.onProgress(100, "完成");
        st.metaInfo = "pack_format → " + formatText(dstMajor, dstMinor)
                + " (" + describeFormat(dstMajor, dstMinor) + ")";
        return st;
    }

    // ------------------------------------------------------------ 路径映射

    static String mapPath(String p, boolean modernize, boolean legacy, Stats st) {
        if (!modernize && !legacy) return p;
        String s = p;
        boolean moved = false;

        if (modernize) {
            if (s.contains("/textures/blocks/")) {
                s = s.replace("/textures/blocks/", "/textures/block/");
                moved = true;
            }
            if (s.contains("/textures/items/")) {
                s = s.replace("/textures/items/", "/textures/item/");
                moved = true;
            }
            if (s.contains("/textures/font/")) {
                s = s.replace("/textures/font/", "/font/");
                moved = true;
            }
            String mapped = mapTextureFile(s, NameMaps.BLOCKS, "/textures/block/");
            if (mapped == null) mapped = mapTextureFile(s, NameMaps.ITEMS, "/textures/item/");
            if (mapped != null) {
                s = mapped;
                st.renamedFiles++;
            } else {
                String anim = mapAnimMeta(s, NameMaps.BLOCKS, NameMaps.ITEMS);
                if (anim != null) { s = anim; st.renamedFiles++; }
            }
        } else {
            if (s.contains("/textures/block/")) {
                s = s.replace("/textures/block/", "/textures/blocks/");
                moved = true;
            }
            if (s.contains("/textures/item/")) {
                s = s.replace("/textures/item/", "/textures/items/");
                moved = true;
            }
            if (s.contains("/font/") && s.startsWith("assets/") && s.endsWith(".png")) {
                s = s.replace("/font/", "/textures/font/");
                moved = true;
            }
            String mapped = mapTextureFile(s, NameMaps.BLOCKS_REV, "/textures/blocks/");
            if (mapped == null) mapped = mapTextureFile(s, NameMaps.ITEMS_REV, "/textures/items/");
            if (mapped != null) {
                s = mapped;
                st.renamedFiles++;
            } else {
                String anim = mapAnimMeta(s, NameMaps.BLOCKS_REV, NameMaps.ITEMS_REV);
                if (anim != null) { s = anim; st.renamedFiles++; }
            }
        }
        if (moved && !s.equals(p)) {
            st.movedDirs++;
            if (!s.equals(p)) {
                // 目录迁移计数以条目计，但只在路径真的变化时
            }
        }
        return s;
    }


    /** xxx.png.mcmeta 跟着 xxx.png 一起改名。 */
    private static String mapAnimMeta(String path, java.util.Map<String, String> blocks,
                                      java.util.Map<String, String> items) {
        if (!path.endsWith(".png.mcmeta")) return null;
        String png = path.substring(0, path.length() - ".mcmeta".length());
        String dir = png.contains("/textures/block/") ? "/textures/block/"
                : png.contains("/textures/item/") ? "/textures/item/"
                : png.contains("/textures/blocks/") ? "/textures/blocks/"
                : png.contains("/textures/items/") ? "/textures/items/" : null;
        if (dir == null) return null;
        boolean isBlockDir = dir.equals("/textures/block/") || dir.equals("/textures/blocks/");
        java.util.Map<String, String> map = isBlockDir ? blocks : items;
        String mapped = mapTextureFile(png, map, dir);
        return mapped == null ? null : mapped + ".mcmeta";
    }

    /** 对 textures/block(s)/ 下的 png 做文件名映射，返回新路径或 null。 */
    private static String mapTextureFile(String path, java.util.Map<String, String> map, String dirMarker) {
        int idx = path.indexOf(dirMarker);
        if (idx < 0) return null;
        String head = path.substring(0, idx + dirMarker.length());
        String rest = path.substring(idx + dirMarker.length());
        if (rest.indexOf('/') >= 0) return null; // 子目录不处理
        if (!rest.toLowerCase().endsWith(".png")) return null;
        String base = rest.substring(0, rest.length() - 4);
        String mapped = map.get(base);
        if (mapped == null || mapped.equals(base)) return null;
        return head + mapped + ".png";
    }

    // ------------------------------------------------------------ JSON 引用

    static String fixJson(String text, boolean modernize, boolean legacy) {
        String s = text;
        // 模型 parent 路径在 1.12 也是 block/xxx，不能跟着纹理一起改
        s = s.replaceAll("(\"(?:parent|model)\"\\s*:\\s*\")(block|item)/", "$1@@PARENT@@$2/");
        if (modernize) {
            s = s.replace("\"textures/blocks/", "\"textures/block/");
            s = s.replace("\"textures/items/", "\"textures/item/");
            s = replaceRefs(s, "blocks", "block", NameMaps.BLOCKS);
            s = replaceRefs(s, "items", "item", NameMaps.ITEMS);
        } else if (legacy) {
            s = s.replace("\"textures/block/", "\"textures/blocks/");
            s = s.replace("\"textures/item/", "\"textures/items/");
            s = replaceRefs(s, "block", "blocks", NameMaps.BLOCKS_REV);
            s = replaceRefs(s, "item", "items", NameMaps.ITEMS_REV);
        }
        return s.replace("@@PARENT@@", "");
    }

    private static String replaceRefs(String s, String oldDir, String newDir,
                                      java.util.Map<String, String> map) {
        Pattern p = Pattern.compile("([\"'\\s(])" + oldDir + "/([A-Za-z0-9_\\-]+)");
        Matcher m = p.matcher(s);
        StringBuffer sb = new StringBuffer();
        boolean any = false;
        while (m.find()) {
            String key = m.group(2);
            String val = map.get(key);
            if (val != null && !val.equals(key)) {
                m.appendReplacement(sb, Matcher.quoteReplacement(m.group(1) + newDir + "/" + val));
                any = true;
            } else {
                m.appendReplacement(sb, Matcher.quoteReplacement(m.group(0)));
            }
        }
        m.appendTail(sb);
        return any ? sb.toString() : s;
    }

    // ------------------------------------------------------------ pack.mcmeta

    static byte[] rewriteMeta(String oldText, int srcMajor, int srcMinor,
                              int dstMajor, int dstMinor) throws Exception {
        JSONObject root;
        try {
            root = new JSONObject(stripBom(oldText));
        } catch (Exception e) {
            root = new JSONObject();
        }
        JSONObject pack = root.optJSONObject("pack");
        if (pack == null) {
            pack = new JSONObject();
            root.put("pack", pack);
        }
        pack.put("pack_format", formatValue(dstMajor, dstMinor));
        if (dstMajor >= 69) {
            // 1.21.9+ 的新字段：主格式 + 兼容范围
            pack.put("min_format", formatValue(dstMajor, dstMinor));
            JSONArray range = new JSONArray();
            range.put(dstMajor);
            range.put(dstMinor);
            pack.put("max_format", range);
        } else {
            pack.remove("min_format");
            pack.remove("max_format");
        }

        if (dstMajor < 4) {
            Object d = pack.opt("description");
            if (d instanceof JSONObject || d instanceof JSONArray) {
                pack.put("description", plainText(d));
            }
        } else if (dstMajor < 9) {
            // 1.13-1.14 的 description 必须为字符串
            Object d = pack.opt("description");
            if (d instanceof JSONObject || d instanceof JSONArray) {
                pack.put("description", plainText(d));
            }
        }
        return root.toString(2).getBytes("UTF-8");
    }

    private static Object formatValue(int major, int minor) {
        if (minor == 0) return Integer.valueOf(major);
        return major + "." + minor;
    }

    private static String plainText(Object d) {
        if (d instanceof JSONObject) {
            JSONObject o = (JSONObject) d;
            if (o.has("text")) return o.optString("text", "");
            return o.toString();
        }
        if (d instanceof JSONArray) {
            StringBuilder sb = new StringBuilder();
            JSONArray a = (JSONArray) d;
            for (int i = 0; i < a.length(); i++) sb.append(a.optString(i, ""));
            return sb.toString();
        }
        return String.valueOf(d);
    }

    // ------------------------------------------------------------ 工具

    static String formatText(int major, int minor) {
        return minor == 0 ? String.valueOf(major) : major + "." + minor;
    }

    static String describeFormat(int major, int minor) {
        return Versions.describe(major, minor);
    }

    private static byte[] readAll(InputStream is, byte[] buf) throws Exception {
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        int n;
        try {
            while ((n = is.read(buf)) > 0) bos.write(buf, 0, n);
        } finally {
            try { is.close(); } catch (Exception ignored) { }
        }
        return bos.toByteArray();
    }
}
