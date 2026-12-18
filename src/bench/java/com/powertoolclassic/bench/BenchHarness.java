package com.powertoolclassic.bench;

import java.awt.image.BufferedImage;
import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;

import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageTypeSpecifier;
import javax.imageio.ImageWriter;
import javax.imageio.metadata.IIOMetadata;
import javax.imageio.metadata.IIOMetadataNode;
import javax.imageio.stream.ImageOutputStream;

import net.minecraft.block.Block;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiMainMenu;
import net.minecraft.client.settings.GameSettings;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ScreenShotHelper;
import net.minecraft.world.World;
import net.minecraft.world.WorldSettings;
import net.minecraft.world.WorldType;
import net.minecraftforge.common.MinecraftForge;

import org.lwjgl.opengl.Display;
import org.lwjgl.opengl.GL11;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.powertoolclassic.PowerToolClassic;
import com.powertoolclassic.client.compat.ClientMods;
import com.powertoolclassic.client.imagedisplay.ImageDiskCache;
import com.powertoolclassic.client.imagedisplay.ImageImport;
import com.powertoolclassic.client.imagedisplay.ImageStore;
import com.powertoolclassic.client.panel.OffscreenCanvas;
import com.powertoolclassic.imagedisplay.ImageDisplays;
import com.powertoolclassic.imagedisplay.ImageLimits;
import com.powertoolclassic.imagedisplay.ImageParts;
import com.powertoolclassic.imagedisplay.ImageStorage;
import com.powertoolclassic.imagedisplay.TileImageDisplay;
import com.powertoolclassic.itemdisplay.ItemDisplays;
import com.powertoolclassic.itemdisplay.TileItemDisplay;
import com.powertoolclassic.itemdisplay.TileItemDisplay.ItemSettings;
import com.powertoolclassic.recipe.RecipeDisplays;
import com.powertoolclassic.recipe.TileRecipeDisplay;
import com.powertoolclassic.sign.HoloSigns;
import com.powertoolclassic.sign.SignType;
import com.powertoolclassic.sign.TileHoloSignLines;
import com.powertoolclassic.status.MachineStatus;
import com.powertoolclassic.status.TileMachineStatus;
import com.powertoolclassic.status.TileMachineStatus.StatusSettings;

import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.Loader;
import cpw.mods.fml.common.Mod;
import cpw.mods.fml.common.event.FMLInitializationEvent;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;

@Mod(modid = "ptcbench", version = "1.0", name = "PTCBench", acceptedMinecraftVersions = "[1.7.10]")
public class BenchHarness {

    private static final int WARMUP_FRAMES_MIN = 30;
    private static final int MEASURE_FRAMES = 90;
    private static final int CLEAR_SETTLE_TICKS = 10;
    private static final long SCENARIO_TIMEOUT_MS = 90_000L;
    private static final long TOTAL_TIMEOUT_MS = 900_000L;

    private static final double PLAYER_X = 0.5, PLAYER_Y = 10.0, PLAYER_Z = 0.5;
    private static final float PLAYER_YAW = 180.0F, PLAYER_PITCH = 0.0F;
    private static final int WALL_Z = -12;
    private static final int CLOSE_Z = -6;
    private static final float SWAY_DEGREES = 25.0F;

    private enum Phase {
        IDLE,
        WAIT_MENU,
        WAIT_WORLD,
        PREPARE_ASSETS,
        SCENARIO_SETUP,
        SCENARIO_SETTLE,
        SCENARIO_WARMUP,
        SCENARIO_MEASURE,
        DONE
    }

    private interface ScenarioBuilder {

        void build(World world, EntityPlayerMP player);
    }

    private static class Scenario {

        final String name;
        final int warmupTicks;
        final ScenarioBuilder builder;

        Scenario(String name, int warmupTicks, ScenarioBuilder builder) {
            this.name = name;
            this.warmupTicks = warmupTicks;
            this.builder = builder;
        }
    }

    private static class BenchImage {

        final String hash;
        final int width, height, frames;

        BenchImage(String hash, int width, int height, int frames) {
            this.hash = hash;
            this.width = width;
            this.height = height;
            this.frames = frames;
        }
    }

    private static volatile float swayDegrees;
    private volatile Phase phase = Phase.IDLE;
    private boolean launched;
    private volatile boolean clientSetupDone;
    private volatile boolean assetsReady;
    private boolean settingsSaved;
    private boolean origVsync;
    private int origLimitFps;
    private boolean origPauseLostFocus;

    private long benchStartMs;
    private long phaseStartMs;
    private int tickCounter;
    private volatile int scenarioIndex;
    private volatile boolean abortRequested;

    private final List<Scenario> scenarios = new ArrayList<>();
    private final List<String> recipeJsons = new ArrayList<>();
    private final List<BenchImage> staticImages = new ArrayList<>();
    private final List<BenchImage> gifImages = new ArrayList<>();
    private final List<ItemStack> sampleItems = new ArrayList<>();
    private final List<String> createdImageHashes = new ArrayList<>();
    private final List<String> onlyScenarios = new ArrayList<>();

    private long lastFrameNs;
    private final long[] frameDeltas = new long[MEASURE_FRAMES];
    private int frameCount;
    private double warmupMaxMs;
    private boolean headerWritten;
    private File reportFile;

