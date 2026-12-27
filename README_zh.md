# PowerTool Classic

![PowerTool Classic 宣传图：把信息投影到世界里，适用于 Minecraft 1.7.10 / GTNH。游戏画面里有一台工业高炉，周围是悬浮文字牌、配方展示板，以及物品、机器状态和图片展示板。](docs/images/banner_zh.png)

[English](README.md) | 简体中文

**PowerTool Classic** 是 TeaCon 团队 [PowerTool](https://github.com/teaconmc/PowerTool) 模组的非官方 Minecraft 1.7.10 / GT New Horizons（GTNH）移植版。它提供多种世界内全息展示工具，方便在基地中展示文字说明、NEI 配方、机器实时状态、物品详情与自定义图片，并附带用于查找隐藏方块的透视眼镜。

## 内容一览

| 方块 / 物品 | 用途 |
| --- | --- |
| **全息告示牌**（普通 / 超链接 / JSON） | 在世界中投影悬浮文字、可点击网页链接或可交互 JSON 文本 |
| **配方展示板** | 将 NEI 配方投影到世界中，支持直接查看物品提示与反查配方 |
| **机器状态展示板** | 实时显示机器的 Waila 信息或格雷科技扫描仪读数 |
| **物品展示板** | 展示物品的 2D 图标或 3D 模型，并可常驻显示完整提示框 |
| **图片展示板** | 展示本地或网络上的 PNG、JPG 与 GIF 动图，全服玩家可见 |
| **全息透视眼镜** | 隔墙高亮显示全息方块、隐形方块、命令方块和刷怪笼的轮廓 |

![硅锭产线：标题告示牌、流程图、配方面板、两块机器状态面板和悬浮的硅锭](docs/images/overview_zh.png)

*用告示牌、图片、配方、机器状态和物品展示板布置的一条硅锭产线。图中打开了**底座**和**光束**，这两项默认关闭。*

---

## 功能与使用

![三块空展示板的底座上方分别显示宝石、齿轮加文字行和画框图标](docs/images/display_icons_zh.png)

*还没设置内容的展示板会显示对应类型的图标：物品、机器状态、图片。*

**底座与光束**：悬浮的物品、机器状态和图片展示板，没有内容时会显示底座和图标；设置内容后，默认只显示内容。想保留底座，在设置界面打开**底座**；底座打开后，还可以打开**光束**，让一道光从底座升到内容下方。两个开关分别设置，但光束要有底座才会显示。贴面安装时两者都不显示。

![三个相同的机器方块模型同步浮动并旋转：一个只有模型，一个下方有底座，一个下方有底座和光束](docs/images/base_and_beam.gif)

*从左到右：只有内容（默认）、只有底座、底座加光束。*

**朝向**：悬浮的展示板和全息告示牌可以在设置界面把**方向**设为**跟随玩家**或**锁定**。跟随时，每位玩家看到的内容都会转向自己；锁定时可以自己调旋转角度，并开启双面显示。配方展示板默认锁定，其他默认跟随玩家。贴面安装时不跟随；正在悬浮旋转的 3D 模型会自己转动，不朝向玩家。

![两块显示笑脸的图片展示板：绕着它们走时，左边一直正对观看者，右边保持不动](docs/images/follow_player.gif)

*左边跟随玩家，右边锁定。绕着走时，只有左边的内容一直正对你。*

### 全息告示牌

将文字直接投影到世界中。默认情况下，放置者、其 GregTech 队友及服务器管理员右键告示牌即可打开编辑界面。

![箱子与熔炉、信标、书架上方的全息告示牌](docs/images/signs_zh.png)

*从左到右：带实时在线人数的普通告示牌、点击即可传送的 JSON 告示牌、超链接告示牌。*

![告示牌编辑界面，旁边是正在编辑的告示牌](docs/images/sign_editor_zh.png)

*普通告示牌的编辑界面，文字里用了多种[变量](#告示牌变量)，右侧就是正在编辑的告示牌。*

- **普通全息告示牌**
  - 支持多行悬浮文字与 `&` 颜色代码（例如 `&e黄色 &l加粗`）。
  - 支持自动刷新的[动态变量](#告示牌变量)，例如 `{online}`、`{tps}`、`{redstone:运行中:停机}`。
  - 可自定义对齐方式、文字阴影、背景底板、发光效果、双面显示与方向锁定。
- **超链接全息告示牌**
  - 展示一段自定义文字，同样支持变量。其他玩家右键时，会先弹出安全确认框，确认后在浏览器中打开对应的 `http://` 或 `https://` 链接。
- **JSON 全息告示牌**
  - 每行支持一条原版 JSON 文本组件（语法与 `/tellraw` 一致）。
  - 支持 `hoverEvent`（准星对准告示牌时在下方显示悬停提示）和 `clickEvent`。
  - `run_command` 始终以点击玩家自身的权限执行；出于安全考虑，默认仅允许内容最后由管理员修改的告示牌执行命令（可在配置中调整）。管理员只打开查看或只改样式不算批准；批准后其他玩家改动任何一处，批准即失效。
- **动画文字特效**（需安装可选模组 GTNLLib）
  - 普通告示牌和 JSON 告示牌均支持 GTNLLib 的文字特效，写法是在文字前加上 `&{特效名}`，使用 `&r` 结束特效。
  - 示例：`&{er}彩虹`（exotic rainbow）、`&{ba}金色`（burnished auric）、`&{ba;#fc0;2}快速金色`（自定义颜色、两倍速度）。
  - 特效在 `holographic_sign.textEffectDistance`（默认 32 格）内播放动画；超出距离或未安装 GTNLLib 时，特效标记会自动隐藏并按普通文字渲染。
  - 注意：特效列表中并没有名为 `rainbow` 的特效，完整名称与参数请参阅 GTNLLib 的 `TEXT_EFFECTS.md`。
- **测试自己的告示牌**
  - 悬浮状态下，放置者**潜行 + 右键**即可触发自己的超链接或点击事件；贴面状态下，潜行 + 右键用于打开编辑界面。

#### 告示牌变量

三种告示牌都支持以下变量。编辑界面的**插入变量…**按钮会列出全部变量，点击即可插入。变量名区分大小写。

| 变量 | 显示内容 |
| --- | --- |
| `{player}` | 正在查看告示牌的玩家名 |
| `{online}`、`{maxPlayers}` | 在线人数与人数上限，如 `{online}/{maxPlayers}` 显示 `3/20` |
| `{score:玩家:计分项}` | 计分板数值（玩家位置填 `*` 时显示该项最高分） |
| `{worldTime}`、`{day}` | 告示牌所在维度的时间（`07:30`）与天数 |
| `{time}`、`{date}` | 服务器的现实时间与日期 |
| `{redstone}` | 告示牌处的红石信号强度，0–15 |
| `{redstone:运行中:停机}` | 有红石信号时显示前一段，没有时显示后一段 |
| `{lastSeen:玩家}` | 该玩家上次在线是多久前，如 `3天4小时前`，在线时显示 `在线`（需 ServerUtilities） |
| `{playtime:玩家}`、`{activeTime:玩家}` | 该玩家的游玩时间，以及不含挂机的游玩时间（需 ServerUtilities） |
| `{wirelessEU}` | 放置者的格雷无线电网存量 |
| `{pollution}` | 所在区块的格雷污染 |
| `{tps}`、`{mspt}` | 服务器每秒运行的 tick 数，以及每 tick 耗时（毫秒） |
| `{uptime}` | 服务器已运行多久 |
| `{restart}` | 距离自动重启还有多久（需 ServerUtilities） |

- `{redstone}` 检测告示牌周围的方块，和红石灯一样。
- `{wirelessEU}` 只显示放置者的无线电网：有队伍时是队伍共用的存量，没有队伍时是个人存量。所有能看到牌子的人都能看到，也不能指定其他玩家。
- `{lastSeen}`、`{playtime}`、`{activeTime}` 按放置者的 ServerUtilities 排行榜权限显示。`{lastSeen}` 只计算服务器运行的时间；默认连续 5 分钟没有操作算挂机。
- 不认识的变量名原样显示；参数写错或没有这个玩家时显示 `?`；暂时没有数据（例如没装对应模组）时显示 `-`。
- 紧跟在 `&` 后面的花括号是文字特效，所以 `&{time}` 不会被当成变量。

---

### 配方展示板

以 NEI 书签预览的样式，将一条配方直接投影到世界中（需要安装 NEI）。

![悬浮在世界中的信标合成配方和工业高炉配方](docs/images/recipe_display_zh.png)

*一条合成配方和一条格雷科技配方。准星对准热硅锭时会显示它的提示框。*

**绑定步骤：**

1. 放置配方展示板，右键打开设置界面。
2. 在该界面（或从界面中打开的 NEI 配方页）中，将目标配方加入 NEI 书签。
3. 展示板会自动捕获并显示最新加入书签的配方。

**交互与容错：**

- 将准星对准展示板上的任意物品即可查看提示框。
- 对准物品**右键**可在 NEI 中查询合成配方，**潜行 + 右键**可查询用途（物品提示与右键查配方均可在界面中单独关闭）。
- 若日后整合包更新导致原配方被移除或改动，展示板会回退显示已保存的产物图标，并附带“配方丢失”提示。

---

### 机器状态展示板

在世界中实时显示机器的 **Waila** 信息或 **格雷科技扫描仪** 读数（未安装 Waila 时，仅显示机器名称与坐标）。目标机器须位于同一维度且距离不超过 32 格（可在配置中修改）。

![运行中的工业高炉，两侧各有一块状态面板](docs/images/machine_status_zh.png)

*同一台工业高炉的 **Waila** 模式（左）和**扫描仪**模式（右）。*

**绑定方式：**

- **放置时自动绑定**：手持展示板**普通右键**方块，会以悬浮状态放置并绑定到该方块；**潜行 + 右键**方块表面，则直接贴面安装并完成绑定。
- **整体搬迁保留绑定**：使用 Matter Manipulator 将机器连同贴在上面的展示板一起搬迁时，绑定关系会自动保留。
- **重新绑定**：打开展示板界面点击**重新绑定**，随后在 30 秒内**潜行 + 右键**目标机器即可切换目标。
- **按坐标绑定**：在界面中直接输入 X、Y、Z 坐标（因该方式会绕过领地保护，默认仅管理员可用）。

**显示选项：**

- 可在 **Waila** 与 **扫描仪** 两种数据源之间切换；扫描仪模式提供**隐藏通用行**开关，用于过滤同类机器都会输出的常规信息。
- 可分别控制图标、名称、详细信息、所属模组名以及高级信息的显示。

---

### 物品展示板

在世界中展示任意物品，并可选择让该物品的完整提示框常驻显示。

![带提示框的附魔钻石镐、上下浮动并旋转的机器方块 3D 模型、钻石剑的提示框](docs/images/item_display_zh.gif)

*从左到右：2D 图标加提示框、上下浮动并旋转的 3D 模型、仅显示提示框。*

- **设置物品**：手持物品右键展示板即可展示（不会消耗物品，仅保存一份副本）；也可空手打开设置界面，直接从 NEI 拖入物品。
- **展示样式**：支持 **2D 图标**、**3D 模型**（可开启类似掉落物的上下浮动与旋转效果），或**仅显示提示框**。
- **提示框设置**：
  - 可设为**始终显示**或**仅在注视展示板时显示**，并支持单独微调位置与开启高级信息（类似 `F3+H`）。
  - 注视展示板时按住 `Shift`，可查看提示框的 Shift 详情页。
  - 若安装了 **ChromaticTooltips**，提示框会自动采用其外观样式。
  - 提示框拥有独立的可视距离设置（`item_display.tooltipDistance`，默认 24 格）。

---

### 图片展示板

将本地或网络上的 PNG、JPG 与 GIF 动图投影到世界中，服务器上的所有玩家均可看到。

![悬浮在展示板底座上方的两张静态图片和一个旋转的像素地球](docs/images/image_display.gif)

*两张静态图和一张 GIF 动图。*

- **导入图片**
  - 右键展示板打开界面，点击**打开文件夹**可将图片放入游戏目录下的 `powertoolclassic/images`，也可以直接输入本地文件路径或 `http://` / `https://` 网址。
  - 对于网络图片，可选择**使用链接**（服务器只保存网址，每位观看者各自下载；注意目标网站会看到观看者的 IP 地址），或选择**上传副本**（先下载到本地处理后再上传至服务器）。
  - 点击**上传**前，界面会预览处理后的分辨率、帧数及预估显存占用。
- **自动压缩与像素画优化**
  - 图片在上传前会自动于本地压缩至符合服务器限制（默认单文件上限 2 MB；静态图最长边 1024 像素；动图最长边 512 像素、最多 150 帧、总像素约 400 万，超限时均匀抽帧并保持原播放速度）。
  - 整数倍放大的像素画会自动识别并还原为原始分辨率。
  - 提供**像素化**预设（16 / 32 / 64 / 128 / 256 像素，应用于下次上传或链接）以及**硬边像素**开关（关闭平滑模糊，保持清晰像素边缘）。
- **加载与性能控制**
  - 仅在展示板进入视野时加载；超出 32 格（大尺寸展示板距离更远）时自动降级为缩略图并暂停动图播放。
  - 已下载的图片会缓存在本地磁盘 `powertoolclassic/image_cache`（默认上限 256 MB），避免重复拉取；客户端显存默认上限为 128 MB。
- **服务器管控与隐私**
  - 服主可通过 `uploadMode` 和 `linkMode` 分别将上传与链接权限设为 `off`（关闭）、`ops`（仅管理员）或 `all`（所有人，默认）。
  - 支持通过 `linkAllowedHosts` 限制允许的域名白名单；玩家也可在客户端自行关闭 `loadOthersImages`（不看他人上传的图片）或 `loadLinkImages`（不下载外链图片）。
  - 默认存储配额为每名玩家 32 MB、全服 1 GB。管理员可通过 `/ptc image` 系列命令进行管理，所有变更操作均记录在 `world/powertoolclassic/images/audit.log`。

---

### 贴面安装

本模组的所有展示板与全息告示牌均可像覆盖板一样平贴在任意方块表面。

![墙上的流程图、工业高炉正面的状态面板，以及贴在两个箱子和工作台上的告示牌、物品和配方](docs/images/mounted_zh.png)

*图片铺成墙面大屏，机器状态贴在工业高炉正面，告示牌、配方和物品贴在箱子与工作台上。*

- **安装方法**：手持展示板**潜行 + 右键**目标方块表面，或在已有展示板的设置界面中将**模式**切换为**贴面**并选择贴附方向。
- **外观与能力差异**
  - 贴面后变为无碰撞体积的薄板，**跟随玩家朝向**和**双面显示**自动禁用；拆掉后方方块后，展示板仍会留在原地不会掉落。
  - **全息告示牌与配方展示板**：旋转固定按 90° 步进，不支持缩放与偏移。
  - **物品、机器状态与图片展示板**：仍保留自由旋转、缩放（最长边不超过 16 格）与偏移调节，并可在**自动尺寸**与**固定尺寸**（4–256 像素，每格 16 像素，最大支持 16×16 格墙面大屏）之间切换；这三种展示板还共用**背景不透明度**设置。
- **交互规则**
  - **普通右键**会穿透到后方方块（例如照常打开机器 GUI；若后方方块没有界面，则打开展示板设置）。
  - **空手潜行 + 右键**始终打开展示板设置界面。
  - 超链接或 JSON 告示牌贴在带界面的方块上时，其他玩家需**潜行 + 右键**才能触发链接或点击事件。

---

### 全息透视眼镜

手持或佩戴在头盔栏时，可隔墙高亮显示选定类型方块的轮廓，便于快速定位隐藏的全息方块。

![同一面墙不戴与戴上眼镜的对比，戴上后隐藏方块显示浅蓝色轮廓](docs/images/examine_glass.png)

*同一位置不戴眼镜（左）和戴上眼镜（右）的对比。*

- **右键**：打开筛选界面，自由勾选需要透视的方块类型（PowerTool Classic 方块、隐形方块、命令方块、刷怪笼）。
- **潜行 + 右键**：直接装备到头盔栏。

---

## 权限、视距与配置

- **编辑权限**：默认仅放置者、其 GregTech 队友和管理员可以编辑展示板（由 `config/powertoolclassic.cfg` 中的 `placerCanEdit` 控制）。服务端的各项上限（缩放/偏移限制、告示牌行数与长度、图片限制）会在玩家登录时自动同步至客户端。
- **游戏内修改配置**：在主菜单或暂停界面的模组列表中选中 **PowerTool Classic** 并点击 **Config** 即可调整。绝大多数选项在点击“完成”后立即生效。
- **显示距离**：`general.viewDistance`（默认 64 格）对所有告示牌和展示板统一生效——标准及更小尺寸的面板在 64 格处隐藏，放大或大尺寸贴面屏最远可达两倍距离，面板自身的偏移距离会额外叠加计算。物品展示板提示框的 `item_display.tooltipDistance`（默认 24 格）遵循相同规则。
- **清晰距离**：`general.sharpDistance`（默认 16 格）决定了展示画面在多近的范围内保持完全锐利，超出该距离后会自动平滑过渡，以减少远处观看时的画面闪烁。

### 管理员命令

`/ptc` 命令需要管理员权限（权限等级 2），也可在服务器控制台直接执行。当前提供 `image` 子命令用于管理图片展示板资源：

| 命令 | 说明 |
| --- | --- |
| `/ptc image list [玩家]` | 显示存储总量，并列出占用最大的 10 张图片和最多 10 条链接（指定玩家时仅查看该玩家） |
| `/ptc image where <哈希\|#编号\|链接>` | 查找正在使用该图片或链接的展示板位置（最多列出 10 个） |
| `/ptc image delete <哈希>` | 删除指定图片，所有引用该图片的展示板将显示“图片已移除” |
| `/ptc image purge` | 立即清理所有未被任何展示板使用的冗余图片和图片链接 |
| `/ptc image ban <哈希\|#编号\|链接>` / `unban` | 删除图片或屏蔽指定链接，并永久拒绝再次使用 / 解除封禁 |
| `/ptc image banplayer <玩家名>` / `unbanplayer` | 禁止指定玩家上传与设置图片 / 恢复权限 |

> 提示：哈希值只需输入前 6 位及以上即可匹配；`#编号` 对应 `list` 命令输出的链接序号；玩家名须为曾经登录过本服务器的玩家。

---

### 配置项参考

所有配置均位于 `config/powertoolclassic.cfg`。标注**（客户端）**的选项仅在玩家本地生效，其余均由服务器决定。

#### `general`（通用设置）

| 配置项 | 默认值 | 取值范围 | 说明 |
| --- | --- | --- | --- |
| `placerCanEdit` | `true` | `true` / `false` | 是否允许放置者及其 GregTech 队友编辑展示板（管理员始终可编辑） |
| `viewDistance` | `64` | 16–256 | 标准尺寸告示牌与展示板的最大渲染距离（格）。以每位玩家自己的设置为准；服务器上的值只限制玩家接收机器状态数据的最远距离 |
| `sharpDistance` | `16` | 0–64 | **（客户端）**画面保持完全锐利的距离（格），超出后进行平滑过滤 |
| `canvasMemoryMegabytes` | `128` | 16–2048 | **（客户端）**配方、机器状态与物品展示板共用的显存上限（MB） |
| `enableCraftingRecipes` | `true` | `true` / `false` | 是否注册内置合成配方（修改后需重启游戏） |

#### 各展示板通用限制

以下两项适用于 `holographic_sign`、`recipe_display`、`machine_status`、`item_display`、`image_display` 五个分类：

| 配置项 | 默认值 | 取值范围 | 说明 |
| --- | --- | --- | --- |
| `maxScale` | `4` | 0.25–300（告示牌 0–300） | 允许设置的最大缩放倍率（1 为原始大小） |
| `maxOffset` | `4` | 0–300 | 每个坐标轴上允许设置的最大偏移距离（格） |

#### `holographic_sign`（全息告示牌）

| 配置项 | 默认值 | 取值范围 | 说明 |
| --- | --- | --- | --- |
| `maxLines` | `10` | 1–64 | 单块告示牌的最大行数 |
| `maxLineLength` | `256` | 16–1024 | 每行最大字符数（同样适用于超链接告示牌文字） |
| `placeholderRefreshTicks` | `20` | 5–1200 | 告示牌变量的刷新间隔（tick）。`{tps}`、`{mspt}`、`{wirelessEU}`、`{pollution}` 最快每 5 秒读取一次，`{lastSeen}`、`{playtime}`、`{activeTime}` 最快每分钟一次 |
| `disabledPlaceholders` | 空 | 字符串列表 | 停用的告示牌变量，每行写一个名字（如 `wirelessEU`），停用后按原文显示。`{player}` 不能停用 |
| `allowClickCommands` | `true` | `true` / `false` | 是否允许执行 JSON 告示牌中的 `run_command` 事件 |
| `clickCommandsNeedOperatorEditor` | `true` | `true` / `false` | 是否仅允许内容最后由管理员修改的 JSON 告示牌执行命令 |
| `textEffectDistance` | `32` | 0–256 | **（客户端）**GTNLLib 文字特效的动画渲染距离（格）；设为 0 表示关闭特效 |
| `linkPrefix` | 空 | 字符串 | **（客户端）**显示在超链接告示牌文字前的前缀（修改后需重进世界） |

#### `machine_status`（机器状态展示板）

| 配置项 | 默认值 | 取值范围 | 说明 |
| --- | --- | --- | --- |
| `maxLinkDistance` | `32` | 1–256 | 展示板与目标机器之间的最大绑定距离（格，仅限同维度） |
| `refreshTicks` | `20` | 5–200 | 有玩家观看时的数据刷新间隔（tick） |
| `maxCollectsPerTick` | `20` | 1–1000 | 服务器每 tick 最多读取的机器数量上限 |
| `coordinateInput` | `ops` | `ops` / `all` / `off` | 允许通过输入坐标绑定机器的权限范围 |
| `gtOwnerOnly` | `false` | `true` / `false` | 是否仅允许格雷科技机器的主人（及管理员）绑定该机器 |
| `providerBlacklist` | `squeek.wailaharvestability.` | 字符串列表 | **（客户端）**状态面板需要跳过的 Waila 数据提供者（按类名前缀匹配） |

#### `item_display`（物品展示板）

| 配置项 | 默认值 | 取值范围 | 说明 |
| --- | --- | --- | --- |
| `tooltipDistance` | `24` | 4–256 | **（客户端）**标准尺寸物品展示板提示框的最大显示距离（格） |

#### `image_display`（图片展示板）

| 配置项 | 默认值 | 取值范围 | 说明 |
| --- | --- | --- | --- |
| `uploadMode` | `all` | `off` / `ops` / `all` | 允许上传新图片的权限范围 |
| `linkMode` | `all` | `off` / `ops` / `all` | 允许通过网址链接设置图片的权限范围 |
| `linkAllowedHosts` | 空 | 域名列表 | 允许的外链域名白名单（含子域名）；留空允许任意公网站点。指向本机或局域网的地址默认拒绝，除非明确列入白名单 |
| `playerLinkLimit` | `256` | 1–65536 | 每位玩家可添加的不同图片链接数量；闲置超过 `unusedDeleteHours` 的链接不再计数 |
| `serverLinkLimit` | `4096` | 1–65536 | 整个存档可保存的不同图片链接总数 |
| `maxFileMegabytes` | `2` | 1–8 | 服务器保存的单张图片文件大小上限（MB） |
| `maxStaticSide` | `1024` | 64–2048 | 静态图片的最长边像素上限 |
| `maxAnimatedSide` | `512` | 32–2048 | 动图的最长边像素上限 |
| `maxFrames` | `150` | 2–1000 | 动图最多保留的帧数 |
| `maxAnimatedPixels` | `4000000` | 65536–16777216 | 单张动图允许的总像素数上限（帧数 × 宽 × 高） |
| `playerQuotaMegabytes` | `32` | 1–65536 | 每位玩家可用的图片存储空间配额（MB） |
| `serverQuotaMegabytes` | `1024` | 1–1048576 | 整个存档的图片总存储空间配额（MB） |
| `playerSendKilobytes` | `16` | 1–4096 | 每 tick 发送给单个玩家的图片传输上限（KB） |
| `serverSendKilobytes` | `128` | 1–65536 | 每 tick 发送给全服玩家的图片总传输上限（KB） |
| `unusedDeleteHours` | `72` | 1–87600 | 未被任何展示板引用的图片在多少小时后自动清理 |
| `videoMemoryMegabytes` | `128` | 16–2048 | **（客户端）**图片展示板可用的显存上限（MB） |
| `diskCacheMegabytes` | `256` | 16–65536 | **（客户端）**已下载图片的本地磁盘缓存上限（MB） |
| `fullImageDistance` | `32` | 4–256 | **（客户端）**加载完整分辨率并播放动图的距离（格；大尺寸展示板最远可达两倍） |
| `loadOthersImages` | `true` | `true` / `false` | **（客户端）**关闭后不下载也不显示其他玩家上传的图片 |
| `loadLinkImages` | `true` | `true` / `false` | **（客户端）**关闭后不下载通过网址链接设置的图片 |

> 当客户端与服务器的图片尺寸/文件上限设置不一致时，上传时会自动按更严格的一方执行。

### 从 0.3.1 升级须知

- 告示牌支持更多[变量](#告示牌变量)。只有文字里恰好写着新变量名（如 `{time}`）的旧告示牌，显示内容才会改变。

### 从 0.1.2 升级须知

- 告示牌配置分类已从 `signs` 重命名为 `holographic_sign`，`placeholderInterval` 重命名为 `placeholderRefreshTicks`。启动游戏时会自动迁移旧配置文件并保留原有数值。
- 配方展示板与机器状态展示板原有的独立 `viewDistance` 已统一合并为 `general.viewDistance`，旧数值不会自动继承。曾修改过这两项的服主请在更新后重新调整。

---

## 前置与联动模组

- **必需前置**：Minecraft 1.7.10 (Forge)、[ModularUI2](https://github.com/GTNewHorizons/ModularUI2)、[GTNHLib](https://github.com/GTNewHorizons/GTNHLib)
- **可选联动**：
  - [NotEnoughItems (GTNH)](https://github.com/GTNewHorizons/NotEnoughItems)：使用配方展示板必需
  - [Waila (GTNH)](https://github.com/GTNewHorizons/waila)：为机器状态展示板提供详细的机器信息
  - [GuideNH](https://github.com/GTNewHorizons/GuideNH)：提供内置中英文游戏内指南
  - [GregTech 5 Unofficial](https://github.com/GTNewHorizons/GT5-Unofficial)：支持队友共享编辑权限、扫描仪读数、可选的机器主人绑定校验，以及告示牌变量 `{wirelessEU}`、`{pollution}`
  - [ServerUtilities](https://github.com/GTNewHorizons/ServerUtilities)：提供告示牌变量 `{lastSeen}`、`{playtime}`、`{activeTime}`、`{restart}`
  - [GTNLLib](https://github.com/GTNotLeisure/GTNLLib)：为全息告示牌提供 `&{er}` 等动画文字特效
  - [ChromaticTooltips](https://github.com/slprime/ChromaticTooltips)：使物品展示板的提示框采用其渲染样式

## 构建项目

```bash
./gradlew build
./gradlew test
```

## 致谢与许可

PowerTool Classic 是基于 TeaCon 团队（IzzelAliz、3TUSK、xkball）开发的 [PowerTool](https://github.com/teaconmc/PowerTool)（GPL-3.0 协议）移植的非官方 1.7.10 版本。全息告示牌与配方展示功能自 2026-12-08 起从 PowerTool 的 Minecraft 26.1 NeoForge 源码移植并适配至 Minecraft 1.7.10。

- 配方展示板贴图（`textures/blocks/recipe_display.png`）源自 PowerTool 中 xkball 绘制的 `jei_recipe_display_block.png`，按 GPL-3.0 协议原样使用。
- 全息告示牌贴图（`textures/blocks/holographic_sign.png`、`holographic_hyperlink.png`、`holographic_json.png`）源自 PowerTool 中 Zoshsgahdnkc 与 MalayP 贡献的同名贴图，按 GPL-3.0 协议原样使用。PowerTool 中部分全息告示牌代码源自 ModFest 团队的 [GlowCase](https://github.com/ModFest/glowcase)（CC0-1.0），移植文件均保留了原始声明。
- 全息透视眼镜贴图（`textures/items/examine_holo_glass.png`）源自 PowerTool 中 MalayP 贡献的同名贴图，按 GPL-3.0 协议原样使用；其物品、界面与轮廓渲染代码移植自 PowerTool 中 xkball 的实现。
- `docs/images/image_display.gif` 中图片展示板上的图片来自 Wikimedia Commons，经过缩放：
  - [Doge homemade meme](https://commons.wikimedia.org/wiki/File:Doge_homemade_meme.jpg)，作者 Euterpia，[CC0 1.0](https://creativecommons.org/publicdomain/zero/1.0/deed.zh-hans)。
  - [Charged creeper T&T trailer](https://commons.wikimedia.org/wiki/File:Charged_creeper_T%26T_trailer.jpg)，作者 Xbox MENA，[CC BY 3.0](https://creativecommons.org/licenses/by/3.0/deed.zh-hans)。
  - [Build the Earth](https://commons.wikimedia.org/wiki/File:Build_the_Earth.gif) 标志，Copyright (c) 2023 BuildTheEarth，[MIT License](https://github.com/BuildTheEarth/website-frontend/blob/main/LICENSE)。

PowerTool Classic 采用 GNU General Public License v3.0 协议发布，详见 [LICENSE](LICENSE)。
