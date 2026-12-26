---
navigation:
  title: Face Mounting
  parent: index.md
  position: 25
  icon: minecraft:item_frame
---

# Face Mounting

All displays can mount onto a block face like a cover.

## How to mount

- Hold a display and **sneak + right-click** any block face to mount it there.
- For an already placed display, switch **Mount** to **Face** in its settings and choose a side.

## Once mounted

- The display becomes a flat plate with no collision.
- Only the front side renders; **follow-player** and **double-sided** are disabled.
- On **holographic signs** and **recipe displays**, rotation snaps to 90° steps and scale/offset are disabled.
- On **item, machine status, and image displays**, rotation, scale (capped so the longest side is at most 16 blocks), and offset remain adjustable.
- When mounted on a floor or ceiling, it faces the direction you were looking when placing it.
- Breaking the block behind leaves the plate in place; it does not drop.

> [!TIP]
> A **plain right-click** passes through to the block behind (so machines open normally). If that block has no GUI, the display's settings open instead. You can always **sneak + right-click with an empty hand** to open the display's settings.

> [!NOTE]
> If a hyperlink or JSON sign is mounted on a block with a GUI, other players must **sneak + right-click** to open the link or trigger its click event; a plain right-click opens the block behind.

## Shared screen settings

Item, machine status, and image displays share these settings:

- **Size** (mounted only): **Auto** fits the panel to its content; **Fixed** sets the width and height in pixels (4–256 px, 16 px per block, up to 16 blocks) for wall screens spanning multiple blocks.
- **Background opacity**: fades the panel or tooltip background while keeping text and pictures solid.
- **Base**: a floating display shows its base model while it has nothing to display and hides it once it has content. Turn this on to keep the base with content too (mounted displays have no base).
- **Beam**: off by default. Turn this on to project a cone of light from the base; it reaches up to the content and follows its Y offset and scale. It only shows together with the base.
- **Position, scale, and rotation**: offsets move the panel away from its block, scale resizes it, and rotation turns it; a locked direction keeps it facing one way instead of following the player.
