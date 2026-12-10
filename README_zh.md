# PowerTool Classic

[English](README.md) | 简体中文

TeaCon [PowerTool](https://github.com/teaconmc/PowerTool) 的非官方 Minecraft 1.7.10 / GT New Horizons 移植版，提供世界内全息告示牌、NEI 配方展示板、机器状态展示板以及全息透视眼镜。

## 功能与使用方法

### 全息告示牌

将文字投影到世界中，放置者（或管理员）右键即可打开编辑界面。

- **全息告示牌**：多行悬浮文字，支持 `&` 颜色代码（如 `&e黄色 &l加粗`）以及自动刷新的动态变量：
  - `{online}` — 当前在线人数
  - `{player}` — 正在查看的玩家名
  - `{score:玩家:计分项}` — 计分板分数（玩家填 `*` 取最高分）
  - 支持调整对齐方式、阴影、底板、发光、双面显示和方向锁定。
- **超链接全息告示牌**：显示一段文字，其他玩家右键时会先弹出确认框，再在浏览器中打开 `http://` 或 `https://` 链接。
- **JSON 全息告示牌**：每行一段原版 JSON 文本（与 `/tellraw` 语法相同），支持 `hoverEvent`（准星对准时在下方显示）和 `clickEvent`。`run_command` 以点击者自身权限执行，默认仅允许管理员最后编辑过的告示牌执行命令（可在配置中调整或关闭）。
- **触发自己的告示牌**：悬浮状态下**潜行右键**即可触发；贴面状态下潜行右键会打开编辑界面。

### 配方展示板

将一条 NEI 配方按书签悬停预览样式投影到世界中（需要安装 NEI）。

1. 放置展示板并右键打开设置界面。
2. 在该界面（或从中打开的 NEI 配方页）中，给目标配方加书签。
3. 展示板会自动显示最新加入书签的那条配方。

- 准星对准展示板上的物品可查看提示信息。
- 对准物品**右键**可在 NEI 中查配方，**潜行右键**查用途（物品提示与右键查配方均可在界面中开关）。
- 若原配方后续被删除或改动而无法加载，展示板会回退显示其产物，并提示找不到该配方。

### 机器状态展示板

实时投影指定机器的 Waila 状态信息（未安装 Waila 时仅显示机器名称与坐标）。

- **贴面绑定（最快捷）**：手持展示板**潜行右键机器**，展示板会贴在机器表面并自动绑定。使用 Matter Manipulator 将机器连同展示板一起搬迁时，绑定关系会自动保留。
- **重新绑定**：悬浮放置后，打开界面点击「重新绑定」，并在 30 秒内潜行右键目标机器。
- **按坐标绑定**：在界面中直接输入 X、Y、Z 坐标（由于会绕过领地保护，默认仅管理员可用）。
- 可分别开关图标、名称、详情、模组名与高级信息。目标机器需位于同一维度且距离不超过 32 格（可配置）。

### 贴面安装

以上三种展示板都可以像覆盖板一样贴在方块表面：

- **贴面方式**：手持展示板**潜行右键**目标方块表面，或在已有展示板的设置界面中将「模式」切为「贴面」并选择贴附方向。
- **表现效果**：贴面后变为无碰撞薄板，画面铺满整面，旋转按 90° 步进（缩放、偏移、跟随玩家、双面显示不再生效）。拆掉后方方块后，展示板仍会留在原地，不会掉落。
- **交互规则**：**普通右键**会穿透给后方方块（例如照常打开机器界面；若后方方块没有界面，则打开展示板设置）。随时可**空手潜行右键**打开展示板设置。超链接或 JSON 告示牌贴在带界面的方块上时，其他玩家需**潜行右键**触发链接或点击事件。

### 全息透视眼镜

手持或佩戴在头盔栏时，可隔墙透视所选类型方块的轮廓，方便找到隐藏的全息方块。

- **右键**：打开界面，勾选要透视的方块类型（PowerTool Classic 方块、隐形方块、命令方块、刷怪笼）。
- **潜行右键**：直接佩戴到头盔栏。

## 权限与配置

- 默认只有放置者和管理员可以编辑展示内容（`config/powertoolclassic.cfg` 中的 `placerCanEdit`）。
- 配置文件还支持开关合成配方、设置 JSON 告示牌命令权限、调整机器绑定距离与格雷科技主人校验，以及各类展示板的缩放/偏移上限。
- 也可以在游戏内修改：模组列表中选中本模组，点击 Config。大多数设置点击“完成”后立即生效。
- 显示距离（`general.viewDistance`，默认 64 格）对所有告示牌和展示板统一生效：正常大小或更小的在 64 格处消失，放大的和贴面大屏最远到两倍；面板偏离方块的距离另外加上。物品展示板的提示框单独用 `item_display.tooltipDistance`（默认 24 格），规则相同。
- 清晰距离（`general.sharpDistance`，默认 16 格）：展示画面在这个距离内保持完全清晰，更远处平滑以免闪烁。

### 从 0.1.2 升级

- 告示牌的配置分类由 `signs` 改名为 `holographic_sign`，`placeholderInterval` 改名为 `placeholderRefreshTicks`。旧配置文件会在启动时自动迁移，原有数值保留。
- 原来配方展示板、机器状态展示板、物品展示板各自的 `viewDistance` 合并为通用的 `general.viewDistance`，旧值不会迁移。调整过这几项的服主请在升级后重新设置。

## 前置与联动

- **必需前置**：Minecraft 1.7.10 (Forge)、[ModularUI2](https://github.com/GTNewHorizons/ModularUI2)、[GTNHLib](https://github.com/GTNewHorizons/GTNHLib)
- **可选联动**：
  - [NotEnoughItems (GTNH)](https://github.com/GTNewHorizons/NotEnoughItems) — 配方展示板所需
  - [Waila (GTNH)](https://github.com/GTNewHorizons/waila) — 为机器状态展示板提供详细信息
  - [GuideNH](https://github.com/GTNewHorizons/GuideNH) — 内置中英文游戏内说明书
  - [GregTech 5 Unofficial](https://github.com/GTNewHorizons/GT5-Unofficial) — 可选的机器主人绑定校验

## 构建

```bash
./gradlew build
./gradlew test
```

## 致谢与许可

PowerTool Classic 是基于 TeaCon 团队（IzzelAliz、3TUSK、xkball）的 [PowerTool](https://github.com/teaconmc/PowerTool)（GPL-3.0 协议）移植的非官方 1.7.10 版本。全息告示牌与配方展示功能自 2026-12-08 起从 PowerTool 的 Minecraft 26.1 NeoForge 源码移植并适配至 Minecraft 1.7.10。

- 配方展示板贴图（`textures/blocks/recipe_display.png`）来自 PowerTool 中 xkball 绘制的 `jei_recipe_display_block.png`，按 GPL-3.0 协议原样使用。
- 全息告示牌贴图（`textures/blocks/holographic_sign.png`、`holographic_hyperlink.png`、`holographic_json.png`）来自 PowerTool 中 Zoshsgahdnkc 与 MalayP 贡献的同名贴图，按 GPL-3.0 协议原样使用。PowerTool 中部分全息告示牌代码源自 ModFest 团队的 [GlowCase](https://github.com/ModFest/glowcase)（CC0-1.0），移植文件保留了相关声明。
- 全息透视眼镜贴图（`textures/items/examine_holo_glass.png`）来自 PowerTool 中 MalayP 贡献的同名贴图，按 GPL-3.0 协议原样使用；其物品、界面与轮廓渲染代码移植自 PowerTool 中 xkball 的实现。

PowerTool Classic 以 GNU General Public License v3.0 协议发布，详见 [LICENSE](LICENSE)。