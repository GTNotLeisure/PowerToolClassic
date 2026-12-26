package com.powertoolclassic.client.imagedisplay;

import java.io.File;
import java.io.IOException;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.StatCollector;

import com.cleanroommc.modularui.api.drawable.IKey;
import com.cleanroommc.modularui.api.widget.IWidget;
import com.cleanroommc.modularui.screen.ModularPanel;
import com.cleanroommc.modularui.utils.Alignment;
import com.cleanroommc.modularui.value.ObjectValue;
import com.cleanroommc.modularui.value.StringValue;
import com.cleanroommc.modularui.widgets.layout.Flow;
import com.cleanroommc.modularui.widgets.menu.DropdownWidget;
import com.cleanroommc.modularui.widgets.textfield.TextFieldWidget;
import com.gtnewhorizon.gtnhlib.util.FilesUtil;
import com.powertoolclassic.PowerToolClassic;
import com.powertoolclassic.client.mui.EditorScreen;
import com.powertoolclassic.client.mui.Widgets;
import com.powertoolclassic.client.panel.PanelControls;
import com.powertoolclassic.client.panel.PanelEditor;
import com.powertoolclassic.imagedisplay.ImageDisplayConfig;
import com.powertoolclassic.imagedisplay.ImageDisplays;
import com.powertoolclassic.imagedisplay.ImageLimits;
import com.powertoolclassic.imagedisplay.ImageLinks;
import com.powertoolclassic.imagedisplay.PacketUpdateImageDisplay;
import com.powertoolclassic.imagedisplay.TileImageDisplay;
import com.powertoolclassic.imagedisplay.TileImageDisplay.ImageSettings;
import com.powertoolclassic.network.PowerToolClassicNetwork;
import com.powertoolclassic.network.WebLinks;
import com.powertoolclassic.panel.PacketOpenEditor;

public class ImageDisplayGui extends PanelEditor<ImageSettings> {

    private static final String[] FIT_KEYS = { "powertoolclassic.image_display.gui.fit.contain",
        "powertoolclassic.image_display.gui.fit.cover", "powertoolclassic.image_display.gui.fit.stretch" };
    private static final int PATH_LENGTH = 1024, FILE_MENU_HEIGHT = 120, FILE_TEXT_PADDING = 12, SHORT_ID = 8;
    private static final String ELLIPSIS = "...";

    private enum Preparation {
        NOTHING,
        PREPARING,
        PREPARED,
        FAILED
    }

    private static final String KEY = "powertoolclassic.image_display.gui.";

    private final TileImageDisplay display;
    private final File imagesFolder;
    private List<File> files = Collections.emptyList();
    private int pixelateSide;
    private File chosenFile;
    private DropdownWidget<File, ?> fileList;
    private boolean linkBusy;
    private String typed = "";
    private String sourceName = "";
    private byte[] source;
    private volatile Preparation preparation = Preparation.NOTHING;
    private volatile ImageImport.Prepared prepared;
    private volatile String problemKey = "";
    private volatile Object[] problemArgs = new Object[0];
    private int prepareRun;

    private ImageDisplayGui(TileImageDisplay display) {
        super(display);
        this.display = display;
        imagesFolder = ImageImport.imagesFolder(Minecraft.getMinecraft().mcDataDir);
        refresh();
    }

    public static void open(TileImageDisplay display, PacketOpenEditor message) {
        final ImageDisplayGui gui = new ImageDisplayGui(display);
        EditorScreen.openWithRecipeViewer(gui.buildPanel(), gui);
    }

