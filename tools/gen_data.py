#!/usr/bin/env python3
# 从 Fast-Pack 的数据文件生成 Java 版本表与名称映射表
import json, os

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.dirname(HERE)
DATA = os.path.join(ROOT, "data")
OUT = os.path.join(ROOT, "app/src/com/mcpack/converter")

def esc(s):
    return s.replace('\\', '\\\\').replace('"', '\\"')

# ---------- Versions.java ----------
versions = json.load(open(os.path.join(DATA, "versions.json"), encoding="utf-8"))
ids = [v["id"] for v in versions]
maj = [v["format"][0] for v in versions]
mino = [v["format"][1] for v in versions]

def join_list(items, per=6, indent="        "):
    out = []
    for i in range(0, len(items), per):
        out.append(indent + ", ".join(items[i:i+per]) + ",")
    return "\n".join(out)

ver_java = f"""package com.mcpack.converter;

/** 由 Fast-Pack assets/versions.json 自动生成，请勿手改。 */
public final class Versions {{
    private Versions() {{ }}

    public static final String[] IDS = {{
{join_list(['"' + esc(x) + '"' for x in ids])}
    }};

    public static final int[] MAJOR = {{
{join_list([str(x) for x in maj])}
    }};

    public static final int[] MINOR = {{
{join_list([str(x) for x in mino])}
    }};

    public static String formatText(int i) {{
        return formatText(MAJOR[i], MINOR[i]);
    }}

    public static String formatText(int major, int minor) {{
        return minor == 0 ? String.valueOf(major) : major + "." + minor;
    }}

    /** 找出与该格式号匹配的最新版本名。 */
    public static String describe(int major, int minor) {{
        for (int i = IDS.length - 1; i >= 0; i--) {{
            if (MAJOR[i] == major && MINOR[i] == minor) return IDS[i];
        }}
        return "格式 " + formatText(major, minor);
    }}

    /** 找出与该格式号匹配的最新版本下标，找不到返回 -1。 */
    public static int findIndex(int major, int minor) {{
        for (int i = IDS.length - 1; i >= 0; i--) {{
            if (MAJOR[i] == major && MINOR[i] == minor) return i;
        }}
        return -1;
    }}
}}
"""
open(os.path.join(OUT, "Versions.java"), "w", encoding="utf-8").write(ver_java)


# -------- 手工整理的 1.12 -> 1.13 方块纹理重命名（高频、确定） --------
COLORS = ["white", "orange", "magenta", "light_blue", "yellow", "lime", "pink",
          "gray", "light_gray", "cyan", "purple", "blue", "brown", "green", "red", "black"]

HAND_BLOCKS = {
    "grass_side": "grass_block_side",
    "grass_top": "grass_block_top",
    "grass_side_overlay": "grass_block_side_overlay",
    "grass_side_snowed": "grass_block_snow",
    "grass_path_top": "dirt_path_top",
    "grass_path_side": "dirt_path_side",
    "planks_oak": "oak_planks", "planks_spruce": "spruce_planks",
    "planks_birch": "birch_planks", "planks_jungle": "jungle_planks",
    "planks_acacia": "acacia_planks", "planks_big_oak": "dark_oak_planks",
    "log_oak": "oak_log", "log_oak_top": "oak_log_top",
    "log_spruce": "spruce_log", "log_spruce_top": "spruce_log_top",
    "log_birch": "birch_log", "log_birch_top": "birch_log_top",
    "log_jungle": "jungle_log", "log_jungle_top": "jungle_log_top",
    "log_acacia": "acacia_log", "log_acacia_top": "acacia_log_top",
    "log_big_oak": "dark_oak_log", "log_big_oak_top": "dark_oak_log_top",
    "leaves_oak": "oak_leaves", "leaves_spruce": "spruce_leaves",
    "leaves_birch": "birch_leaves", "leaves_jungle": "jungle_leaves",
    "leaves_acacia": "acacia_leaves", "leaves_big_oak": "dark_oak_leaves",
    "sapling_oak": "oak_sapling", "sapling_spruce": "spruce_sapling",
    "sapling_birch": "birch_sapling", "sapling_jungle": "jungle_sapling",
    "sapling_acacia": "acacia_sapling", "sapling_roofed_oak": "dark_oak_sapling",
    "stonebrick": "stone_bricks", "stonebrick_cracked": "cracked_stone_bricks",
    "stonebrick_mossy": "mossy_stone_bricks", "stonebrick_carved": "chiseled_stone_bricks",
    "brick": "bricks", "nether_brick": "nether_bricks",
    "cobblestone_mossy": "mossy_cobblestone",
    "stone_andesite": "andesite", "stone_andesite_smooth": "polished_andesite",
    "stone_diorite": "diorite", "stone_diorite_smooth": "polished_diorite",
    "stone_granite": "granite", "stone_granite_smooth": "polished_granite",
    "yellow_flower": "dandelion", "red_flower": "poppy",
    "waterlily": "lily_pad", "tallgrass": "grass",
    "double_plant_sunflower_top": "sunflower_top",
    "double_plant_sunflower_bottom": "sunflower_bottom",
    "double_plant_sunflower_front": "sunflower_front",
    "double_plant_sunflower_back": "sunflower_back",
    "double_plant_syringa_top": "lilac_top", "double_plant_syringa_bottom": "lilac_bottom",
    "double_plant_grass_top": "tall_grass_top", "double_plant_grass_bottom": "tall_grass_bottom",
    "double_plant_fern_top": "large_fern_top", "double_plant_fern_bottom": "large_fern_bottom",
    "double_plant_rose_top": "rose_bush_top", "double_plant_rose_bottom": "rose_bush_bottom",
    "double_plant_paeonia_top": "peony_top", "double_plant_paeonia_bottom": "peony_bottom",
    "mushroom_block_skin_brown": "brown_mushroom_block",
    "mushroom_block_skin_red": "red_mushroom_block",
    "mushroom_block_inside": "mushroom_block_inside",
    "mushroom_block_skin_stem": "mushroom_stem",
    "door_wood_lower": "oak_door_bottom", "door_wood_upper": "oak_door_top",
    "door_iron_lower": "iron_door_bottom", "door_iron_upper": "iron_door_top",
    "trapdoor": "oak_trapdoor",
    "stone_slab_side": "smooth_stone_slab_side", "stone_slab_top": "smooth_stone_slab_top",
    "red_sandstone_normal": "red_sandstone", "red_sandstone_carved": "chiseled_red_sandstone",
    "red_sandstone_smooth": "smooth_red_sandstone",
    "sandstone_normal": "sandstone", "sandstone_carved": "chiseled_sandstone",
    "sandstone_smooth": "smooth_sandstone",
    "quartz_block_chiseled": "chiseled_quartz_block",
    "quartz_block_chiseled_top": "chiseled_quartz_block_top",
    "quartz_block_lines": "quartz_pillar", "quartz_block_lines_top": "quartz_pillar_top",
    "end_bricks": "end_stone_bricks", "red_nether_brick": "red_nether_bricks",
    "prismarine_rough": "prismarine",
    "farmland_dry": "farmland", "farmland_wet": "farmland_moist",
    "nether_wart_stage_0": "nether_wart_stage0",
    "nether_wart_stage_1": "nether_wart_stage1",
    "nether_wart_stage_2": "nether_wart_stage2",
}
for _i in range(8):
    HAND_BLOCKS["wheat_stage_%d" % _i] = "wheat_stage%d" % _i
    HAND_BLOCKS["carrots_stage_%d" % _i] = "carrots_stage%d" % _i
    HAND_BLOCKS["potatoes_stage_%d" % _i] = "potatoes_stage%d" % _i
