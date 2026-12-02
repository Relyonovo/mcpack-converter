# 材质包转换器（MC Pack Converter）

Android 端的 Minecraft Java 版材质包处理工具：**跨版本转换 + 多包缝合**。

纯 Java 实现，不依赖 Gradle / Android Studio，APK 约 350 KB，手机上下载安装即可用。

## 功能

### 一、跨版本转换

支持 1.7.10 ~ 26.4 共 80 个版本，选目标版本后自动处理：

| 能力 | 说明 |
|---|---|
| 格式号重写 | `pack_format`，兼容 1.21.9+ 的 `min_format` / `max_format` |
| 目录迁移 | 1.13 前后 `textures/blocks ↔ block`、`items ↔ item`、`textures/font ↔ font` |
| 纹理改名 | 310 条方块名 + 227 条物品名（1.12 → 1.13 体系） |
| 动画同步 | `.png.mcmeta` 跟随纹理一起改名 |
| 引用修正 | 模型 / 方块状态 JSON 里的纹理引用同步改 |
| 天空资源迁移 | 1.21.9 前后 `celestial/sun` 与 8 张月相图 ↔ `moon_phases.png` |
| 天空格式互转 | OptiFine ↔ FabricSkyBoxes ↔ Nuit 六面天空盒互转 |
| GUI 精灵拆分 | 目标 ≥ 1.20.2 时把 `icons.png` 等图集拆成 88 个精灵，支持高清比例 |
| GUI 精灵合并 | 反向把精灵拼回 1.20.1 图集（原版底图打底，不留透明洞） |
| 旧版纹理替换 | 马、恼鬼、村民交易界面、蝙蝠：旧布局不兼容时换成原版纹理 |
| 空缺精灵跳过 | 旧图集里没有的新图标不生成，让游戏继续用原版 |
| 改名冲突去重 | 新旧名字撞车时保留原生名，避免 ZIP 重复条目 |
| 目录前缀剥离 | 解压后多套一层文件夹的包也能正确转换 |

### 二、材质包缝合

- 添加多个材质包，选一个当底包
- **树状分类浏览**：分类 → 具体方块 / 物品 / 实体 / 粒子 / UI 子类 → 文件
- 分类：方块、物品、实体、界面 GUI、准星、粒子、环境天空、字体、语言、模型、方块状态、音效、着色器、OptiFine、其他
- 任意节点点 `＋` 放进**合成台**，合成台内容按路径覆盖底包
- 可以从不同材质包分别挑贴图，拼成一个
- 输出自定义：名称、描述、目标版本、封面 `pack.png`
- 目标版本与底包不同时，缝合后自动做一次跨版本转换

### 三、浏览体验

- 资源树显示缩略图，点击看大图（自动降采样）
- 中文名：官方语言文件 + 旧版语言文件 + 规则回退，**1.8.9 / 1.12.2 官方纹理 0 未翻译**
- 搜索：中文名 / 英文 ID / 拼音首字母 / 错字容错
  - `zsj` → 钻石剑，`st` → 石头，`准心` → 准星，打错一个字也能搜到

## 安装

下载 [Releases](https://github.com/Relyonovo/mcpack-converter/releases) 里的 APK 安装，需要 Android 10（API 29）及以上。

## 构建

在 Termux 里纯命令行构建，不需要 Android SDK 完整安装，不需要 Gradle。

```bash
bash setup_toolchain.sh   # 下载 aapt2 / JDK17 / d8 / apksigner / android.jar
bash build.sh             # 产物在 build/app.apk
```

如果包版本号过期导致 404，去 <https://ftp.fau.de/termux/termux-main/pool/main/> 找新版本号改脚本。

### 重新生成数据类（可选）

```bash
python3 tools/gen_data.py     # Versions.java + NameMaps.java
python3 tools/gen_namezh.py   # NameZh.java（最新 + 1.12 + 1.8.9 语言文件 + 规则）
```

## 目录结构

```
app/
  AndroidManifest.xml
  src/com/mcpack/converter/   源码
  res/mipmap-*/               图标
data/                         版本表、旧名映射、语言文件、GUI 布局、拼音表
tools/
  gen_data.py                 生成版本表与旧名映射
  gen_namezh.py               生成中文名字典
  gen_icon.py                 生成图标
  tool_compare_tex.py         对比两个版本官方 jar 的纹理尺寸变化
build.sh                      构建脚本
setup_toolchain.sh            下载构建工具链
```

## 数据来源

- 版本格式表、1.8.9 → 1.20.1 旧名映射、GUI 图集布局：[Fast-Pack](https://github.com/LongCold-ColdEternity-Team/Fast-Pack)（GPL v3）
- 中文译名：Minecraft 官方语言文件（最新版 + 1.12 + 1.8.9），经 [misode/mcmeta](https://github.com/misode/mcmeta) 分发
- 拼音数据：[mozillazg/pinyin-data](https://github.com/mozillazg/pinyin-data)
- 原版纹理底图：Mojang 官方客户端 jar

## 已知限制

- 输入只支持 ZIP（不支持 RAR、直接选文件夹）
- **旧版马 / 蝙蝠 / 村民交易界面 / 恼鬼的贴图会被替换成原版**：这几张贴图在对应版本重排或缩小过（马 128×128 → 64×64 等），旧布局无法直接换算，作者的自定义会丢失
- 不做模型重建；箱子经实测 1.8.9 与 1.13.2 的官方纹理完全相同，不需要重排
- 船、床、旗帜/盾牌的旧版转换未实现
- 单图天空（`sky1.png` 铺满天那种）不转，它和六面天空盒是不同投影
- 字体图集扩展、标题 logo 等尺寸变化不处理（不影响显示）

## 许可证

GNU General Public License v3.0，见 [LICENSE](LICENSE)。
