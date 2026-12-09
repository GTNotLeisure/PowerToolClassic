---
navigation:
  title: 机器状态展示板
  parent: index.md
  position: 10
  icon: powertoolclassic:machine_status
item_ids:
  - powertoolclassic:machine_status
---

# 机器状态展示板

<ItemImage id="powertoolclassic:machine_status" scale="2" />

把一台机器的状态（就是指着它时 Waila 显示的那些信息）实时投影出来。没装 Waila 时只显示机器名字和坐标。

## 绑定机器

- **最简单：** 拿着展示板**潜行右键机器**。展示板会贴在机器那一面上，并显示这台机器。之后用 Matter Manipulator 把机器连同展示板一起搬走，显示的仍是这台机器。
- **悬浮放置后绑定：** 打开界面点「重新绑定」，30 秒内潜行右键目标机器。
- **输入坐标：** 界面里直接填 X、Y、Z。默认只有管理员能用，因为这样会跳过领地保护。

机器必须在同一维度、32 格以内（服主可调）。服主可以设成只有 GT 机器的主人能绑定它。

## 设置界面

可以分别开关图标、名称、详情、模组名和高级信息，还有旋转、缩放、偏移、方向和双面。

<RecipeFor id="powertoolclassic:machine_status" fallbackText="本服务器关闭了 PowerTool Classic 的合成配方。" />
