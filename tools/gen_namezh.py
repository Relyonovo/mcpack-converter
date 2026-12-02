#!/usr/bin/env python3
# 生成 NameZh.java：官方中文名 + 补充 + 1.12 旧表 + 规则回退
import json, os, re

HERE = os.path.dirname(os.path.abspath(__file__))
DATA = os.path.join(HERE, "data")
OUT = os.path.join(HERE, "app/src/com/mcpack/converter")

lang = json.load(open(os.path.join(DATA, "zh_cn.json"), encoding="utf-8"))
names = {}
for prefix in ('item.minecraft.', 'block.minecraft.', 'entity.minecraft.'):
    for k, v in lang.items():
        if k.startswith(prefix):
            stem = k[len(prefix):]
            if isinstance(v, str) and v.strip() and not stem.startswith('spawn_egg'):
                names[stem] = v

EXTRA = {
    "bed": "床", "banner": "旗帜", "bow": "弓", "shield": "盾牌", "clock": "时钟",
    "compass": "指南针", "firework": "烟花", "map": "地图", "empty_map": "空地图",
    "angry": "愤怒", "critical_hit": "暴击", "enchanted_hit": "附魔命中",
    "drip_fall": "水滴落下", "drip_hang": "水滴悬挂", "drip_land": "水滴落地",
    "effect": "效果粒子", "generic": "通用粒子", "spark": "火花", "glint": "闪光",
    "footprint": "足迹", "explosion": "爆炸", "large_smoke": "大烟",
    "huge_explosion": "大爆炸", "sweep_attack": "横扫", "bubble_pop": "气泡破裂",
    "wax_on": "打蜡", "wax_off": "脱蜡", "sculk_soul": "幽匿灵魂",
    "sculk_charge": "幽匿充能", "sculk_charge_pop": "幽匿充能爆", "sonic_boom": "音爆",
    "shriek": "尖啸", "dust_color_transition": "彩色尘土", "vibration": "振动",
    "trail": "轨迹", "block_marker": "方块标记", "falling_dust": "落尘", "poof": "噗",
    "sneeze": "打喷嚏", "campfire_cosy_smoke": "篝火烟(温暖)",
    "campfire_signal_smoke": "篝火烟(信号)", "cherry_leaves": "樱花叶",
    "pale_oak_leaves": "苍白橡树叶", "trial_spawner_detection": "试炼刷怪检测",
    "ominous_spawning": "不祥生成", "raid_omen": "袭击预兆", "trial_omen": "试炼预兆",
    "white_ash": "白灰", "wind_explosion": "风爆", "gust": "阵风", "dust_plume": "尘卷",
    "small_flame": "小火苗", "small_gust": "小阵风", "sulfur_bubbles": "硫磺气泡",
    "suspended": "悬浮", "town_aura": "城镇光环", "mobspawner": "刷怪笼",
    "mobspawner_flame": "刷怪笼火焰", "trial_spawner": "试炼刷怪",
    "witch": "女巫", "heart": "爱心", "note": "音符", "portal": "传送门",
    "lava": "岩浆", "snowflake": "雪花", "totem": "图腾", "ash": "灰烬",
    "cloud": "云", "redstone": "红石", "dust": "灰尘", "item_slime": "史莱姆",
    "happy_villager": "村民开心", "angry_villager": "村民愤怒", "bubble": "气泡",
    "crit": "暴击", "damage_indicator": "伤害指示", "flame": "火焰", "smoke": "烟",
    "splash": "水花", "drip_water": "水滴", "drip_lava": "岩浆滴", "spore_blossom_air": "孢子花",
    "steve": "史蒂夫", "alex": "艾莉克斯", "humanoid": "人形", "humanoid_leggings": "人形腿甲",
    "zombie_pigman": "僵尸猪人", "enderdragon": "末影龙", "enderdragon_shadow": "末影龙阴影",
    "beacon_beam": "信标光束", "enchanting_table_book": "附魔台书", "fishing_hook": "鱼钩",
    "lead_knot": "拴绳结", "signs": "告示牌", "snowman": "雪傀儡", "spider_eyes": "蜘蛛眼",
    "misc": "杂项", "arrows": "箭", "shulker": "潜影贝", "bell": "钟", "conduit": "潮涌核心",
    "destroy_stage": "方块破坏", "bed_head": "床", "bed_feet": "床",
    "ascii": "ASCII 字体", "ascii_sga": "ASCII SGA 字体",
    "optifine": "OptiFine", "colormap": "植被颜色", "lightmap": "光照贴图",
    "cit": "物品模型", "ctm": "连接纹理", "sky": "天空", "mob": "生物",
    "glass_clear": "玻璃", "random": "随机纹理",
    "daylight_detector_inverted": "阳光探测器(反向)", "end_portal_frame_eye": "末地传送门框(有眼)",
    "farmland_moist": "湿润耕地", "flower_paeonia": "牡丹", "fireworks_charge": "烟花火箭",
    "potion_bottle": "药水", "crosshair": "准星", "world0": "主世界",
    "font": "字体", "compass": "指南针", "clock": "时钟",
    "grass_block_side": "草方块侧面", "grass_block_snow": "草方块(雪)",
    "grass_block_side_overlay": "草方块叠加", "grass_block_top": "草方块顶部",
    "cobblestone_mossy": "苔石", "cobblestone_mossyOLD": "苔石",
    "lava_flow": "岩浆(流动)", "lava_still": "岩浆(静止)",
    "hopper_inside": "漏斗内部", "hopper_outside": "漏斗外部",
    "furnace_front": "熔炉正面", "dispenser_front": "发射器正面",
    "dropper_front": "投掷器正面", "dropper_top": "投掷器顶部",
    "potion_contents": "药水内容", "potion_splash": "喷溅药水",
    "quiver": "箭袋", "ruby": "红宝石", "spawn_egg": "刷怪蛋",
    "tipped_arrow_head": "药箭箭头",
    "crosshair_attack_indicator_background": "攻击指示器背景",
    "crosshair_attack_indicator_progress": "攻击指示器进度",
    "credits.txt": "片尾字幕", "end.txt": "终末诗",
    "mushroom_block_inside": "蘑菇方块内部",
    "piston_stop_sticky": "粘性活塞", "piston_top_sticky": "粘性活塞顶部",
    "rail_corner": "铁轨转角",
    "redstone_dust_cross": "红石粉(十字)", "redstone_dust_line": "红石粉(线)",
    "redstone_dust_line0": "红石粉(线0)", "redstone_dust_line1": "红石粉(线1)",
    "repeater_off copy": "中继器", "water_flow": "水(流动)", "water_still": "水(静止)",
    # 1.12 特有
    "paeonia": "牡丹", "frosted_ice": "霜冰", "dirt_podzol": "灰化土",
    "endframe": "末地传送门框", "chorus_flower_dead": "凋谢的紫颂花",
    "command_block_conditional": "条件命令方块",
    "chain_command_block_conditional": "连锁型条件命令方块",
    "repeating_command_block_conditional": "循环型条件命令方块",
    "double_plant_fern": "蕨", "double_plant_grass": "高草", "double_plant_paeonia": "牡丹",
    "double_plant_rose": "玫瑰丛", "double_plant_sunflower": "向日葵",
    "double_plant_syringa": "丁香",
    "empty_slot": "空槽位", "bear": "熊", "fish": "鱼", "illager": "灾厄村民",
    "decor": "装饰", "slim": "纤细", "wide": "宽", "projectiles": "弹射物",
    "hanging": "悬挂", "profession": "职业", "profession_level": "职业等级",
    "type": "类型", "damage": "受伤", "flash": "闪光", "glow": "发光",
    "infested": "寄巢", "big_smoke": "大烟", "cherry": "樱花", "glitter": "闪光",
    "goldheart": "金心", "sga": "SGA 字体", "soul": "灵魂", "sweep": "横扫",
    "armorstand": "盔甲架", "armor_stand": "盔甲架",
    "banner_base": "旗帜底", "endercrystal": "末影水晶",
    "guardian_beam": "守卫者光束", "guardian_elder": "远古守卫者",
    "armor": "盔甲", "ender_crystal": "末影水晶",
    "steve": "史蒂夫", "alex": "艾莉克斯",
    "observer_back": "侦测器背面", "piston_top_normal": "活塞顶部",
    "pumpkin_face": "南瓜脸", "redstone_dust_dot": "红石粉(点)",
    "structure_block_corner": "结构方块(角落)", "structure_block_data": "结构方块(数据)",
    "structure_block_load": "结构方块(加载)", "structure_block_save": "结构方块(保存)",
    "broken_elytra": "破损的鞘翅", "map_filled_markings": "地图标记",
    "debug": "调试纹理", "debug2": "调试纹理 2",
}
for k, v in EXTRA.items():
    names.setdefault(k, v)