    @Mod.EventHandler
    public void init(FMLInitializationEvent event) {
        if (!event.getSide()
            .isClient()) return;
        final File mcDir = Minecraft.getMinecraft().mcDataDir;
        final File flag = new File(mcDir, "ptc_bench.flag");
        if (!flag.isFile()) return;
        readOnlyList(flag);
        reportFile = new File(mcDir, "ptc_bench_report.txt");
        phase = Phase.WAIT_MENU;
        FMLCommonHandler.instance()
            .bus()
            .register(this);
        MinecraftForge.EVENT_BUS.register(this);
        PowerToolClassic.LOG.info("PTCBench initialized and waiting for main menu");
    }

    @SubscribeEvent
    public void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END || phase != Phase.WAIT_MENU || launched) return;
        final Minecraft mc = Minecraft.getMinecraft();
        if (!(mc.currentScreen instanceof GuiMainMenu) || mc.loadingScreen == null) return;
        launched = true;
        final File worldDir = new File(new File(mc.mcDataDir, "saves"), "ptc_bench");
        deleteRecursive(worldDir);
        phase = Phase.WAIT_WORLD;
        mc.launchIntegratedServer(
            "ptc_bench",
            "ptc_bench",
            new WorldSettings(0L, WorldSettings.GameType.CREATIVE, false, false, WorldType.FLAT));
    }

    @SubscribeEvent
    public void onClientRenderTick(TickEvent.RenderTickEvent event) {
        if (event.phase != TickEvent.Phase.START || phase == Phase.IDLE || phase == Phase.DONE) return;
        final Minecraft mc = Minecraft.getMinecraft();
        if (abortRequested) {
            shutdownBench(mc);
            return;
        }
        if (mc.thePlayer != null && mc.theWorld != null && phase.ordinal() >= Phase.WAIT_WORLD.ordinal()) {
            if (!clientSetupDone) {
                clientSetupDone = true;
                if (mc.currentScreen != null) mc.displayGuiScreen(null);
                applyClientSettings(mc);
            }
            if (assetsReady && !headerWritten) {
                writeHeader(mc);
            }
            if (phase.ordinal() >= Phase.PREPARE_ASSETS.ordinal()) {
                pinClientCamera(mc);
            }
        }

        if (phase != Phase.SCENARIO_WARMUP && phase != Phase.SCENARIO_MEASURE) return;

        final long now = System.nanoTime();
        if (lastFrameNs != 0L) {
            final long delta = now - lastFrameNs;
            if (phase == Phase.SCENARIO_WARMUP) {
                final double ms = delta / 1_000_000.0;
                if (ms > warmupMaxMs) warmupMaxMs = ms;
                frameCount++;
            } else if (phase == Phase.SCENARIO_MEASURE) {
                if (frameCount < MEASURE_FRAMES) {
                    frameDeltas[frameCount++] = delta;
                }
                if (frameCount >= MEASURE_FRAMES) {
                    finishScenario(mc);
                }
            }
        }
        lastFrameNs = now;
    }

    @SubscribeEvent
    public void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || phase == Phase.IDLE || phase == Phase.DONE) return;
        final MinecraftServer server = MinecraftServer.getServer();
        if (server == null || server.worldServers == null || server.worldServers.length == 0) return;
        final World world = server.worldServers[0];
        if (world.playerEntities.isEmpty()) return;
        final EntityPlayerMP player = (EntityPlayerMP) world.playerEntities.get(0);
        final Minecraft mc = Minecraft.getMinecraft();

        if (phase == Phase.WAIT_WORLD) {
            if (mc.theWorld == null || mc.thePlayer == null || !clientSetupDone) return;
            benchStartMs = System.currentTimeMillis();
            setupServerWorld(world, player);
            phase = Phase.PREPARE_ASSETS;
            phaseStartMs = System.currentTimeMillis();
            tickCounter = 0;
            return;
        }

        if (System.currentTimeMillis() - benchStartMs > TOTAL_TIMEOUT_MS) {
            PowerToolClassic.LOG.warn("PTCBench reached total timeout, shutting down");
            appendLine("ABORTED: total timeout exceeded");
            abortRequested = true;
            return;
        }

        pinServerPlayer(player, false);

        switch (phase) {
            case PREPARE_ASSETS -> {
                if (tickCounter == 0) {
                    prepareAssets(mc, player);
                    buildScenarios();
                }
                if (++tickCounter >= 40) {
                    scenarioIndex = 0;
                    enterScenarioSetup(world);
                }
            }
            case SCENARIO_SETUP -> {
                clearArea(world);
                phase = Phase.SCENARIO_SETTLE;
                tickCounter = 0;
            }
            case SCENARIO_SETTLE -> {
                if (++tickCounter >= CLEAR_SETTLE_TICKS) {
                    final Scenario sc = scenarios.get(scenarioIndex);
                    sc.builder.build(world, player);
                    swayDegrees = sc.name.contains("_sway") ? SWAY_DEGREES : 0;
                    lastFrameNs = 0L;
                    frameCount = 0;
                    warmupMaxMs = 0.0;
                    tickCounter = 0;
                    phaseStartMs = System.currentTimeMillis();
                    phase = Phase.SCENARIO_WARMUP;
                }
            }
            case SCENARIO_WARMUP -> {
                tickCounter++;
                final Scenario sc = scenarios.get(scenarioIndex);
                if (System.currentTimeMillis() - phaseStartMs > SCENARIO_TIMEOUT_MS) {
                    appendLine(String.format(Locale.ROOT, "%-24s TIMEOUT during warmup", sc.name));
                    advanceScenario(mc, world);
                } else if (tickCounter >= sc.warmupTicks && frameCount >= WARMUP_FRAMES_MIN) {
                    lastFrameNs = System.nanoTime();
                    frameCount = 0;
                    phaseStartMs = System.currentTimeMillis();
                    phase = Phase.SCENARIO_MEASURE;
                }
            }
            case SCENARIO_MEASURE -> {
                if (System.currentTimeMillis() - phaseStartMs > SCENARIO_TIMEOUT_MS) {
                    final Scenario sc = scenarios.get(scenarioIndex);
                    appendLine(
                        String.format(
                            Locale.ROOT,
                            "%-24s TIMEOUT during measure (%d/%d frames)",
                            sc.name,
                            frameCount,
                            MEASURE_FRAMES));
                    advanceScenario(mc, world);
                }
            }
            default -> {}
        }
    }

    private void readOnlyList(File flag) {
        try (BufferedReader reader = new BufferedReader(
            new InputStreamReader(new FileInputStream(flag), StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                final String name = line.trim();
                if (!name.isEmpty() && !"bench".equals(name)) onlyScenarios.add(name);
            }
        } catch (IOException e) {
            PowerToolClassic.LOG.warn("Failed reading the bench flag", e);
        }
    }

    private void enterScenarioSetup(World world) {
        if (scenarioIndex >= scenarios.size()) {
            abortRequested = true;
            return;
        }
        phase = Phase.SCENARIO_SETUP;
        phaseStartMs = System.currentTimeMillis();
    }

    private void advanceScenario(Minecraft mc, World world) {
        scenarioIndex++;
        if (scenarioIndex >= scenarios.size()) {
            abortRequested = true;
        } else {
            enterScenarioSetup(world);
        }
    }

    private void finishScenario(Minecraft mc) {
        final Scenario sc = scenarios.get(scenarioIndex);
        final long[] sorted = Arrays.copyOf(frameDeltas, MEASURE_FRAMES);
        Arrays.sort(sorted);

        long totalNs = 0L;
        for (long d : sorted) totalNs += d;
        final double avgMs = totalNs / (double) MEASURE_FRAMES / 1_000_000.0;
        final double avgFps = 1000.0 / avgMs;

        final double p50Ms = sorted[MEASURE_FRAMES / 2] / 1_000_000.0;
        final double p95Ms = sorted[(int) (MEASURE_FRAMES * 0.95)] / 1_000_000.0;
        final double p99Ms = sorted[(int) (MEASURE_FRAMES * 0.99)] / 1_000_000.0;
        final double maxMs = sorted[MEASURE_FRAMES - 1] / 1_000_000.0;
        final int worstCount = Math.max(1, MEASURE_FRAMES / 100);
        long worstNs = 0L;
        for (int i = MEASURE_FRAMES - worstCount; i < MEASURE_FRAMES; i++) worstNs += sorted[i];
        final double low1Fps = 1000.0 / (worstNs / (double) worstCount / 1_000_000.0);

        final double canvasMb = OffscreenCanvas.BUDGET.usedBytes / (1024.0 * 1024.0);
        final int canvasCount = OffscreenCanvas.BUDGET.count();
        final double imgMb = ImageStore.BUDGET.usedBytes / (1024.0 * 1024.0);
        final int imgCount = ImageStore.BUDGET.count();
        final double thumbMb = ImageStore.THUMBNAIL_BUDGET.usedBytes / (1024.0 * 1024.0);
        final int tiles = mc.theWorld == null ? 0 : mc.theWorld.loadedTileEntityList.size();
        final double mspt = readServerMspt();

        final String line = String.format(
            Locale.ROOT,
            "%-24s avgFPS=%6.1f worst1%%=%6.1f avg=%5.2fms p50=%5.2fms p95=%5.2fms p99=%5.2fms max=%6.2fms warmMax=%7.1fms | canvas=%2d(%.1fMB) img=%2d(%.1f+%.1fMB) mspt=%5.2fms tiles=%3d",
            sc.name,
            avgFps,
            low1Fps,
            avgMs,
            p50Ms,
            p95Ms,
            p99Ms,
            maxMs,
            warmupMaxMs,
            canvasCount,
            canvasMb,
            imgCount,
            imgMb,
            thumbMb,
            mspt,
            tiles);
        ScreenShotHelper.saveScreenshot(
            mc.mcDataDir,
            "ptc_bench_" + sc.name + ".png",
            mc.displayWidth,
            mc.displayHeight,
            mc.getFramebuffer());
        PowerToolClassic.LOG.info("BENCH {}", line);
        appendLine(line);

        scenarioIndex++;
        if (scenarioIndex >= scenarios.size()) {
            shutdownBench(mc);
        } else {
            phase = Phase.SCENARIO_SETUP;
        }
    }

    private static double readServerMspt() {
        final MinecraftServer server = MinecraftServer.getServer();
        if (server == null || server.tickTimeArray == null || server.tickTimeArray.length == 0) return 0.0;
        long sum = 0L;
        for (long t : server.tickTimeArray) sum += t;
        return (sum / (double) server.tickTimeArray.length) / 1_000_000.0;
    }

    private void applyClientSettings(Minecraft mc) {
        if (!settingsSaved) {
            origVsync = mc.gameSettings.enableVsync;
            origLimitFps = mc.gameSettings.limitFramerate;
            origPauseLostFocus = mc.gameSettings.pauseOnLostFocus;
            settingsSaved = true;
        }
        mc.gameSettings.enableVsync = false;
        Display.setVSyncEnabled(false);
        final int maxFps = Math.round(GameSettings.Options.FRAMERATE_LIMIT.getValueMax());
        mc.gameSettings.limitFramerate = maxFps;
        mc.gameSettings.pauseOnLostFocus = false;
        pinClientCamera(mc);
    }

    private void setupServerWorld(World world, EntityPlayerMP player) {
        world.getGameRules()
            .setOrCreateGameRule("doDaylightCycle", "false");
        world.getGameRules()
            .setOrCreateGameRule("doMobSpawning", "false");
        world.setWorldTime(6000L);
        world.getWorldInfo()
            .setRaining(false);
        world.getWorldInfo()
            .setThundering(false);

        player.capabilities.allowFlying = true;
        player.capabilities.isFlying = true;
        player.sendPlayerAbilities();
        pinServerPlayer(player, true);
    }

    private static void pinServerPlayer(EntityPlayerMP player, boolean forceTeleport) {
        player.motionX = player.motionY = player.motionZ = 0;
        if (forceTeleport || player.getDistanceSq(PLAYER_X, PLAYER_Y, PLAYER_Z) > 0.25) {
            player.setPositionAndRotation(PLAYER_X, PLAYER_Y, PLAYER_Z, PLAYER_YAW, PLAYER_PITCH);
            if (player.playerNetServerHandler != null) {
                player.playerNetServerHandler.setPlayerLocation(PLAYER_X, PLAYER_Y, PLAYER_Z, PLAYER_YAW, PLAYER_PITCH);
            }
        }
    }

    private static void pinClientCamera(Minecraft mc) {
        final double eyeY = PLAYER_Y + mc.thePlayer.yOffset;
        mc.thePlayer.motionX = mc.thePlayer.motionY = mc.thePlayer.motionZ = 0;
        mc.thePlayer.lastTickPosX = mc.thePlayer.prevPosX = mc.thePlayer.posX = PLAYER_X;
        mc.thePlayer.lastTickPosY = mc.thePlayer.prevPosY = mc.thePlayer.posY = eyeY;
        mc.thePlayer.lastTickPosZ = mc.thePlayer.prevPosZ = mc.thePlayer.posZ = PLAYER_Z;
        final float yaw = PLAYER_YAW + swayDegrees * (float) Math.sin(System.nanoTime() / 400_000_000.0);
        mc.thePlayer.rotationYaw = mc.thePlayer.prevRotationYaw = yaw;
        mc.thePlayer.rotationPitch = mc.thePlayer.prevRotationPitch = PLAYER_PITCH;
        mc.thePlayer.rotationYawHead = mc.thePlayer.prevRotationYawHead = yaw;
    }

    private void prepareAssets(Minecraft mc, EntityPlayerMP player) {
        loadRecipes(mc);
        prepareSampleItems();
        prepareBenchImages(mc, player);
        assetsReady = true;
    }

    private void loadRecipes(Minecraft mc) {
        recipeJsons.clear();
        final File bookmarks = new File(mc.mcDataDir, "saves/NEI/global/bookmarks.ini");
        if (!bookmarks.isFile()) return;
        final JsonParser parser = new JsonParser();
        try (BufferedReader reader = new BufferedReader(
            new InputStreamReader(new FileInputStream(bookmarks), StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                final String trimmed = line.trim();
                if (trimmed.isEmpty() || trimmed.startsWith(";")) continue;
                try {
                    final JsonElement el = parser.parse(trimmed);
                    if (el.isJsonObject()) {
                        final JsonObject obj = el.getAsJsonObject();
                        if (obj.has("recipeId") && obj.get("recipeId")
                            .isJsonObject()) {
                            final String r = obj.get("recipeId")
                                .toString();
                            if (TileRecipeDisplay.isStorableRecipe(r)) recipeJsons.add(r);
                        }
                    }
                } catch (RuntimeException ignored) {}
            }
        } catch (IOException e) {
            PowerToolClassic.LOG.warn("Failed reading bookmarks.ini for bench", e);
        }
    }

    private void prepareSampleItems() {
        sampleItems.clear();
        final Item[] baseItems = { Items.diamond_sword, Items.diamond_pickaxe, Items.bow, Items.golden_apple,
            Items.ender_pearl, Items.blaze_rod, Items.nether_star, Item.getItemFromBlock(Blocks.beacon),
            Item.getItemFromBlock(Blocks.enchanting_table), Item.getItemFromBlock(Blocks.ender_chest),
            Item.getItemFromBlock(Blocks.diamond_block), Item.getItemFromBlock(Blocks.anvil) };
        for (int i = 0; i < 48; i++) {
            final ItemStack stack = new ItemStack(baseItems[i % baseItems.length]);
            if (i % 3 == 0 && stack.getItem() == Items.diamond_sword) {
                stack.addEnchantment(Enchantment.sharpness, 5);
                stack.addEnchantment(Enchantment.unbreaking, 3);
                stack.addEnchantment(Enchantment.looting, 3);
            } else if (i % 3 == 1 && stack.getItem() == Items.diamond_pickaxe) {
                stack.addEnchantment(Enchantment.efficiency, 5);
                stack.addEnchantment(Enchantment.fortune, 3);
            } else if (stack.getItem() == Items.golden_apple && i % 2 == 0) {
                stack.setItemDamage(1);
            }
            stack.setStackDisplayName("\u00a7bBench Item #" + (i + 1) + " \u6d4b\u8bd5\u7269\u54c1");
            sampleItems.add(stack);
        }
    }

    private void prepareBenchImages(Minecraft mc, EntityPlayerMP player) {
        staticImages.clear();
        gifImages.clear();
        createdImageHashes.clear();
        final ImageLimits limits = ImageLimits.configured();

        for (int i = 0; i < 24; i++) {
            try {
                final byte[] png = makeGradientPng(512, 512, i);
                final ImageImport.Prepared prep = ImageImport.prepare(png, 0, limits);
                ImageStore.cacheOwn(prep.hash, prep);
                ImageStorage.store(prep.hash, prep.image, (problem, info, bytes) -> {
                    if (problem == null && info != null) {
                        ImageStorage.INDEX
                            .add(prep.hash, player.getUniqueID(), bytes, info, System.currentTimeMillis());
                    }
                });
                createdImageHashes.add(prep.hash);
                staticImages.add(new BenchImage(prep.hash, prep.width, prep.height, prep.frames));
            } catch (IOException e) {
                PowerToolClassic.LOG.warn("Bench static image {} failed", i, e);
            }
        }

        for (int i = 0; i < 8; i++) {
            try {
                final byte[] gif = makeAnimatedGif(256, 256, 16, i);
                final ImageImport.Prepared prep = ImageImport.prepare(gif, 0, limits);
                ImageStore.cacheOwn(prep.hash, prep);
                ImageStorage.store(prep.hash, prep.image, (problem, info, bytes) -> {
                    if (problem == null && info != null) {
                        ImageStorage.INDEX
                            .add(prep.hash, player.getUniqueID(), bytes, info, System.currentTimeMillis());
                    }
                });
                createdImageHashes.add(prep.hash);
                gifImages.add(new BenchImage(prep.hash, prep.width, prep.height, prep.frames));
            } catch (IOException e) {
                PowerToolClassic.LOG.warn("Bench gif image {} failed", i, e);
            }
        }
    }

    private static byte[] makeGradientPng(int w, int h, int seed) throws IOException {
        final BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                final int r = (x * 3 + seed * 37) & 0xFF;
                final int g = (y * 5 + seed * 53) & 0xFF;
                final int b = ((x ^ y) + seed * 71) & 0xFF;
                img.setRGB(x, y, (0xFF << 24) | (r << 16) | (g << 8) | b);
            }
        }
        final ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(img, "png", out);
        return out.toByteArray();
    }

    private static byte[] makeAnimatedGif(int w, int h, int frames, int seed) throws IOException {
        final Iterator<ImageWriter> writers = ImageIO.getImageWritersByFormatName("gif");
        final ImageWriter writer = writers.next();
        final ByteArrayOutputStream out = new ByteArrayOutputStream();
        final String format = "javax_imageio_gif_image_1.0";
        try (ImageOutputStream stream = ImageIO.createImageOutputStream(out)) {
            writer.setOutput(stream);
            writer.prepareWriteSequence(null);
            for (int f = 0; f < frames; f++) {
                final BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
                for (int y = 0; y < h; y++) {
                    for (int x = 0; x < w; x++) {
                        final int r = (x * 2 + f * 19 + seed * 29) & 0xFF;
                        final int g = (y * 2 + f * 11 + seed * 43) & 0xFF;
                        final int b = ((x + y + f * 23) + seed * 61) & 0xFF;
                        img.setRGB(x, y, (r << 16) | (g << 8) | b);
                    }
                }
                final IIOMetadata meta = writer
                    .getDefaultImageMetadata(ImageTypeSpecifier.createFromRenderedImage(img), null);
                final IIOMetadataNode root = (IIOMetadataNode) meta.getAsTree(format);
                final IIOMetadataNode ctrl = (IIOMetadataNode) root.getElementsByTagName("GraphicControlExtension")
                    .item(0);
                ctrl.setAttribute("delayTime", "5");
                ctrl.setAttribute("disposalMethod", "none");
                meta.setFromTree(format, root);
                writer.writeToSequence(new IIOImage(img, null, meta), null);
            }
            writer.endWriteSequence();
        } finally {
            writer.dispose();
        }
        return out.toByteArray();
    }

    private void buildScenarios() {
        scenarios.clear();
        scenarios.add(new Scenario("01_baseline_empty", 40, (w, p) -> {}));
        scenarios.add(new Scenario("02_signs_plain_64", 40, (w, p) -> placePlainSigns(w, 8, 8, 2, false, true, true)));
        scenarios.add(new Scenario("02s_signs_64_sway", 40, (w, p) -> placePlainSigns(w, 8, 8, 2, false, true, true)));
        scenarios
            .add(new Scenario("02a_signs_64_bg_only", 40, (w, p) -> placePlainSigns(w, 8, 8, 2, false, true, false)));
        scenarios.add(
            new Scenario("02b_signs_64_shadow_only", 40, (w, p) -> placePlainSigns(w, 8, 8, 2, false, false, true)));
        scenarios
            .add(new Scenario("02c_signs_64_neither", 40, (w, p) -> placePlainSigns(w, 8, 8, 2, false, false, false)));
        scenarios
            .add(new Scenario("03_signs_plain_192", 20, (w, p) -> placePlainSigns(w, 16, 12, 1, false, true, true)));
        scenarios.add(
            new Scenario("03c_signs_192_neither", 20, (w, p) -> placePlainSigns(w, 16, 12, 1, false, false, false)));
        scenarios.add(new Scenario("04_signs_json_100", 40, (w, p) -> placeJsonSigns(w, 10, 10, 2)));
        scenarios.add(new Scenario("05_signs_effect_64", 80, (w, p) -> placePlainSigns(w, 8, 8, 2, true, true, true)));
        scenarios.add(new Scenario("06_recipes_32", 140, (w, p) -> placeRecipes(w, 8, 4, 2)));
        scenarios.add(new Scenario("07_recipes_48_overcap", 160, (w, p) -> placeRecipes(w, 12, 4, 2)));
        scenarios.add(new Scenario("08_items_48_3d_tooltip", 120, (w, p) -> placeItems(w, 8, 6, 2, 100)));
        scenarios.add(new Scenario("09_items_48_translucent", 120, (w, p) -> placeItems(w, 8, 6, 2, 55)));
        scenarios.add(new Scenario("10_status_48_waila", 120, (w, p) -> placeStatuses(w, p, 8, 6, 2, 100)));
        scenarios.add(new Scenario("11_status_48_translucent", 120, (w, p) -> placeStatuses(w, p, 8, 6, 2, 50)));
        scenarios.add(new Scenario("12_images_24_static_512", 160, (w, p) -> placeStaticImages(w, p, 6, 4, 3)));
        scenarios.add(new Scenario("13_images_8_gif_256", 160, (w, p) -> placeGifImages(w, p, 4, 2, 4)));
        scenarios.add(new Scenario("14_mixed_factory_wall", 160, this::placeMixedFactory));
        scenarios.add(new Scenario("15_signs_close_look", 40, this::placeCloseSigns));
        if (!onlyScenarios.isEmpty())
            scenarios.removeIf(s -> !s.name.startsWith("01_") && !onlyScenarios.contains(s.name));
    }

    private static void clearArea(World world) {
        for (int x = -18; x <= 18; x++) {
            for (int y = 4; y <= 22; y++) {
                for (int z = -16; z <= -6; z++) {
                    if (!world.isAirBlock(x, y, z)) {
                        world.setBlockToAir(x, y, z);
                    }
                }
            }
        }
    }

    private void placePlainSigns(World world, int cols, int rows, int step, boolean effects, boolean bg,
        boolean shadow) {
        final Block block = HoloSigns.BLOCKS.get(SignType.PLAIN);
        final int startX = -((cols - 1) * step) / 2;
        final int startY = 5;
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) {
                final int x = startX + c * step;
                final int y = startY + r * step;
                placePlainSignAt(world, block, x, y, WALL_Z, r * cols + c, effects, bg, shadow);
            }
        }
    }

    private static void placePlainSignAt(World world, Block block, int x, int y, int z, int idx, boolean effects,
        boolean bg, boolean shadow) {
        world.setBlock(x, y, z, block, 0, 2);
        final TileEntity te = world.getTileEntity(x, y, z);
        if (!(te instanceof TileHoloSignLines sign)) return;
        final List<String> lines = new ArrayList<>();
        if (effects) {
            for (int i = 0; i < 8; i++) {
                final String fx = (i % 2 == 0) ? "&{er}" : "&{nf}";
                lines.add(fx + "Line " + i + " \u4ea7\u7ebf #" + idx + " \u5728\u7ebf:{online}");
            }
        } else {
            lines.add("&e&lProduction Line #" + idx + " &b\u4ea7\u7ebf\u6807\u8bc6");
            lines.add("&a\u73a9\u5bb6: &f{player} &7| &6\u5728\u7ebf: &e{online}");
            lines.add("&b\u8f93\u5165: &f4x Iron Plate + 2x Circuit");
            lines.add("&d\u8f93\u51fa: &f1x Advanced Alloy \u6210\u54c1");
            lines.add("&c\u8b66\u544a: &lKeep Power Above 80% \u7535\u529b\u76d1\u63a7");
            lines.add("&9\u901f\u7387: &f128 items/s &7| &3\u7b49\u7ea7: IV");
            lines.add("&2\u72b6\u6001: &aRUNNING &7| &5\u7f13\u5b58: OK");
            lines.add("&6\u914d\u65b9: &fGT Assembler #042");
            lines.add("&f\u4e2d\u6587\u6df7\u5408\u82f1\u6587 Mixed Text &nUnderline");
            lines.add("&8[Node " + x + "," + y + "," + z + "]");
        }
        sign.content = lines;
        sign.renderBackground = bg;
        sign.dropShadow = shadow;
        sign.lockDirection = false;
        sign.hasPlaceholders = true;
        sign.needsRefresh = true;
        sign.refreshShownLines();
        sign.markDirty();
        world.markBlockForUpdate(x, y, z);
    }

    private void placeJsonSigns(World world, int cols, int rows, int step) {
        final Block block = HoloSigns.BLOCKS.get(SignType.RAW_JSON);
        final int startX = -((cols - 1) * step) / 2;
        final int startY = 5;
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) {
                final int x = startX + c * step;
                final int y = startY + r * step;
                placeJsonSignAt(world, block, x, y, WALL_Z, r * cols + c);
            }
        }
    }

    private static void placeJsonSignAt(World world, Block block, int x, int y, int z, int idx) {
        world.setBlock(x, y, z, block, 0, 2);
        final TileEntity te = world.getTileEntity(x, y, z);
        if (!(te instanceof TileHoloSignLines sign)) return;
        final List<String> lines = new ArrayList<>();
        for (int i = 0; i < 8; i++) {
            lines.add(
                "{\"text\":\"JSON #" + idx
                    + " Row "
                    + i
                    + " \u6d4b\u8bd5\u6587\u672c\",\"color\":\"aqua\",\"bold\":true,"
                    + "\"hoverEvent\":{\"action\":\"show_text\",\"value\":\"Hover details #"
                    + idx
                    + "\"},"
                    + "\"clickEvent\":{\"action\":\"run_command\",\"value\":\"/help\"}}");
        }
        sign.content = lines;
        sign.renderBackground = true;
        sign.dropShadow = true;
        sign.lockDirection = false;
        sign.needsRefresh = true;
        sign.refreshShownLines();
        sign.markDirty();
        world.markBlockForUpdate(x, y, z);
    }

    private void placeRecipes(World world, int cols, int rows, int step) {
        if (recipeJsons.isEmpty()) return;
        final int startX = -((cols - 1) * step) / 2;
        final int startY = 6;
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) {
                final int x = startX + c * step;
                final int y = startY + r * step;
                placeRecipeAt(world, x, y, WALL_Z, r * cols + c);
            }
        }
    }

    private void placeRecipeAt(World world, int x, int y, int z, int idx) {
        world.setBlock(x, y, z, RecipeDisplays.block, 0, 2);
        final TileEntity te = world.getTileEntity(x, y, z);
        if (!(te instanceof TileRecipeDisplay display)) return;
        display.recipe = recipeJsons.get(idx % recipeJsons.size());
        final TileRecipeDisplay.RecipeSettings s = display.settings.copy();
        s.lockDirection = false;
        s.itemTooltips = true;
        display.applySettings(s);
        display.changed();
    }

    private void placeItems(World world, int cols, int rows, int step, int opacity) {
        final int startX = -((cols - 1) * step) / 2;
        final int startY = 5;
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) {
                final int x = startX + c * step;
                final int y = startY + r * step;
                placeItemAt(world, x, y, WALL_Z, r * cols + c, opacity);
            }
        }
    }

    private void placeItemAt(World world, int x, int y, int z, int idx, int opacity) {
        world.setBlock(x, y, z, ItemDisplays.block, 0, 2);
        final TileEntity te = world.getTileEntity(x, y, z);
        if (!(te instanceof TileItemDisplay display)) return;
        display.setItem(sampleItems.get(idx % sampleItems.size()));
        final ItemSettings s = display.settings.copy();
        s.itemView = ItemSettings.VIEW_MODEL;
        s.spin = true;
        s.showTooltip = true;
        s.tooltipOnLook = false;
        s.showAdvanced = true;
        s.backgroundOpacity = opacity;
        s.lockDirection = false;
        display.applySettings(s);
        display.changed();
    }

    private void placeStatuses(World world, EntityPlayerMP player, int cols, int rows, int step, int opacity) {
        final int startX = -((cols - 1) * step) / 2;
        final int startY = 5;
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) {
                final int x = startX + c * step;
                final int y = startY + r * step;
                placeStatusAt(world, x, y, WALL_Z, opacity);
            }
        }
    }

    private static void placeStatusAt(World world, int x, int y, int z, int opacity) {
        world.setBlock(x, y, z - 1, Blocks.furnace, 3, 2);
        world.setBlock(x, y, z, MachineStatus.block, 0, 2);
        final TileEntity te = world.getTileEntity(x, y, z);
        if (!(te instanceof TileMachineStatus display)) return;
        final StatusSettings s = display.settings.copy();
        s.mountSide = 3;
        s.backgroundOpacity = opacity;
        display.applySettings(s);
        display.bind(x, y, z - 1, true);
    }

    private void placeStaticImages(World world, EntityPlayerMP player, int cols, int rows, int step) {
        if (staticImages.isEmpty()) return;
        final int startX = -((cols - 1) * step) / 2;
        final int startY = 5;
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) {
                final int x = startX + c * step;
                final int y = startY + r * step;
                final BenchImage img = staticImages.get((r * cols + c) % staticImages.size());
                placeImageAt(world, player, x, y, WALL_Z, img);
            }
        }
    }

    private void placeGifImages(World world, EntityPlayerMP player, int cols, int rows, int step) {
        if (gifImages.isEmpty()) return;
        final int startX = -((cols - 1) * step) / 2;
        final int startY = 7;
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) {
                final int x = startX + c * step;
                final int y = startY + r * step;
                final BenchImage img = gifImages.get((r * cols + c) % gifImages.size());
                placeImageAt(world, player, x, y, WALL_Z, img);
            }
        }
    }

    private static void placeImageAt(World world, EntityPlayerMP player, int x, int y, int z, BenchImage img) {
        world.setBlock(x, y, z, ImageDisplays.block, 0, 2);
        final TileEntity te = world.getTileEntity(x, y, z);
        if (!(te instanceof TileImageDisplay display)) return;
        display.setImage(img.hash, img.width, img.height, img.frames, player.getUniqueID());
        display.changed();
    }

    private void placeCloseSigns(World world, EntityPlayerMP player) {
        final Block plainBlock = HoloSigns.BLOCKS.get(SignType.PLAIN);
        final Block jsonBlock = HoloSigns.BLOCKS.get(SignType.RAW_JSON);
        placePlainSignAt(world, plainBlock, -3, 10, CLOSE_Z, 0, false, true, true);
        placePlainSignAt(world, plainBlock, 3, 10, CLOSE_Z, 1, false, false, false);
        placeJsonSignAt(world, jsonBlock, 0, 7, CLOSE_Z, 2);
    }

    private void placeMixedFactory(World world, EntityPlayerMP player) {
        final Block plainBlock = HoloSigns.BLOCKS.get(SignType.PLAIN);
        final Block jsonBlock = HoloSigns.BLOCKS.get(SignType.RAW_JSON);
        int idx = 0;
        for (int r = 0; r < 8; r++) {
            for (int c = 0; c < 16; c++) {
                final int x = -15 + c * 2;
                final int y = 5 + r * 2;
                if (idx < 24) {
                    placePlainSignAt(world, plainBlock, x, y, WALL_Z, idx, false, true, true);
                } else if (idx < 36) {
                    placeJsonSignAt(world, jsonBlock, x, y, WALL_Z, idx);
                } else if (idx < 48) {
                    placePlainSignAt(world, plainBlock, x, y, WALL_Z, idx, true, true, true);
                } else if (idx < 72 && !recipeJsons.isEmpty()) {
                    placeRecipeAt(world, x, y, WALL_Z, idx);
                } else if (idx < 96) {
                    placeItemAt(world, x, y, WALL_Z, idx, 100);
                } else if (idx < 120) {
                    placeStatusAt(world, x, y, WALL_Z, 100);
                } else if (!staticImages.isEmpty()) {
                    placeImageAt(world, player, x, y, WALL_Z, staticImages.get(idx % staticImages.size()));
                }
                idx++;
            }
        }
    }

    private void writeHeader(Minecraft mc) {
        if (headerWritten) return;
        headerWritten = true;
        final String renderer = GL11.glGetString(GL11.GL_RENDERER);
        final String glVersion = GL11.glGetString(GL11.GL_VERSION);
        final boolean angelica = Loader.isModLoaded("angelica");
        final StringBuilder sb = new StringBuilder();
        sb.append("=== PowerToolClassic Performance Benchmark ===\n");
        sb.append("GL_RENDERER=")
            .append(renderer)
            .append('\n');
        sb.append("GL_VERSION=")
            .append(glVersion)
            .append('\n');
        sb.append("Resolution=")
            .append(mc.displayWidth)
            .append('x')
            .append(mc.displayHeight)
            .append('\n');
        sb.append("RenderDistanceChunks=")
            .append(mc.gameSettings.renderDistanceChunks)
            .append(" LimitFPS=")
            .append(mc.gameSettings.limitFramerate)
            .append(" BelowMax=")
            .append(mc.isFramerateLimitBelowMax())
            .append(" VSync=")
            .append(mc.gameSettings.enableVsync)
            .append('\n');
        sb.append("Mods: nei=")
            .append(ClientMods.neiLoaded)
            .append(" gtnlLib=")
            .append(ClientMods.gtnlLibLoaded)
            .append(" chromatic=")
            .append(ClientMods.chromaticTooltipsLoaded)
            .append(" angelica=")
            .append(angelica)
            .append('\n');
        sb.append("LoadedAssets: recipes=")
            .append(recipeJsons.size())
            .append(" staticImages=")
            .append(staticImages.size())
            .append(" gifImages=")
            .append(gifImages.size())
            .append('\n');
        sb.append("----------------------------------------------\n");
        try (Writer w = new OutputStreamWriter(new FileOutputStream(reportFile, false), StandardCharsets.UTF_8)) {
            w.write(sb.toString());
        } catch (IOException e) {
            PowerToolClassic.LOG.error("Failed writing bench report header", e);
        }
    }

    private void appendLine(String line) {
        try (Writer w = new OutputStreamWriter(new FileOutputStream(reportFile, true), StandardCharsets.UTF_8)) {
            w.write(line);
            w.write('\n');
        } catch (IOException e) {
            PowerToolClassic.LOG.error("Failed appending bench report line", e);
        }
    }

    private void shutdownBench(Minecraft mc) {
        if (phase == Phase.DONE) return;
        phase = Phase.DONE;
        for (String hash : createdImageHashes) {
            ImageDiskCache.delete(ImageDiskCache.file(hash, ImageParts.FULL));
            ImageDiskCache.delete(ImageDiskCache.file(hash, ImageParts.THUMBNAIL));
        }
        if (settingsSaved) {
            mc.gameSettings.enableVsync = origVsync;
            Display.setVSyncEnabled(origVsync);
            mc.gameSettings.limitFramerate = origLimitFps;
            mc.gameSettings.pauseOnLostFocus = origPauseLostFocus;
        }
        PowerToolClassic.LOG.info("PTCBench finished, shutting down");
        mc.shutdown();
    }

    private static void deleteRecursive(File file) {
        if (file == null || !file.exists()) return;
        if (file.isDirectory()) {
            final File[] children = file.listFiles();
            if (children != null) {
                for (File child : children) deleteRecursive(child);
            }
        }
        file.delete();
    }
}
