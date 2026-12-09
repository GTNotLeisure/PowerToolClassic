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

All three signs project text into the air. The placer right-clicks to open the editor.

## Holographic Sign

<ItemImage id="powertoolclassic:holographic_sign" label="right" />

Plain floating text, one entry per line, with `&` color codes such as `&eyellow &lbold`.

Text may contain placeholders that refresh on a timer:

| Placeholder | Shows |
| --- | --- |
| `{online}` | Players online |
| `{player}` | Name of the player looking at it |
| `{score:player:objective}` | Scoreboard score; use `*` as the player for the highest score |

The editor also sets alignment, shadow, background, glow, double-sided and locked direction.

<RecipeFor id="powertoolclassic:holographic_sign" fallbackText="PowerTool Classic crafting recipes are disabled on this server." />

## Hyperlink Holographic Sign

<ItemImage id="powertoolclassic:link_holographic_sign" label="right" />

Shows a line of text. When another player right-clicks it, a confirmation appears, then the link opens in the browser. Links must start with `http` or `https`.

<RecipeFor id="powertoolclassic:link_holographic_sign" fallbackText="PowerTool Classic crafting recipes are disabled on this server." />

## JSON Holographic Sign

<ItemImage id="powertoolclassic:raw_json_holographic_sign" label="right" />

Each line is one vanilla JSON text component, written like `/tellraw`:

- Text with a `hoverEvent`: while you look at the sign, the hover text appears below it.
- Text with a `clickEvent`: fires when another player right-clicks the sign. `run_command` runs with the clicking player's own permissions. Server owners can turn commands off; by default only signs last edited by an operator run them.

```json
{"text":"Back to spawn","color":"aqua","clickEvent":{"action":"run_command","value":"/spawn"}}
```

<RecipeFor id="powertoolclassic:raw_json_holographic_sign" fallbackText="PowerTool Classic crafting recipes are disabled on this server." />

## Editing and using

- The placer (or an operator) right-clicks: opens the editor.
- Anyone else right-clicks a hyperlink or JSON sign: opens the link or fires the click event.
- To use your own sign: sneak + right-click while it floats. On a mounted sign, sneak + right-click opens the editor instead.
