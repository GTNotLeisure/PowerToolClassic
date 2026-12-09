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

All three signs project text into the world. The placer right-clicks to open the editor.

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
- `clickEvent`: triggers when another player right-clicks the sign. `run_command` executes with the clicking player's permissions. Servers can disable commands; by default, only signs last edited by an operator can run them.

```json
{"text":"Back to spawn","color":"aqua","clickEvent":{"action":"run_command","value":"/spawn"}}
```

<RecipeFor id="powertoolclassic:raw_json_holographic_sign" fallbackText="PowerTool Classic crafting recipes are disabled on this server." />

## Editing and using

- **Placer or operator right-clicks**: opens the editor.
- **Anyone else right-clicks a hyperlink or JSON sign**: opens the link or triggers the click event.
- **Triggering your own sign**: **sneak + right-click** while floating. On a mounted sign, sneak + right-click opens the editor instead.