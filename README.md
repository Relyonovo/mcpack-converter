# 材质包转换器（MC Pack Converter）

> **注意：本文档由 AI 生成，未经人工审查。**

Android 平台的 Minecraft Java 版资源包处理工具，提供跨版本转换、多包合并与像素编辑功能。

纯 Java 实现，构建过程不依赖 Gradle 与 Android Studio。APK 体积约 377 KB。

## 功能

### 跨版本转换

支持 1.7.10 至 26.4 共 80 个版本。选定目标版本后，自动执行以下处理：

| 项目 | 说明 |
|---|---|
| 格式号 | 重写 `pack_format`；目标为 1.21.9 及以上时同时处理 `min_format` / `max_format` |
| 目录结构 | 处理 1.13 前后的目录变更：`textures/blocks` ↔ `block`、`items` ↔ `item`、`textures/font` ↔ `font` |
| 纹理文件名 | 应用 310 条方块名与 227 条物品名的 1.12 → 1.13 映射 |
| 命名冲突 | 多个源文件映射至同一目标路径时保留原生文件名，其余跳过 |
| 动画元数据 | `.png.mcmeta` 随对应纹理同步改名 |
| 引用关系 | 同步修改模型与方块状态 JSON 中的纹理引用 |
| 天空资源 | 处理 1.21.9 前后的 `celestial/sun`、8 张月相图与 `moon_phases.png` 之间的结构差异 |
| 天空格式 | OptiFine、FabricSkyBoxes、Nuit 三种六面天空盒格式互转 |
| GUI 图集 | 目标为 1.20.2 及以上时，将 `icons.png` 等图集拆分为 88 个精灵；反向时合并回图集，使用原版图集作为底图 |
| 高清比例 | GUI 精灵拆分与合并均按实际像素比例处理，支持 128x 等高清资源包 |
| 旧版纹理 | 马、蝙蝠、村民交易界面、恼鬼、潮涌核心的纹理在版本跨度较大时替换为原版纹理 |
| 附魔光效 | 目标为 1.13 之前时，把 1.16+ 的 `enchanted_glint_*` 补写为旧名 `enchanted_item_glint.png`（含 `.mcmeta`） |
| 钓鱼浮标 | 目标为 1.7.10 / 1.8.9 时，把 1.14+ 的 `entity/fishing_hook.png` 缩放后贴入粒子图集 `particles.png` 的 (1,2) 格，其余像素不变 |
| 空缺精灵 | 旧图集中不存在的图标不生成对应精灵，避免覆盖原版内容 |
| 着色器 | `shaders/` 目录整体保留，不参与路径迁移与内容修改 |
| 目录前缀 | 识别并剥离资源包外层多余目录 |
| 保护包修复 | 自动识别并修复"文件名混淆"型保护包：本地头大小写混搭、中央目录偏移错乱、PNG chunk CRC 与 zlib Adler-32 被改坏、调色板格式转换 |

### 资源包合并

- 支持添加多个资源包，并指定其中一个作为底包
- 树状结构浏览：分类 → 子类 → 文件；分类含方块、物品、实体、GUI、准星、粒子、环境、字体、语言、模型、方块状态、音效、着色器、OptiFine 与其他
- 任意节点可通过 `＋` 加入合成台；合成台内容按路径覆盖底包
- 支持从不同资源包分别选取纹理并合并输出
- 输出可自定义名称、描述、目标版本与封面 `pack.png`
- 目标版本与底包不一致时，合并后自动执行一次跨版本转换

### 像素编辑

在合并界面点击任意贴图后进入编辑：

- 工具：画笔（1–8 像素）、橡皮、油漆桶、吸管、魔棒、矩形选区
- 区域限制：存在选区时，绘制、填充与调色仅作用于选区内
- 调色：亮度、对比度、饱和度调整，支持选区范围
- 动画帧：读取同名 `.mcmeta`，按帧高拆分显示，编辑仅作用于当前帧
- 撤销与重做：20 步历史
- 视图：双指缩放 0.5×–64×、平移、8× 以上显示像素网格
- 颜色：全色选择器（色相条 + 饱和度/明度方块）、常用色网格、十六进制色值输入

### 资源浏览

- 资源树显示缩略图，支持点击查看大图（自动降采样）
- 中文名称由官方语言文件、旧版语言文件与规则回退共同生成；1.8.9 与 1.12.2 的官方纹理未翻译数为 0
- 搜索支持中文名、英文 ID、拼音首字母与容错匹配，例如 `zsj` 匹配钻石剑、`st` 匹配石头、`准心` 匹配准星

### 界面

- 深色主题，主色 `#1B5E8C`
- 主界面与合并界面的目标版本均提供常用版本快捷按钮
- 关于页：版本信息、检查更新（GitHub Release，支持 gh-proxy 镜像下载）、功能简介、开源仓库入口与免责声明
- 应用内更新：检查到新版本后可下载并拉起系统安装器，未授予安装权限时引导设置
- 运行日志：记录转换、缝合、编辑与保护包修复过程，支持查看、复制与系统分享

## 安装

从 [Releases](https://github.com/Relyonovo/mcpack-converter/releases) 下载 APK 安装，要求 Android 10（API 29）及以上。

## 构建

构建在 Termux 中通过命令行完成，不需要完整 Android SDK，不需要 Gradle。

```bash
bash setup_toolchain.sh   # 下载 aapt2、JDK 17、d8、apksigner、android.jar
bash build.sh             # 产物位于 build/app.apk
```

若软件包版本号过期导致 404，可在 <https://ftp.fau.de/termux/termux-main/pool/main/> 查询新版本号并修改脚本。

### 重新生成数据类

```bash
python3 tools/gen_data.py     # 生成 Versions.java 与 NameMaps.java
python3 tools/gen_namezh.py   # 生成 NameZh.java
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
  tool_compare_tex.py         对比两个版本官方 jar 的纹理尺寸差异
build.sh                      构建脚本
setup_toolchain.sh            下载构建工具链
```

## 数据来源

- 版本格式表、1.8.9 至 1.20.1 旧名映射、GUI 图集布局：[Fast-Pack](https://github.com/LongCold-ColdEternity-Team/Fast-Pack)（GPL v3）
- 中文译名：Minecraft 官方语言文件（最新版本、1.12、1.8.9），经 [misode/mcmeta](https://github.com/misode/mcmeta) 分发
- 拼音数据：[mozillazg/pinyin-data](https://github.com/mozillazg/pinyin-data)
- 原版纹理底图：Mojang 官方客户端 jar

## 已知限制

- 输入仅支持 ZIP 格式，不支持 RAR 与文件夹
- 旧版马、蝙蝠、村民交易界面、恼鬼、潮涌核心的纹理会被替换为原版纹理。上述纹理在对应版本发生重排或尺寸变更（如马纹理由 128×128 改为 64×64），旧布局无法直接转换，自定义内容会丢失
- 不进行模型重建；经实测，1.8.9 与 1.13.2 的官方箱子纹理完全一致，无需重排
- 船、床、旗帜与盾牌尚未实现旧版转换
- 单图天空（如 `sky1.png`）不参与转换，其投影方式与六面天空盒不同
- 字体图集扩展与标题 logo 的尺寸变更不处理，不影响显示
- 保护包中被作者删除数据的文件无法恢复（目录条目存在但数据不在包内）

## 许可证

GNU General Public License v3.0，详见 [LICENSE](LICENSE)。

---

**本文档由 AI 生成，未经人工审查。**
