---
navigation:
  title: Image Display
  parent: index.md
  position: 16
  icon: powertoolclassic:image_display
item_ids:
  - powertoolclassic:image_display
---

# Image Display

<ItemImage id="powertoolclassic:image_display" scale="2" />

Displays a PNG, JPG, or animated GIF from your computer or the web to everyone on the server.

## Choosing a picture

Right-click the display to open its settings:

- **Open folder** opens `powertoolclassic/images` in your game directory. Put PNG, JPG, or GIF files there, press **Refresh**, and pick a file from the drop-down menu.
- Or enter a file path in the text box and press **Load** (source files up to 32 MB).
- For an `http://` or `https://` address, there are two options: **Use link** stores only the URL on the server so each viewer downloads it themselves; **Upload copy** downloads it once on your computer and uploads it like a file.
- Before sending, the screen previews the processed pixel dimensions, frame count, and estimated VRAM usage. Press **Upload** to send.

> [!NOTE]
> With a link, every viewer's client contacts that website directly (revealing their IP address). If the site changes the picture, the display updates the next time a viewer joins the world or server. Players can disable linked images in their client settings.

Large pictures are automatically shrunk on your computer before upload to meet server limits:

- **Still images**: shrunk to fit the server's max side (default 1024 px, 2 MB file limit).
- **Animations**: shrunk to 512 px and ~4 million total pixels, capped at 150 frames by default. Extra frames are dropped evenly with longer frame durations so playback speed stays unchanged.
- **Upscaled pixel art**: evenly upscaled pixel art is restored to its original resolution and drawn with sharp pixels.

The image's in-world size depends on the display's scale or mounted size, not its pixel resolution, so replacing the image keeps the display size unchanged.

## Display settings

- **Pixelate**: shrinks the image to 16, 32, 64, 128, or 256 px with sharp pixels for a retro look. Applies to the next upload or link (and re-prepares an already loaded local image immediately).
- **Fit**: when mounted with a **Fixed** size, choose **Whole image**, **Fill (crop)**, or **Stretch**.
- **Sharp pixels**: uses nearest-neighbor sampling instead of smoothing (images 128 px or smaller are always drawn sharp).
- **Clear** removes the current image; the top of the screen shows who set it.

Position, scale, rotation, mounting, size, background opacity, and base are covered on the [Face Mounting](mounting.md) page.

## Loading and performance

- Pictures load only while the display is in view. Beyond 32 blocks (farther for larger displays), a thumbnail is shown and animations pause; moving closer loads the full image.
- Downloaded images are cached in `powertoolclassic/image_cache` (default 256 MB) so they are not re-downloaded.
- Client settings can cap image VRAM (default 128 MB) or disable loading other players' images and linked images.
- On the F3 debug overlay, the `PTC images` line shows current image memory usage.

## For server operators

- Uploads and links can each be set to `off`, `ops`, or `all` (default `all`). Default storage quotas are 32 MB per player and 1 GB server-wide (configurable).
- Links can be restricted to specific domains (including subdomains) via `linkAllowedHosts`; links to localhost or local networks are rejected unless explicitly listed.
- Operator commands (at least 6 characters for hash prefixes):
  - `/ptc image list [player]`: lists the largest images and links (or one player's).
  - `/ptc image where <hash|#id|link>`: lists displays currently showing that image or link.
  - `/ptc image delete <hash>`: deletes an image (displays show "Image removed").
  - `/ptc image purge`: deletes all unused images.
  - `/ptc image ban <hash|#id|link>` / `unban`: blocks or unblocks an image or link.
  - `/ptc image banplayer <name>` / `unbanplayer`: blocks or allows a player from uploading or setting images.
- Every upload, change, deletion, and ban is logged to `world/powertoolclassic/images/audit.log`.
- Images unused by any display are automatically deleted after 72 hours.

<RecipeFor id="powertoolclassic:image_display" fallbackText="PowerTool Classic crafting recipes are disabled on this server." />
