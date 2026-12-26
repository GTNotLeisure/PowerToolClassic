---
navigation:
  title: Holographic Signs
  parent: index.md
  position: 30
  icon: powertoolclassic:holographic_sign
item_ids:
  - powertoolclassic:holographic_sign
  - powertoolclassic:link_holographic_sign
  - powertoolclassic:raw_json_holographic_sign
---

# Holographic Signs

All three signs project text into the world. The placer, their GregTech teammates, or an operator right-clicks to open the editor.

## Holographic Sign

<ItemImage id="powertoolclassic:holographic_sign" label="right" />

Standard floating text, one entry per line, with `&` color codes such as `&eyellow &lbold`.

Supports dynamic placeholders that refresh automatically:

| Placeholder | Shows |
| --- | --- |
| `{online}` | Players online |
| `{player}` | Name of the player looking at it |
| `{score:player:objective}` | Scoreboard score (use `*` as the player for the highest score) |

In the editor, you can also set alignment, shadow, background, glow, double-sided, and direction lock.

<RecipeFor id="powertoolclassic:holographic_sign" fallbackText="PowerTool Classic crafting recipes are disabled on this server." />

## Hyperlink Holographic Sign

<ItemImage id="powertoolclassic:link_holographic_sign" label="right" />

Displays a line of text. When another player right-clicks it, a confirmation prompt appears before opening the link in their browser. Links must start with `http://` or `https://`.

<RecipeFor id="powertoolclassic:link_holographic_sign" fallbackText="PowerTool Classic crafting recipes are disabled on this server." />

## JSON Holographic Sign

<ItemImage id="powertoolclassic:raw_json_holographic_sign" label="right" />

Each line is a vanilla JSON text component (same syntax as `/tellraw`):

- `hoverEvent`: displays hover text below the sign while you look at it.
- `clickEvent`: triggers when another player right-clicks the sign. `run_command` executes with the clicking player's permissions. Servers can disable commands; by default, only signs whose content was last changed by an operator can run them.

```json
{"text":"Back to spawn","color":"aqua","clickEvent":{"action":"run_command","value":"/spawn"}}
```

<RecipeFor id="powertoolclassic:raw_json_holographic_sign" fallbackText="PowerTool Classic crafting recipes are disabled on this server." />

## Text effects

With GTNLLib installed, effect markup animates text on plain and JSON signs within `textEffectDistance` (default 32 blocks). Write `&{effect}` in front of the text; `&r` ends the effect.

| Example | Result |
| --- | --- |
| `&{er}Rainbow` | Exotic rainbow (`er` is short for `exotic_rainbow`) |
| `&{ba}Gold` | Burnished gold (`burnished_auric`) |
| `&{pu}&oHello` | Pulse upwards, in italics |
| `&{ba;#fc0;2}Fast` | Own color `#FFCC00` at double speed |
| `&{nf}OPEN` | Neon tube flicker |

After the name, colors start with `#` (several separated by commas) and a plain number sets the speed. There is no effect called `rainbow`. GTNLLib's `TEXT_EFFECTS.md` lists every effect and its options.

> [!NOTE]
> Beyond that range, when too many signs with effects are in view, or without GTNLLib, markup is hidden and text renders plain while `&` color codes still work. Non-effect brace text such as `&{note}` shows as typed up close but hides further away; signs with lots of effect text animate only their first few lines.

## Editing and using

- **Placer, GregTech teammate, or operator right-clicks**: opens the editor.
- **Anyone else right-clicks a hyperlink or JSON sign**: opens the link or triggers the click event.
- **Triggering your own sign**: **sneak + right-click** while floating. On a mounted sign, sneak + right-click opens the editor instead.
