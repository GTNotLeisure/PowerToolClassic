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

三种全息告示牌都能将文字投影到世界中，放置者（及其 GregTech 队友）或管理员右键即可打开编辑界面。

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
- `clickEvent`：其他玩家右键时触发。`run_command` 会以点击者自身权限执行；服务器可关闭此功能，默认仅允许内容最后由管理员修改的告示牌执行命令。

```json
{"text":"点我回城","color":"aqua","clickEvent":{"action":"run_command","value":"/spawn"}}
```

<RecipeFor id="powertoolclassic:raw_json_holographic_sign" fallbackText="当前服务器已关闭 PowerTool Classic 的合成配方。" />

## 文字特效

安装 GTNLLib 时，普通和 JSON 告示牌上的特效标记会在文字特效距离（`textEffectDistance`，默认 32 格）内播放动画。写法是在文字前加 `&{特效}`；`&r` 结束特效。

| 示例 | 效果 |
| --- | --- |
| `&{er}彩虹` | 彩虹（`er` 是 `exotic_rainbow` 的简写） |
| `&{ba}金色` | 流金（`burnished_auric`） |
| `&{pu}&o你好` | 向上脉动，并且是斜体 |
| `&{ba;#fc0;2}快速` | 自定颜色 `#FFCC00`，两倍速度 |
| `&{nf}OPEN` | 霓虹灯管闪烁 |

特效名后面，以 `#` 开头的是颜色（多个用逗号隔开），单独的数字是速度。没有叫 `rainbow` 的特效。全部特效和各自的选项见 GTNLLib 的 `TEXT_EFFECTS.md`。

> [!NOTE]
> 超出距离、视野内特效告示牌过多或未安装 GTNLLib 时，会隐藏特效标记并按普通文字显示，`&` 颜色代码仍正常生效。花括号内若不是有效特效（如 `&{备注}`），近处会原样显示，超出距离后隐藏；特效文字较多的告示牌仅前几行保留动画。

## 交互方式

- **放置者 / GregTech 队友 / 管理员右键**：打开编辑界面。
- **其他玩家右键超链接或 JSON 告示牌**：打开链接或触发点击事件。
- **放置者触发自己的告示牌**：悬浮状态下**潜行右键**即可触发；贴面状态下潜行右键会打开编辑界面。