# ---- 旧版官方中文语言文件（1.12 优先于 1.8.9）----
def snake(x):
    return re.sub(r'([a-z0-9])([A-Z])', r'\1_\2', x).lower()

def parse_lang(path):
    res = {}
    if not os.path.exists(path):
        return res
    for line in open(path, encoding='utf-8'):
        line = line.strip()
        if '=' not in line:
            continue
        k, v = line.split('=', 1)
        v = v.strip()
        if not v:
            continue
        if k.startswith('tile.') and k.endswith('.name'):
            parts = [snake(x) for x in k[5:-5].split('.')]
            if len(parts) == 1:
                res.setdefault(parts[0], v)
                if parts[0] == 'grass':
                    for s in ('grass_side', 'grass_top', 'grass_side_overlay', 'grass_side_snowed'):
                        res.setdefault(s, '草方块')
                if parts[0].startswith('block_'):
                    res.setdefault(parts[0][6:] + '_block', v)
            elif len(parts) == 2:
                a, b = parts
                if a == b:
                    res.setdefault(a, v)
                else:
                    res.setdefault(a + '_' + b, v)
                    if a == 'cloth':
                        res.setdefault('wool_colored_' + b, v)
                    if a.startswith('block_'):
                        res.setdefault(a[6:] + '_' + b, v)
        elif k.startswith('item.') and k.endswith('.name'):
            res.setdefault(snake(k[5:-5]), v)
        elif k.startswith('entity.') and k.endswith('.name'):
            res.setdefault(snake(k[7:-5]), v)
    return res

