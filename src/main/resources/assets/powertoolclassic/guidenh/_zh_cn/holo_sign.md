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

三种告示牌都把文字投影在空中，放置者右键打开编辑界面。

## 全息告示牌

<ItemImage id="powertoolclassic:holographic_sign" label="right" />

普通的悬浮文字。每行一段，支持 `&` 颜色代码，例如 `&e黄色 &l加粗`。

文字里可以写变量，定时刷新：

| 变量 | 显示 |
| --- | --- |
| `{online}` | 在线人数 |
| `{player}` | 正在看的玩家名 |
| `{score:玩家:计分项}` | 计分板分数；玩家填 `*` 取最高分 |

编辑界面还能调对齐、阴影、底板、发光、双面和方向锁定。

<RecipeFor id="powertoolclassic:holographic_sign" fallbackText="本服务器关闭了 PowerTool Classic 的合成配方。" />

## 超链接全息告示牌

<ItemImage id="powertoolclassic:link_holographic_sign" label="right" />

显示一段文字，别人右键时先弹出确认，再在浏览器里打开链接。链接必须以 `http` 或 `https` 开头。

<RecipeFor id="powertoolclassic:link_holographic_sign" fallbackText="本服务器关闭了 PowerTool Classic 的合成配方。" />

## JSON 全息告示牌

<ItemImage id="powertoolclassic:raw_json_holographic_sign" label="right" />

每行写一段原版 JSON 文本（和 `/tellraw` 的写法相同）：

- 带 `hoverEvent` 的文字：盯着告示牌看时，悬停内容显示在下方。
- 带 `clickEvent` 的文字：别人右键告示牌时触发。`run_command` 以点击者自己的权限执行；服主可以关掉命令，默认只有管理员最后编辑过的告示牌才会执行。

```json
{"text":"点我回城","color":"aqua","clickEvent":{"action":"run_command","value":"/spawn"}}
```

<RecipeFor id="powertoolclassic:raw_json_holographic_sign" fallbackText="本服务器关闭了 PowerTool Classic 的合成配方。" />

## 编辑和使用

- 放置者（或管理员）右键：打开编辑界面。
- 其他人右键超链接或 JSON 告示牌：打开链接或触发点击事件。
- 放置者想触发自己的链接：悬浮时潜行右键；贴面时潜行右键会打开编辑界面。
