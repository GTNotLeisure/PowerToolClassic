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

实时投影一台机器的状态信息（与准星对准机器时 Waila 显示的内容一致）。未安装 Waila 时，仅显示机器名称与坐标。

## 绑定机器

- **最快捷**：手持展示板**潜行右键机器**，展示板会直接贴在机器表面并完成绑定。
- **悬浮放置后绑定**：打开界面点「重新绑定」，并在 30 秒内潜行右键目标机器。
- **按坐标绑定**：在界面中直接输入 X、Y、Z 坐标。由于会绕过领地保护，默认仅管理员可用。

> [!TIP]
> 贴在机器上的展示板，用 Matter Manipulator 连同机器一起搬迁后，仍会自动保持绑定。

> [!NOTE]
> 目标机器必须位于同一维度且距离不超过 32 格（可在配置中调整）。服务器也可开启限制，仅允许格雷科技机器的主人进行绑定。

## 显示设置

可分别开关图标、名称、详情、模组名与高级信息，并调整旋转、缩放、偏移、方向和双面显示。

<RecipeFor id="powertoolclassic:machine_status" fallbackText="当前服务器已关闭 PowerTool Classic 的合成配方。" />