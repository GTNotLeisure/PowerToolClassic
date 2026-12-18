---
navigation:
  title: 物品展示板
  parent: index.md
  position: 15
  icon: powertoolclassic:item_display
item_ids:
  - powertoolclassic:item_display
---

# 物品展示板

<ItemImage id="powertoolclassic:item_display" scale="2" />

在世界中展示一个物品，并可把它的完整提示框常驻显示出来。

## 设置物品

- **手持物品右键**展示板：直接展示该物品。物品不会被消耗，展示板仅保存副本，拆掉也不会掉落。
- **空手右键**打开设置界面，可以：
  - 从 NEI 把物品拖进槽位；
  - 点击「清空」，或右键槽位清空。

> [!NOTE]
> 携带大量数据的物品（如装满的背包）可能无法展示，会在聊天栏提示。

## 显示设置

- **物品**：2D 图标、3D 模型，或「隐藏（仅显示提示框）」。物品位于展示板处，提示框显示在它上方。
- **3D 悬浮旋转**：开启后，3D 模型会像掉落物一样上下浮动并旋转。
- **物品大小**：单独缩放 2D 图标和 3D 模型（10%–400%）；提示框大小通过右侧「缩放」调整。
- **提示框 X / Y**：在物品上方的基础上单独微调提示框位置；整体位置通过右侧「偏移」调整。
- **背景不透明度**：调整提示框背景的不透明度，文字始终保持清晰。
- **提示框**：开关提示框，可设为「始终显示」或「对准时显示」（准星只对着提示框本身不算对准）。
- **高级信息**：在提示框中显示物品 ID 等高级信息（与 F3+H 相同）。
- 看着展示板时按住 **Shift**，可查看提示框的 Shift 详情页。
- 安装了 ChromaticTooltips 时，提示框会自动使用它的样式。

位置、缩放、旋转、贴面、尺寸、背景不透明度和底座的说明详见 [贴面安装](mounting.md)。

<RecipeFor id="powertoolclassic:item_display" fallbackText="当前服务器已关闭 PowerTool Classic 的合成配方。" />