for _i in range(4):
    HAND_BLOCKS["beetroots_stage_%d" % _i] = "beetroots_stage%d" % _i
for _c in COLORS:
    HAND_BLOCKS["wool_colored_" + _c] = _c + "_wool"
    HAND_BLOCKS["carpet_" + _c] = _c + "_carpet"
    HAND_BLOCKS["glass_" + _c] = _c + "_stained_glass"
    HAND_BLOCKS["glass_pane_top_" + _c] = _c + "_stained_glass_pane_top"
    HAND_BLOCKS["concrete_" + _c] = _c + "_concrete"
    HAND_BLOCKS["concrete_powder_" + _c] = _c + "_concrete_powder"
    HAND_BLOCKS["hardened_clay_stained_" + _c] = _c + "_terracotta"
HAND_BLOCKS["hardened_clay"] = "terracotta"

# ---------- NameMaps.java ----------
blocks = json.load(open(os.path.join(DATA, "legacy-blocks.json"), encoding="utf-8"))["aliases"]
items = json.load(open(os.path.join(DATA, "legacy-items.json"), encoding="utf-8"))["items"]

def rev(d):
    out = {}
    for k, v in d.items():
        if v not in out:
            out[v] = k
    return out

blocks.update({k: v for k, v in HAND_BLOCKS.items() if k not in blocks})
blocks_rev = rev(blocks)
items_rev = rev(items)

def map_method(name, d, batch=80):
    keys = sorted(d.keys())
    out = []
    out.append(f"    private static void {name}(java.util.Map<String, String> m) {{")
    for i in range(0, len(keys), batch):
        if i > 0:
            out.append(f"        {name}Part{i // batch}(m);")
    out.append("    }")
    for i in range(0, len(keys), batch):
        part = keys[i:i + batch]
        out.append(f"    private static void {name}Part{i // batch}(java.util.Map<String, String> m) {{")
        for k in part:
            out.append(f'        m.put("{esc(k)}", "{esc(d[k])}");')
        out.append("    }")
    return "\n".join(out)

nm_java = f"""package com.mcpack.converter;

import java.util.HashMap;
import java.util.Map;

/** 1.8.9 -> 1.20.1 的旧纹理名映射，由 Fast-Pack legacy-blocks/items 数据生成。 */
public final class NameMaps {{
    private NameMaps() {{ }}

    public static final Map<String, String> BLOCKS = new HashMap<String, String>();
    public static final Map<String, String> ITEMS = new HashMap<String, String>();
    public static final Map<String, String> BLOCKS_REV = new HashMap<String, String>();
    public static final Map<String, String> ITEMS_REV = new HashMap<String, String>();

    static {{
        loadBlocks(BLOCKS);
        loadItems(ITEMS);
        loadBlocksRev(BLOCKS_REV);
        loadItemsRev(ITEMS_REV);
    }}

{map_method("loadBlocks", blocks)}
{map_method("loadItems", items)}
{map_method("loadBlocksRev", blocks_rev)}
{map_method("loadItemsRev", items_rev)}
}}
"""
open(os.path.join(OUT, "NameMaps.java"), "w", encoding="utf-8").write(nm_java)

print("Versions:", len(ids), "versions")
print("NameMaps: blocks", len(blocks), "/ rev", len(blocks_rev), " items", len(items), "/ rev", len(items_rev))
