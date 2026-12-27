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

Supports placeholders that refresh automatically, see below.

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

## Placeholders

All three signs fill these in. **Insert Placeholder...** in the editor lists them; click one to insert it. Names are case-sensitive, and a server can disable some.

| Placeholder | Shows |
| --- | --- |
| `{player}` | Name of the player viewing the sign |
| `{online}`, `{maxPlayers}` | Players online and player slots, e.g. `{online}/{maxPlayers}` shows `3/20` |
| `{score:player:objective}` | Scoreboard value (use `*` as the player name for the highest score) |
| `{worldTime}`, `{day}` | Time of day (`07:30`) and day number in the sign's dimension |
| `{time}`, `{date}` | Real time and date at the server |
| `{redstone}` | Redstone signal strength at the sign, 0–15 |
| `{redstone:Running:Stopped}` | First text with a redstone signal, second text without |
| `{lastSeen:player}` | How long ago the player was last online, e.g. `3d 4h ago`, or `Online` (ServerUtilities) |
| `{playtime:player}`, `{activeTime:player}` | Time played, with and without AFK time (ServerUtilities) |
| `{wirelessEU}` | EU in the GregTech wireless network of the player who placed the sign |
| `{pollution}` | GregTech pollution of the chunk |
| `{tps}`, `{mspt}` | Server ticks per second, and milliseconds per tick |
| `{uptime}` | How long the server has been running |
| `{restart}` | Time until the automatic restart (ServerUtilities) |

- `{redstone}` looks at the blocks around the sign, like a redstone lamp does.
- `{wirelessEU}` always shows the network of whoever placed the sign: their team's shared network, or their own if they have no team. Everyone who can see the sign can read it, and it cannot show another player's network.
- `{lastSeen}`, `{playtime}` and `{activeTime}` follow the ServerUtilities leaderboard permissions of whoever placed the sign. `{lastSeen}` counts the time the server was running. By default, AFK time starts after 5 minutes without input.
- A name the mod does not know stays as written, a wrong argument or an unknown player shows `?`, and a value that is not available (for example because the other mod is missing) shows `-`.
- Directly after `&`, braces are effect markup, so `&{time}` is not a placeholder.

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