old = {}
for fname in ('zh_CN_1.8.9.lang', 'zh_CN_1.12.lang'):
    parsed = parse_lang(os.path.join(DATA, fname))
    for k, v in parsed.items():
        old.setdefault(k, v)

p = os.path.join(DATA, 'zh_CN_1.12.lang')
if False:
    for line in open(p, encoding='utf-8'):
        line = line.strip()
        if '=' not in line:
            continue
        k, v = line.split('=', 1)
        v = v.strip()
        if not v:
            continue
        if k.startswith('tile.') and k.endswith('.name'):
            parts = [snake(x) for x in k[5:-5].split('.')]
            if len(parts) == 1:
                old.setdefault(parts[0], v)
                if parts[0] == 'grass':
                    for s in ('grass_side', 'grass_top', 'grass_side_overlay', 'grass_side_snowed'):
                        old.setdefault(s, '草方块')
                if parts[0].startswith('block_'):
                    old.setdefault(parts[0][6:] + '_block', v)
            elif len(parts) == 2:
                a, b = parts
                if a == b:
                    old.setdefault(a, v)
                else:
                    old.setdefault(a + '_' + b, v)
                    if a == 'cloth':
                        old.setdefault('wool_colored_' + b, v)
                    if a.startswith('block_'):
                        old.setdefault(a[6:] + '_' + b, v)
        elif k.startswith('item.') and k.endswith('.name'):
            old.setdefault(snake(k[5:-5]), v)
        elif k.startswith('entity.') and k.endswith('.name'):
            old.setdefault(snake(k[7:-5]), v)
for k, v in old.items():
    names.setdefault(k, v)

COLORS16 = ["white", "orange", "magenta", "light_blue", "yellow", "lime", "pink",
            "gray", "light_gray", "cyan", "purple", "blue", "brown", "green", "red", "black"]
COLOR_ZH = {"white": "白色", "orange": "橙色", "magenta": "品红色", "light_blue": "淡蓝色",
            "yellow": "黄色", "lime": "黄绿色", "pink": "粉红色", "gray": "灰色",
            "light_gray": "淡灰色", "cyan": "青色", "purple": "紫色", "blue": "蓝色",
            "brown": "棕色", "green": "绿色", "red": "红色", "black": "黑色"}
for c in COLORS16:
    names.setdefault("glass_pane_top_" + c, COLOR_ZH[c] + "染色玻璃板边")
    names.setdefault("glazed_terracotta_" + c, COLOR_ZH[c] + "带釉陶瓦")
    names.setdefault("shulker_top_" + c, COLOR_ZH[c] + "潜影盒")

keys = sorted(names.keys())
print('entries:', len(keys))

batch = 120
out = ['package com.mcpack.converter;', '', 'import java.util.HashMap;', 'import java.util.Map;', '',
       '/** 资源英文 ID -> 中文名（官方 zh_cn.json + 1.12 旧表 + 补充）。 */',
       'public final class NameZh {', '    private NameZh() { }', '',
       '    public static final Map<String, String> NAMES = new HashMap<String, String>();', '',
       '    static {']
