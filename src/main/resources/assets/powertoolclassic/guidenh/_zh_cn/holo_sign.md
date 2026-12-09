---
navigation:
  title: 全息告示牌
  parent: index.md
  position: 30
  icon: powertoolclassic:holographic_sign
item_ids:
  - powertoolclassic:holographic_sign
  - powertoolclassic:link_holographic_sign
  - powertoolclassic:raw_json_holographic_sign
---

# 全息告示牌

三种全息告示牌都能将文字投影到世界中，放置者右键即可打开编辑界面。

## 全息告示牌

<ItemImage id="powertoolclassic:holographic_sign" label="right" />

最基础的悬浮文字牌。每行一段文本，支持 `&` 颜色代码（例如 `&e黄色 &l加粗`）。

支持以下动态变量，会定时自动刷新：

| 变量 | 显示内容 |
| --- | --- |
| `{online}` | 当前在线人数 |
| `{player}` | 正在查看的玩家名 |
| `{score:玩家:计分项}` | 计分板分数（玩家填 `*` 取最高分） |

在编辑界面中，还可以调整对齐方式、阴影、底板、发光、双面显示和方向锁定。

<RecipeFor id="powertoolclassic:holographic_sign" fallbackText="当前服务器已关闭 PowerTool Classic 的合成配方。" />

## 超链接全息告示牌

<ItemImage id="powertoolclassic:link_holographic_sign" label="right" />

显示一段文字，其他玩家右键时会弹出确认框，确认后在浏览器中打开对应链接。链接必须以 `http://` 或 `https://` 开头。

<RecipeFor id="powertoolclassic:link_holographic_sign" fallbackText="当前服务器已关闭 PowerTool Classic 的合成配方。" />

## JSON 全息告示牌

<ItemImage id="powertoolclassic:raw_json_holographic_sign" label="right" />

每行填写一段原版 JSON 文本（语法与 `/tellraw` 相同）：

- `hoverEvent`：准星对准告示牌时，在下方显示悬停提示。
- `clickEvent`：其他玩家右键时触发。`run_command` 会以点击者自身权限执行；服务器可关闭此功能，默认仅允许管理员最后编辑过的告示牌执行命令。

```json
{"text":"点我回城","color":"aqua","clickEvent":{"action":"run_command","value":"/spawn"}}
```

<RecipeFor id="powertoolclassic:raw_json_holographic_sign" fallbackText="当前服务器已关闭 PowerTool Classic 的合成配方。" />

## 交互方式

- **放置者 / 管理员右键**：打开编辑界面。
- **其他玩家右键超链接或 JSON 告示牌**：打开链接或触发点击事件。
- **放置者触发自己的告示牌**：悬浮状态下**潜行右键**即可触发；贴面状态下潜行右键会打开编辑界面。