    private ModularPanel buildPanel() {
        fileList = new DropdownWidget<>("powertoolclassic_image_files", File.class)
            .value(new ObjectValue.Dynamic<>(File.class, () -> chosenFile, this::chooseFile))
            .options(files)
            .optionToWidget(this::fileWidget)
            .maxVerticalMenuSize(FILE_MENU_HEIGHT)
            .size(COLUMN, Widgets.ROW_HEIGHT);
        final Flow content = column(COLUMN).child(Widgets.label(COLUMN, IKey.dynamic(this::currentText)))
            .child(Widgets.label(COLUMN, IKey.dynamic(this::uploaderText)))
            .child(fileList)
            .child(
                PanelControls.pair(
                    COLUMN,
                    Widgets.button(HALF, () -> PanelControls.translate(KEY + "open_folder"), this::openFolder),
                    Widgets.button(HALF, () -> PanelControls.translate(KEY + "refresh"), this::refresh)))
            .child(
                new TextFieldWidget().setMaxLength(PATH_LENGTH)
                    .value(new StringValue.Dynamic(() -> typed, text -> typed = text))
                    .autoUpdateOnChange(true)
                    .size(COLUMN, Widgets.ROW_HEIGHT))
            .child(
                PanelControls.pair(
                    COLUMN,
                    PanelControls.toggle(
                        HALF,
                        () -> PanelControls.translate(KEY + "use_link"),
                        () -> WebLinks.looksLikeLink(typed) && preparation != Preparation.PREPARING && !linkBusy,
                        this::useLink),
                    PanelControls.toggle(
                        HALF,
                        () -> PanelControls
                            .translate(WebLinks.looksLikeLink(typed) ? KEY + "upload_copy" : KEY + "load"),
                        () -> !typed.trim()
                            .isEmpty(),
                        this::loadTyped)))
            .child(Widgets.label(COLUMN, IKey.dynamic(this::linkNote)))
            .child(
                PanelControls.toggle(COLUMN, this::pixelateSideText, () -> preparation != Preparation.PREPARING, () -> {
                    pixelateSide = (pixelateSide + 1) % ImageImport.PIXELATE_SIDES.length;
                    if (source != null) prepare();
                }))
            .child(Widgets.label(COLUMN, IKey.dynamic(this::resultText)))
            .child(
                PanelControls.pair(
                    COLUMN,
                    PanelControls.toggle(
                        HALF,
                        this::uploadText,
                        () -> preparation == Preparation.PREPARED && !ImageUploads.busy(),
                        this::upload),
                    Widgets
                        .button(HALF, () -> PanelControls.translate("powertoolclassic.gui.clear"), this::clearImage)))
            .child(PanelControls.toggle(COLUMN, this::fitText, () -> true, () -> {
                settings.fit = (settings.fit + 1) % FIT_KEYS.length;
                changed();
            }))
            .child(
                PanelControls.pair(
                    COLUMN,
                    switchButton(
                        KEY + "sharpPixels",
                        () -> settings.sharpPixels,
                        v -> settings.sharpPixels = v,
                        () -> true),
                    switchButton(
                        "powertoolclassic.gui.base",
                        () -> settings.showBase,
                        v -> settings.showBase = v,
                        () -> !settings.isMounted())));
        final Flow placement = column(COLUMN);
        controls.placementRows(COLUMN, settings, ImageDisplayConfig.LIMITS, this::changed)
            .forEach(placement::child);
        controls.screenRows(COLUMN, settings, this::changed)
            .forEach(placement::child);
        return twoColumns(
            "powertoolclassic_image_display",
            content,
            placement,
            Widgets.label(INNER, IKey.str(ImageDisplays.block.getLocalizedName())));
    }

    private String currentText() {
        if (!display.hasImage()) return PanelControls.translate(KEY + "current.none");
        return StatCollector.translateToLocalFormatted(
            KEY + "current",
            display.imageWidth,
            display.imageHeight,
            Math.max(1, display.imageFrames));
    }

    private String uploaderText() {
        if (display.addedBy == null) return "";
        return StatCollector.translateToLocalFormatted(KEY + "uploaded_by", playerName(display.addedBy));
    }

    private static String playerName(UUID id) {
        final Minecraft minecraft = Minecraft.getMinecraft();
        final EntityPlayer player = minecraft.theWorld == null ? null : minecraft.theWorld.func_152378_a(id);
        if (player != null) return player.getCommandSenderName();
        return id.toString()
            .substring(0, SHORT_ID);
    }

    private String linkNote() {
        return WebLinks.looksLikeLink(typed) ? PanelControls.translate(KEY + "link_note") : "";
    }

