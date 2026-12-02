# 材质包转换器（MC Pack Converter）

Android 端的 Minecraft Java 版材质包（资源包）处理工具：跨版本转换 + 多包缝合。

纯 Java 实现，不依赖 Gradle / Android Studio，APK 约 130 KB，可直接在手机上下载安装。

## 功能

### 1. 跨版本转换

- 重写 `pack.mcmeta` 的格式号，支持 1.7.10 ~ 26.4 共 80 个版本
- 兼容旧字段 `pack_format` 与新字段 `min_format` / `max_format`（1.21.9+）
- 1.13 前后资源目录迁移：`textures/blocks ↔ block`、`items ↔ item`、`textures/font ↔ font`
- 方块名 310 条、物品名 227 条自动改名（1.12 → 1.13 体系）
- 动画纹理的 `.png.mcmeta` 跟随改
- 模型 / 方块状态 JSON 里的纹理引用同步修正
- 1.21.9 天空资源迁移：`sun.png` / `moon_phases.png` ↔ `celestial/` 目录与 8 张月相图
- 自动剥离包外多套的一层目录、自动补缺失的 `pack.mcmeta`
- 双向转换（升级 / 降级）

### 2. 材质包缝合

- 添加多个材质包，选一个当底包
- **树状分类浏览**：分类 → 具体方块 / 物品 / 实体 / 粒子 / UI 子类 → 文件
- 分类含：方块、物品、实体、界面 GUI、准星、粒子、环境天空、字体、语言、模型、方块状态、音效、着色器、OptiFine、其他
- 任意节点点 `＋` 放进**合成台**，合成台里的内容按路径覆盖底包
- 可以从不同材质包分别挑贴图，拼成一个
- 输出时可自定义：名称、描述、目标版本、封面 `pack.png`
- 占位封面/垃圾文件（`.DS_Store`、`Thumbs.db`）自动忽略
- 目标版本与底包不同时，缝合后自动做一次跨版本转换

### 3. 浏览体验

- 资源树每行显示贴图缩略图，点击可看大图（自动降采样，大图不炸内存）
- 中文名：基于 Minecraft 官方 `zh_cn.json` 生成 3000+ 条译名
- 搜索：中文名 / 英文 ID / 拼音首字母 / 错字容错
  - `zsj` → 钻石剑
  - `st` → 石头
  - `准心` → 准星（别名）
  - 打错一个字也能搜到

## 安装

下载 Release 里的 APK 安装即可。需要 Android 10（API 29）及以上。

## 构建

本项目在 Termux 里纯命令行构建，不需要 Android SDK 完整安装，也不需要 Gradle。

### 1. 准备工具链

```bash
bash setup_toolchain.sh
```

脚本会从 Termux 仓库下载 `aapt2`、`openjdk-17`、`d8`、`apksigner` 及依赖，解包到 `$HOME`，并下载 Android SDK `platform-36` 的 `android.jar`。

> 如果包版本号过期导致 404，去 <https://ftp.fau.de/termux/termux-main/pool/main/> 找对应目录里的新版本号，改脚本里的文件名。

### 2. 构建

```bash
bash build.sh
```

产物在 `build/app.apk`。

### 3. 重新生成数据文件（可选）

`app/src/com/mcpack/converter/` 下的数据类由脚本从 `data/` 生成：

```bash
python3 tools/gen_data.py     # Versions.java + NameMaps.java
python3 tools/gen_namezh.py   # NameZh.java（含 1.12 旧表与规则回退）
```

`Pinyin.java` 由拼音数据单独生成（见 `tools/`）。

### 4. 重新生成图标（可选）

```bash
python3 tools/gen_icon.py
ffmpeg -i icon-48.png -vf "scale=192:192:flags=neighbor" icon-192.png
```

## 目录结构

```
app/
  AndroidManifest.xml
  src/com/mcpack/converter/   源码
  res/mipmap-*/               图标
data/                         版本表、旧名映射、中文语言文件、拼音表
tools/
  gen_data.py                 生成 Java 数据类
  gen_icon.py                 生成图标
build.sh                      构建脚本
setup_toolchain.sh            下载构建工具链
```

## 数据来源

- 版本格式表、1.8.9 → 1.20.1 旧名映射：[Fast-Pack](https://github.com/LongCold-ColdEternity-Team/Fast-Pack)（GPL v3）
- 中文译名：[Minecraft 官方资源](https://www.minecraft.net/)（语言文件），经 [misode/mcmeta](https://github.com/misode/mcmeta) 分发；旧版名称来自 1.12 官方 `zh_CN.lang`
- 拼音数据：[mozillazg/pinyin-data](https://github.com/mozillazg/pinyin-data)

## 已知限制

- 输入只支持 ZIP（不支持 RAR、文件夹）
- 不做模型重建、GUI 图集拆分、实体 UV 重排
- 1.20.2+ 的 GUI 精灵拆分未实现（旧版 `icons.png` 图集在新版不生效）
- OptiFine 与 FabricSkyBoxes / Nuit 的天空格式互转未实现

## 许可证

GNU General Public License v3.0，见 [LICENSE](LICENSE)。
