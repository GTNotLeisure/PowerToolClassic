# PowerTool Classic

[English](README.md) | 简体中文

TeaCon [PowerTool](https://github.com/teaconmc/PowerTool) 的非官方 Minecraft 1.7.10 / GT New Horizons 移植版，提供世界内全息告示牌、NEI 配方展示板、机器状态展示板、物品展示板、图片展示板以及全息透视眼镜。

## 功能与使用方法

### 全息告示牌

将文字投影到世界中，放置者（及其 GregTech 队友）或管理员右键即可打开编辑界面。

- **全息告示牌**：多行悬浮文字，支持 `&` 颜色代码（如 `&e黄色 &l加粗`）以及自动刷新的动态变量：
  - `{online}` — 当前在线人数
  - `{player}` — 正在查看的玩家名
  - `{score:玩家:计分项}` — 计分板分数（玩家填 `*` 取最高分）
  - 支持调整对齐方式、阴影、底板、发光、双面显示和方向锁定。
- **超链接全息告示牌**：显示一段文字，其他玩家右键时会先弹出确认框，再在浏览器中打开 `http://` 或 `https://` 链接。
- **JSON 全息告示牌**：每行一段原版 JSON 文本（与 `/tellraw` 语法相同），支持 `hoverEvent`（准星对准时在下方显示）和 `clickEvent`。`run_command` 以点击者自身权限执行，默认仅允许管理员最后编辑过的告示牌执行命令（可在配置中调整或关闭）。
- **文字特效**（可选 GTNLLib）：普通和 JSON 告示牌支持 GTNLLib 的动画特效标记，写法是在文字前加 `&{特效}`：`&{er}彩虹`（exotic rainbow）、`&{ba}金色`（burnished auric）、`&{ba;#fc0;2}快速金色`（自定颜色、两倍速度）；`&r` 结束特效。特效在 `holographic_sign.textEffectDistance`（默认 32 格）内播放动画，超出距离后隐藏标记按普通文字显示。没有叫 `rainbow` 的特效；全部特效名见 GTNLLib 的 `TEXT_EFFECTS.md`。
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

实时投影指定机器的 **Waila** 状态信息或 **格雷科技扫描仪** 读数（未安装 Waila 时仅显示机器名称与坐标）。

- **放置并绑定**：**普通右键**方块以悬浮状态放置并自动绑定；手持展示板**潜行右键机器**，则直接贴在机器表面并完成绑定。使用 Matter Manipulator 将机器连同展示板一起搬迁时，绑定关系会自动保留。
- **重新绑定**：打开界面点击「重新绑定」，并在 30 秒内潜行右键目标机器。
- **按坐标绑定**：在界面中直接输入 X、Y、Z 坐标（由于会绕过领地保护，默认仅管理员可用）。
- 可在 **Waila** 与 **扫描仪** 内容模式间切换（扫描仪模式支持**隐藏通用行**），也可分别开关图标、名称、详情、模组名与高级信息。目标机器需位于同一维度且距离不超过 32 格（可配置）。

### 物品展示板

在世界中展示一个物品，还可以让它的完整提示框一直显示。

- **设置物品**：手持物品右键展示板（物品不会被消耗），或空手打开设置界面，从 NEI 拖入物品。
- **显示方式**：2D 图标、3D 模型（可以像掉落物一样上下浮动并旋转）或只显示提示框。提示框可以一直显示或只在看着展示板时显示，可以单独移动位置，也可以显示高级信息（类似 F3+H）。看着展示板时按住 Shift 可看到提示框的 Shift 页。装了 ChromaticTooltips 时，提示框使用它的样式。
- 物品展示板的提示框有自己的可视距离（`item_display.tooltipDistance`）。

### 图片展示板

把本地或网上的 PNG、JPG、GIF 动图展示给服务器上的所有人。

- **选择图片**：右键展示板。将 PNG、JPG 或 GIF 放入 `powertoolclassic/images`（可点击**打开文件夹**），或直接输入路径与 `http`/`https` 网址。网址既可设为链接（每位观看者各自下载，网站会看到其 IP），也可先在本地下载后上传副本。点击**上传**前，界面会预览处理后的像素尺寸、帧数和大约显存占用。
- **自动缩小**：图片在本地按服务器限制自动缩小（默认文件上限 2 MB、静态图最长边 1024 像素；动图最长边 512 像素、最多 150 帧、总像素约 400 万，超限时会均匀丢帧且保持原播放速度）。整数倍放大的像素画会自动还原为原尺寸。**像素化**预设（16、32、64、128、256 像素）作用于下次上传或使用链接，**硬边像素**开关用于像素画硬边采样。
- **性能**：仅处于视野内时加载；32 格以外（大尺寸展示板更远）只显示缩略图并暂停动图。下载过的图片缓存在磁盘（`powertoolclassic/image_cache`，默认 256 MB），显存默认上限 128 MB。
- **服务器管理**：`uploadMode` 和 `linkMode` 均支持 `off`、`ops`、`all`（默认 `all`），还可通过 `linkAllowedHosts` 限制域名以及在客户端开关 `loadOthersImages` / `loadLinkImages`。默认空间配额为每玩家 32 MB、全服 1 GB。管理员可用 `/ptc image list|where|delete|purge|ban|unban|banplayer|unbanplayer` 管理图片，所有操作记录于 `world/powertoolclassic/images/audit.log`。

### 贴面安装

所有展示板和告示牌都可以像覆盖板一样贴在方块表面：

- **贴面方式**：手持展示板**潜行右键**目标方块表面，或在已有展示板的设置界面中将「模式」切为「贴面」并选择贴附方向。
- **表现效果**：贴面后变为无碰撞薄板，**方向跟随**和**双面显示**不再生效。全息告示牌与配方展示板贴面时旋转按 90° 步进且禁用缩放与偏移；**物品、机器状态和图片展示板**贴面时仍可自由旋转、缩放（最长边不超过 16 格）与偏移，并可将**尺寸**设为**自动**或**固定**（4–256 像素，每格 16 像素，最大 16×16 格墙面大屏）。这三种还共用**背景不透明度**与悬浮**底座**开关。拆掉后方方块后，展示板仍留在原地不会掉落。
- **交互规则**：**普通右键**会穿透给后方方块（例如照常打开机器界面；若后方方块没有界面，则打开展示板设置）。随时可**空手潜行右键**打开展示板设置。超链接或 JSON 告示牌贴在带界面的方块上时，其他玩家需**潜行右键**触发链接或点击事件。

### 全息透视眼镜

手持或佩戴在头盔栏时，可隔墙透视所选类型方块的轮廓，方便找到隐藏的全息方块。

- **右键**：打开界面，勾选要透视的方块类型（PowerTool Classic 方块、隐形方块、命令方块、刷怪笼）。
- **潜行右键**：直接佩戴到头盔栏。

## 权限与配置

- 默认只有放置者、其 GregTech 队友和管理员可以编辑展示内容（`config/powertoolclassic.cfg` 中的 `placerCanEdit`）。服务端配置上限（缩放/偏移限制、告示牌行数与字数上限、图片限制）会在玩家登录时自动同步到客户端。
- 配置文件还支持开关合成配方、设置 JSON 告示牌命令权限、调整机器绑定距离与格雷科技主人校验，以及各类展示板的缩放/偏移上限。`image_display` 一节可设置上传权限、图片尺寸上限、空间配额、发送速度和客户端显存/缓存大小。
- 也可以在游戏内修改：模组列表中选中本模组，点击 Config。大多数设置点击“完成”后立即生效。
- 显示距离（`general.viewDistance`，默认 64 格）对所有告示牌和展示板统一生效：正常大小或更小的在 64 格处消失，放大的和贴面大屏最远到两倍；面板偏离方块的距离另外加上。物品展示板的提示框单独用 `item_display.tooltipDistance`（默认 24 格），规则相同。
- 清晰距离（`general.sharpDistance`，默认 16 格）：展示画面在这个距离内保持完全清晰，更远处平滑以免闪烁。

### 命令

`/ptc` 需要管理员权限（等级 2），也可以在服务器控制台执行。目前只有 `image` 一个子命令：

| 命令 | 作用 |
| --- | --- |
| `/ptc image list [玩家]` | 先显示总量，再列出占用最大的 10 张图片和最多 10 条链接（或指定玩家的） |
| `/ptc image where <哈希\|#编号\|链接>` | 列出最多 10 个正在显示该图片或链接的展示板 |
| `/ptc image delete <哈希>` | 删除图片，对应展示板显示「图片已移除」 |
| `/ptc image purge` | 删除所有没有展示板使用的图片 |
| `/ptc image ban <哈希\|#编号\|链接>` / `unban` | 删除图片或屏蔽链接，并且之后一直拒收 / 解除 |
| `/ptc image banplayer <玩家名>` / `unbanplayer` | 禁止玩家上传和设置图片 / 解除 |

哈希可以只输入开头 6 位以上。`#编号` 是 `list` 里显示的链接编号。玩家名只能是进过本服的玩家。

### 配置项一览

所有设置都在 `config/powertoolclassic.cfg`。标「客户端」的只在玩家自己的电脑上起作用，其余以服务器为准。

`general`

| 键 | 默认 | 范围 | 含义 |
| --- | --- | --- | --- |
| `placerCanEdit` | `true` | | 放置者及其 GregTech 队友可以编辑；管理员始终可以 |
| `viewDistance` | 64 | 16–256 | 正常大小的告示牌和展示板在多少格外不再显示；也是玩家离机器状态展示板多远还能收到数据 |
| `sharpDistance` | 16 | 0–64 | 客户端：展示画面在多少格内保持完全清晰 |
| `canvasMemoryMegabytes` | 128 | 16–2048 | 客户端：配方、状态、物品展示板画面的显存 |
| `enableCraftingRecipes` | `true` | | 是否添加合成配方（需重启游戏） |

每种展示板（`holographic_sign`、`recipe_display`、`machine_status`、`item_display`、`image_display`）都有：

| 键 | 默认 | 范围 | 含义 |
| --- | --- | --- | --- |
| `maxScale` | 4 | 0.25–300（告示牌 0–300） | 玩家能设置的最大缩放（1 = 原大小） |
| `maxOffset` | 4 | 0–300 | 每个方向的最大偏移（格） |

`holographic_sign`

| 键 | 默认 | 范围 | 含义 |
| --- | --- | --- | --- |
| `maxLines` | 10 | 1–64 | 一块告示牌的行数 |
| `maxLineLength` | 256 | 16–1024 | 每行字数（也用于超链接告示牌的文字） |
| `placeholderRefreshTicks` | 20 | 5–1200 | `{online}` 和 `{score:...}` 的刷新间隔（tick） |
| `allowClickCommands` | `true` | | JSON 告示牌的 `run_command` 是否执行 |
| `clickCommandsNeedOperatorEditor` | `true` | | 只有管理员最后编辑过的告示牌才执行命令 |
| `textEffectDistance` | 32 | 0–256 | 客户端：多少格内显示 GTNLLib 文字特效；0 为关闭 |
| `linkPrefix` | 空 | | 超链接告示牌文字前面加的文字（需重进世界） |

`machine_status`

| 键 | 默认 | 范围 | 含义 |
| --- | --- | --- | --- |
| `maxLinkDistance` | 32 | 1–256 | 展示板和机器之间的最大距离（格） |
| `refreshTicks` | 20 | 5–200 | 有人看着的展示板的数据刷新间隔（tick） |
| `maxCollectsPerTick` | 20 | 1–1000 | 服务器每 tick 最多读取几台机器 |
| `coordinateInput` | `ops` | `ops`、`all`、`off` | 谁可以按坐标绑定 |
| `gtOwnerOnly` | `false` | | 只有格雷科技机器的主人（和管理员）可以绑定它 |
| `providerBlacklist` | `squeek.wailaharvestability.` | | 状态面板上跳过的 Waila 提供者（按类名开头匹配） |

`item_display`

| 键 | 默认 | 范围 | 含义 |
| --- | --- | --- | --- |
| `tooltipDistance` | 24 | 4–256 | 客户端：正常大小的物品展示板的提示框在多少格外不再显示 |

`image_display`

| 键 | 默认 | 范围 | 含义 |
| --- | --- | --- | --- |
| `uploadMode` | `all` | `off`、`ops`、`all` | 谁可以上传新图片 |
| `linkMode` | `all` | `off`、`ops`、`all` | 谁可以用网址链接设置图片 |
| `linkAllowedHosts` | 空 | | 允许的链接域名（含子域名）；留空表示任何公网网站。指向本机或局域网的链接一律拒绝，除非域名在此列出 |
| `maxFileMegabytes` | 2 | 1–8 | 保存的图片文件上限（MB） |
| `maxStaticSide` | 1024 | 64–2048 | 静态图最长边（像素） |
| `maxAnimatedSide` | 512 | 32–2048 | 动图最长边（像素） |
| `maxFrames` | 150 | 2–1000 | 动图最多保留的帧数 |
| `maxAnimatedPixels` | 4000000 | 65536–16777216 | 一张动图的 帧数 × 宽 × 高 |
| `playerQuotaMegabytes` | 32 | 1–65536 | 每位玩家的图片空间（MB） |
| `serverQuotaMegabytes` | 1024 | 1–1048576 | 整个世界的图片空间（MB） |
| `playerSendKilobytes` | 16 | 1–4096 | 每 tick 发给一位玩家的图片数据（KB） |
| `serverSendKilobytes` | 128 | 1–65536 | 每 tick 发给所有玩家的图片数据合计（KB） |
| `unusedDeleteHours` | 72 | 1–87600 | 没有展示板显示的图片多少小时后删除 |
| `videoMemoryMegabytes` | 128 | 16–2048 | 客户端：图片展示板的显存 |
| `diskCacheMegabytes` | 256 | 16–65536 | 客户端：下载过的图片在硬盘上的缓存（MB） |
| `fullImageDistance` | 32 | 4–256 | 客户端：多少格内加载完整图片并播放动图（大的展示板最远到两倍） |
| `loadOthersImages` | `true` | | 客户端：关闭后不显示其他玩家上传的图片 |
| `loadLinkImages` | `true` | | 客户端：关闭后不下载链接图片 |

客户端和服务器的图片上限不一致时，上传按更严格的一边处理。

### 从 0.1.2 升级

- 告示牌的配置分类由 `signs` 改名为 `holographic_sign`，`placeholderInterval` 改名为 `placeholderRefreshTicks`。旧配置文件会在启动时自动迁移，原有数值保留。
- 原来配方展示板、机器状态展示板各自的 `viewDistance` 合并为通用的 `general.viewDistance`，旧值不会迁移。调整过这几项的服主请在升级后重新设置。

## 前置与联动

- **必需前置**：Minecraft 1.7.10 (Forge)、[ModularUI2](https://github.com/GTNewHorizons/ModularUI2)、[GTNHLib](https://github.com/GTNewHorizons/GTNHLib)
- **可选联动**：
  - [NotEnoughItems (GTNH)](https://github.com/GTNewHorizons/NotEnoughItems) — 配方展示板所需
  - [Waila (GTNH)](https://github.com/GTNewHorizons/waila) — 为机器状态展示板提供详细信息
  - [GuideNH](https://github.com/GTNewHorizons/GuideNH) — 内置中英文游戏内说明书
  - [GregTech 5 Unofficial](https://github.com/GTNewHorizons/GT5-Unofficial) — 队友编辑权限、扫描仪信息与可选的机器主人绑定校验
  - [GTNLLib](https://github.com/GTNotLeisure/GTNLLib) — 全息告示牌上的文字特效，例如 `&{er}`（在 `holographic_sign.textEffectDistance` 内，默认 32 格）
  - [ChromaticTooltips](https://github.com/slprime/ChromaticTooltips) — 物品展示板的提示框使用它的样式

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