    private IWidget fileWidget(File file, boolean forSelected) {
        final String name = file == null
            ? PanelControls.translate(files.isEmpty() ? KEY + "no_files" : KEY + "choose_file")
            : file.getName();
        final FontRenderer font = Minecraft.getMinecraft().fontRenderer;
        final int room = COLUMN - FILE_TEXT_PADDING;
        if (font.getStringWidth(name) <= room) return IKey.str(name)
            .asWidget()
            .widthRel(1f)
            .alignment(Alignment.CenterLeft);
        final String shown = font.trimStringToWidth(name, room - font.getStringWidth(ELLIPSIS)) + ELLIPSIS;
        return IKey.str(shown)
            .asWidget()
            .widthRel(1f)
            .alignment(Alignment.CenterLeft)
            .tooltip(tooltip -> tooltip.addLine(IKey.str(name)));
    }

    private void chooseFile(File file) {
        chosenFile = file;
        if (file != null) load(file.getName(), () -> ImageImport.readSource(file));
    }

    private String pixelateSideText() {
        final int side = ImageImport.PIXELATE_SIDES[pixelateSide];
        return StatCollector.translateToLocalFormatted(
            KEY + "pixelateSide",
            side == 0 ? PanelControls.translate("powertoolclassic.gui.off") : String.valueOf(side));
    }

    private String fitText() {
        return StatCollector.translateToLocalFormatted(KEY + "fit", PanelControls.translate(FIT_KEYS[settings.fit]));
    }

    private String resultText() {
        if (ImageUploads.busy()) {
            return StatCollector.translateToLocalFormatted(
                KEY + "uploading",
                ImageUploads.totalBytes == 0 ? 0 : ImageUploads.sentBytes * 100 / ImageUploads.totalBytes);
        }
        if (preparation == Preparation.PREPARING) return PanelControls.translate(KEY + "preparing");
        if (preparation == Preparation.FAILED) return StatCollector.translateToLocalFormatted(problemKey, problemArgs);
        final ImageImport.Prepared result = prepared;
        if (preparation == Preparation.PREPARED && result != null) {
            return StatCollector.translateToLocalFormatted(
                KEY + "result",
                result.width,
                result.height,
                result.frames,
                String.format(Locale.ROOT, "%.1f", result.videoBytes() / (double) ImageDisplays.BYTES_PER_MEGABYTE));
        }
        if (!ImageUploads.messageKey.isEmpty())
            return StatCollector.translateToLocalFormatted(ImageUploads.messageKey, ImageUploads.messageArgs);
        return PanelControls.translate(KEY + "choose");
    }

    private String uploadText() {
        final String text = PanelControls.translate(KEY + "upload");
        return preparation == Preparation.PREPARED && !sourceName.isEmpty() ? text + ": " + sourceName : text;
    }

    private void refresh() {
        if (!imagesFolder.isDirectory() && !imagesFolder.mkdirs()) {
            files = Collections.emptyList();
            return;
        }
        files = ImageImport.listImages(imagesFolder);
        if (chosenFile != null && !files.contains(chosenFile)) chosenFile = null;
        if (fileList == null) return;
        fileList.clearOptions()
            .options(files)
            .deleteMenu();
    }

    private void openFolder() {
        if (!imagesFolder.isDirectory()) imagesFolder.mkdirs();
        FilesUtil.openUri(imagesFolder.toURI());
    }

    public interface SourceReader {

        /** Reads the original picture; runs on the image worker thread. */
        byte[] read() throws IOException;
    }

