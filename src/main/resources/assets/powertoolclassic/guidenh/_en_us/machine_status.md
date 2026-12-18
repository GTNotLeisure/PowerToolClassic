---
navigation:
  title: Machine Status Display
  parent: index.md
  position: 10
  icon: powertoolclassic:machine_status
item_ids:
  - powertoolclassic:machine_status
---

# Machine Status Display

<ItemImage id="powertoolclassic:machine_status" scale="2" />

Projects a machine's live status into the world using **Waila** info or **GregTech scanner** output. Without Waila, only the machine's name and coordinates are displayed.

## Binding a machine

- **Plain right-click**: places the display floating and binds to the clicked block.
- **Sneak + right-click a machine**: mounts directly onto that face and binds to it.
- **After placing**: open the screen, click **Rebind**, then sneak + right-click the target machine within 30 seconds.
- **By coordinates**: enter X, Y, and Z in the screen (operators only by default, as this bypasses claim protection).

> [!TIP]
> If you move a machine together with its mounted display using a Matter Manipulator, the binding stays intact.

> [!NOTE]
> The target machine must be in the same dimension and within 32 blocks (configurable). Servers can also restrict binding a GregTech machine to its owner.

## Settings

Toggle the icon, name, details, mod name, and advanced info individually, and configure the content source and screen layout:

- **Content**: **Waila** shows what Waila displays for the machine; **Scanner** shows the GregTech scanner readout.
- **Hide common** (Scanner only): omits generic lines shared by every machine of that kind, keeping only machine-specific lines.
- Size, background opacity, base, and rotation/scale/offset are covered in [Face Mounting](mounting.md).

<RecipeFor id="powertoolclassic:machine_status" fallbackText="PowerTool Classic crafting recipes are disabled on this server." />
