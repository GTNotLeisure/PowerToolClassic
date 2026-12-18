---
navigation:
  title: Item Display
  parent: index.md
  position: 15
  icon: powertoolclassic:item_display
item_ids:
  - powertoolclassic:item_display
---

# Item Display

<ItemImage id="powertoolclassic:item_display" scale="2" />

Shows an item in the world and can keep its full tooltip visible on screen.

## Setting the item

- **Right-click with an item** to display it. The item is not consumed—the display stores a copy and drops nothing when broken.
- **Right-click with an empty hand** to open settings, where you can:
  - drag an item in from NEI;
  - press **Clear**, or right-click the slot to clear it.

> [!NOTE]
> Items carrying too much NBT data (such as a full backpack) may be rejected with a chat message.

## Display settings

- **Item**: **2D Icon**, **3D Model**, or **Hidden (tooltip only)**. The item renders at the display position with the tooltip above it.
- **3D float and spin**: makes the 3D model bob and rotate like a dropped item.
- **Item size**: scales the 2D icon and 3D model together (10%–400%); use **Scale** on the right to resize the tooltip.
- **Tooltip X / Y**: offsets the tooltip relative to above the item; use the offsets on the right to move everything.
- **Background opacity**: fades the tooltip background while keeping text solid.
- **Tooltip**: toggle on or off, set to **Always shown** or **When looked at** (looking only at the tooltip itself does not count).
- **Advanced**: shows advanced details such as item IDs in the tooltip (like F3+H).
- Hold **Shift** while looking at the display to view the tooltip's Shift page.
- With ChromaticTooltips installed, the tooltip uses its styling.

Position, scale, rotation, mounting, size, background opacity, and base are covered on the [Face Mounting](mounting.md) page.

<RecipeFor id="powertoolclassic:item_display" fallbackText="PowerTool Classic crafting recipes are disabled on this server." />