    // The link is fetched here once to learn its shape; the server keeps only the link, and each viewer downloads it.
    private void useLink() {
        final String url = typed.trim();
        final int side = ImageImport.PIXELATE_SIDES[pixelateSide];
        final int run = ++prepareRun;
        linkBusy = true;
        sourceName = url;
        preparation = Preparation.PREPARING;
        prepared = null;
        source = null;
        ImageImport.submit(() -> {
            try {
                final ImageImport.Prepared result = ImageImport.prepareLink(url, side, true);
                ImageStore.cacheOwn(ImageLinks.cacheKey(url, side), result);
                Minecraft.getMinecraft()
                    .func_152344_a(() -> {
                        linkBusy = false;
                        if (run != prepareRun) return;
                        preparation = Preparation.NOTHING;
                        settings.pixelateSide = side;
                        settings.sharpPixels = result.nearest;
                        PowerToolClassicNetwork.CHANNEL.sendToServer(
                            PacketUpdateImageDisplay
                                .link(display, settings.copy(), markSent(), url, result.width, result.height));
                    });
            } catch (IOException | RuntimeException | OutOfMemoryError e) {
                linkDone();
                failed(run, e);
            }
        });
    }

    private void failed(int run, Throwable e) {
        if (e instanceof ImageImport.Problem problem) {
            failed(run, problem.key, problem.args);
            return;
        }
        PowerToolClassic.LOG.warn("Could not read the image {}", sourceName, e);
        failed(run, "powertoolclassic.image_display.import.unreadable");
    }

    private void linkDone() {
        Minecraft.getMinecraft()
            .func_152344_a(() -> linkBusy = false);
    }

    private void loadTyped() {
        final String text = typed.trim();
        if (text.isEmpty()) return;
        if (WebLinks.looksLikeLink(text)) {
            load(
                text,
                () -> ImageImport
                    .download(text, ImageImport.MAX_SOURCE_BYTES, ImageLimits.effective().linkAllowedHosts, true));
        } else {
            final File file = ImageImport.resolvePath(text, imagesFolder);
            load(file == null ? text : file.getName(), () -> ImageImport.readSource(file));
        }
    }

    private void load(String name, SourceReader reader) {
        sourceName = name;
        source = null;
        final int run = ++prepareRun;
        preparation = Preparation.PREPARING;
        ImageImport.submit(() -> {
            try {
                final byte[] read = reader.read();
                Minecraft.getMinecraft()
                    .func_152344_a(() -> {
                        if (run != prepareRun) return;
                        source = read;
                        prepare();
                    });
            } catch (IOException | RuntimeException | OutOfMemoryError e) {
                failed(run, e);
            }
        });
    }

    private void prepare() {
        final byte[] bytes = source;
        final int side = ImageImport.PIXELATE_SIDES[pixelateSide];
        final int run = ++prepareRun;
        preparation = Preparation.PREPARING;
        prepared = null;
        final ImageLimits limits = ImageLimits.effective();
        ImageImport.submit(() -> {
            try {
                final ImageImport.Prepared result = ImageImport.prepare(bytes, side, limits);
                if (run != prepareRun) return;
                prepared = result;
                preparation = Preparation.PREPARED;
            } catch (IOException | RuntimeException | OutOfMemoryError e) {
                failed(run, e);
            }
        });
    }

    private void failed(int run, String key, Object... args) {
        if (run != prepareRun) return;
        problemKey = key;
        problemArgs = args;
        preparation = Preparation.FAILED;
    }

    private void upload() {
        final ImageImport.Prepared result = prepared;
        if (result == null || ImageUploads.busy()) return;
        ImageUploads.start(result, this::showUploaded);
        preparation = Preparation.NOTHING;
        prepared = null;
    }

    private void showUploaded(ImageImport.Prepared uploaded) {
        settings.sharpPixels = uploaded.nearest;
        settings.pixelateSide = 0;
        send(PacketUpdateImageDisplay.IMAGE_SET, uploaded.hash);
    }

    private void clearImage() {
        send(PacketUpdateImageDisplay.IMAGE_CLEAR, null);
    }

    private void send(int imageSource, String hash) {
        PowerToolClassicNetwork.CHANNEL
            .sendToServer(new PacketUpdateImageDisplay(display, settings.copy(), markSent(), imageSource, hash));
    }

    @Override
    protected void applyLocally() {
        settings.clamp();
        display.applySettings(settings);
    }

    @Override
    protected void send() {
        send(PacketUpdateImageDisplay.IMAGE_KEEP, null);
    }
}