for i in range(0, len(keys), batch):
    out.append('        load%d();' % (i // batch))
out.append('    }')
for i in range(0, len(keys), batch):
    part = keys[i:i+batch]
    out.append('')
    out.append('    private static void load%d() {' % (i // batch))
    for k in part:
        v = names[k].replace('\\', '\\\\').replace('"', '\\"')
        out.append('        NAMES.put("%s", "%s");' % (k.replace('\\', '\\\\').replace('"', '\\"'), v))
    out.append('    }')
out.append('''
    public static String of(String id) {
        if (id == null) return null;
        String v = NAMES.get(id);
        if (v != null) return v;
        return rule(id);
    }

    private static String rule(String id) {
        if (id.contains(" - kopie")) return of(id.replace(" - kopie", ""));
        if (id.endsWith("Backup")) return of(id.substring(0, id.length() - 6));
        if (id.endsWith("OLD")) return of(id.substring(0, id.length() - 3));
        if (id.endsWith("_opaque")) return of(id.substring(0, id.length() - 7));
        if (id.contains("_silver")) {
            String zh = of(id.replace("_silver", "_light_gray"));
            if (zh != null) return zh;
        }
        if (id.endsWith("_vertical") || id.endsWith("_horizontal")) {
            return of(id.substring(0, id.lastIndexOf('_')));
        }
        if (id.matches("door_.*_(upper|lower)")) {
            String wood = id.substring(5, id.lastIndexOf('_'));
            if ("wood".equals(wood)) wood = "oak";
            String zh = of(wood + "_door");
            if (zh != null) return zh;
        }
        if (id.startsWith("double_plant_")) {
            String zh = of(id.substring(13));
            if (zh != null) return zh;
        }
        if (id.startsWith("glazed_terracotta_")) {
            String zh = of(id.substring(18) + "_glazed_terracotta");
            if (zh != null) return zh;
        }
        if (id.matches(".*_stage_\\\\d+")) {
            String zh = of(id.replaceAll("_stage_\\\\d+$", ""));
            if (zh != null) return zh;
        }
        if (id.matches("effect_\\\\d+")) return "效果粒子";
        if (id.matches("generic_\\\\d+")) return "通用粒子";
        if (id.matches("spark_\\\\d+")) return "火花";
        if (id.matches("spell_\\\\d+")) return "魔法粒子";
        if (id.matches("splash_\\\\d+")) return "水花";
        if (id.matches("clock_\\\\d+")) return "时钟";
        if (id.matches("compass_\\\\d+")) return "指南针";
        if (id.matches("bow_pulling_\\\\d")) return "弓";
        if (id.matches("unicode_page_[0-9a-fA-F]+")) return "Unicode 页";
        if (id.matches("destroy_stage_\\\\d+")) return "方块破坏";
        if (id.matches("bed_(head|feet)")) return "床";
        if (id.matches("fire(_layer)?_\\\\d+")) return "火";
        if (id.startsWith("anvil_top_damaged")) return "损坏的铁砧";
        if (id.startsWith("frosted_ice")) return "霜冰";
        if (id.startsWith("crossbow")) return "弩";
        if (id.startsWith("empty_armor_slot")) return "空盔甲位";
        if (id.startsWith("fishing_rod")) return "鱼竿";
        if (id.startsWith("potion_")) return "药水";
        String mapped = NameMaps.BLOCKS.get(id);
        if (mapped != null) {
            String zh = NAMES.get(mapped);
            if (zh != null) return zh;
        }
        mapped = NameMaps.ITEMS.get(id);
        if (mapped != null) {
            String zh = NAMES.get(mapped);
            if (zh != null) return zh;
        }
        if (id.startsWith("empty_slot_")) return "空槽位";
        if (id.matches(".*_\\\\d+$")) {
            String zh = of(id.replaceAll("_\\\\d+$", ""));
            if (zh != null) return zh;
        }
        // 复合后缀（barrel_top_open 之类）逐段剥离
        if (id.contains("_")) {
            String zh = of(id.substring(0, id.lastIndexOf('_')));
            if (zh != null) return zh;
        }
        return null;
    }
}''')
open(os.path.join(OUT, 'NameZh.java'), 'w', encoding='utf-8').write('\n'.join(out))
print('written', os.path.getsize(os.path.join(OUT, 'NameZh.java')))
