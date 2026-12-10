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

Shows an item in the world, and can keep its full tooltip on screen.

## Setting the item

- **Right-click with an item** to show it. The item is not used up: the display keeps a copy and drops nothing when broken.
- **Right-click with an empty hand** to open the settings, where you can:
  - drag an item in from NEI;
  - press "Clear", or right-click the slot to clear it.

> [!NOTE]
> Items that carry a lot of data (such as a full backpack) may be refused; a chat message says so.

## Display settings

- **Item**: 2D icon, 3D model, or hidden (tooltip only). The item sits at the display position with the tooltip above it.
- **3D float and spin**: the 3D model bobs and turns like a dropped item.
- **Item size**: scales the 2D icon and the 3D model together (10%–400%); the scale on the right sizes the tooltip.
- **Tooltip X / Y**: moves the tooltip on its own, starting from above the item; the offsets on the right move everything.
- **Background opacity**: fades the tooltip background; the text stays solid.
- **Tooltip**: on or off; shown always, or only while you look at the block or the item (looking at the tooltip itself does not count).
- **Advanced**: adds advanced details such as item IDs to the tooltip (like F3+H).
- Hold **Shift** while looking at the display to see the tooltip's Shift page.
- With ChromaticTooltips installed, the tooltip uses its style.

Position, scale, rotation, mounting and size work as on the [Machine Status Display](machine_status.md).
