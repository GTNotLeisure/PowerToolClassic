---
navigation:
  title: Face Mounting
  parent: index.md
  position: 25
  icon: minecraft:item_frame
---

# Face Mounting

All three displays can mount onto a block face like a cover, filling the entire face.

## How to mount

- Hold a display and **sneak + right-click** any block face to mount it there.
- For an already placed display, switch **Mount** to **Face** in its settings and choose a side.

## Once mounted

- The display becomes a flat plate with no collision.
- Only the front side renders, and rotation moves in 90° steps. Scale, offset, follow-player, and double-sided are disabled.
- When mounted on a floor or ceiling, it faces the direction you were looking when placing it.
- Breaking the block behind leaves the plate in place; it does not drop.

> [!TIP]
> A **plain right-click** passes through to the block behind (so machines open normally). If that block has no GUI, the display's settings open instead. You can always **sneak + right-click with an empty hand** to open the display's settings.

> [!NOTE]
> If a hyperlink or JSON sign is mounted on a block with a GUI, other players must **sneak + right-click** to open the link or trigger its click event; a plain right-click opens the block behind.