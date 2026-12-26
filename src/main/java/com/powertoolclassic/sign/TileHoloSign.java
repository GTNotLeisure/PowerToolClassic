/*
 * Parts of this Java source file are from GlowCase project, maintained by ModFest team,
 * licensed under CC0-1.0 per its repository.
 * You may find the original code at https://github.com/ModFest/glowcase
 * Adapted from PowerTool's BaseHolographicSignBlockEntity (TeaCon, GPL-3.0),
 * modified for Minecraft 1.7.10 starting 2026-12-08.
 */
package com.powertoolclassic.sign;

import java.io.IOException;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import net.minecraft.nbt.CompressedStreamTools;
import net.minecraft.nbt.NBTBase;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.nbt.NBTTagString;
import net.minecraft.network.NetworkManager;
import net.minecraft.network.Packet;
import net.minecraft.network.play.server.S35PacketUpdateTileEntity;
import net.minecraft.scoreboard.Score;
import net.minecraft.scoreboard.ScoreObjective;
import net.minecraft.scoreboard.Scoreboard;
import net.minecraft.server.MinecraftServer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.MathHelper;
import net.minecraftforge.common.util.Constants;

import com.powertoolclassic.Config;
import com.powertoolclassic.panel.PanelMount;
import com.powertoolclassic.panel.PanelPlacement;
import com.powertoolclassic.panel.SyncSize;
import com.powertoolclassic.panel.ViewDistance;
import com.powertoolclassic.permission.EditPermission;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectList;

public abstract class TileHoloSign extends TileEntity implements PanelMount.Mountable {

    public enum Align {

        LEFT,
        CENTER,
        RIGHT;

        public static Align byIndex(int index) {
            final Align[] values = values();
            return index >= 0 && index < values.length ? values[index] : CENTER;
        }

        public Align next() {
            return values()[(ordinal() + 1) % values().length];
        }
    }

    public static final int DEFAULT_COLOR = 0xFFFFFFFF;
    public static final String PLAYER_PLACEHOLDER = "{player}";

    private static final String ONLINE_PLACEHOLDER = "{online}";
    private static final Pattern SCORE_PLACEHOLDER = Pattern.compile("\\{score:([^:{}]+):([^{}]+)}");
    private static final String MISSING_SCORE = "-", MISSING_OBJECTIVE = "?", ANY_HOLDER = "*";
    private static final int DATA_VERSION = 1;
    private static final double RENDER_RADIUS = 8;
    // Blocks per font pixel at scale 1.
    public static final float TEXT_SCALE = 0.025F;
    // The widest letter in bold, and the distance between lines.
    private static final int MAX_LETTER_WIDTH = 10, MAX_LINE_HEIGHT = 11;

    public static final String TAG_VERSION = "v", TAG_COLOR = "color", TAG_SCALE = "scale", TAG_ALIGN = "align",
        TAG_LOCK = "lock", TAG_Y_ROTATE = "rotate", TAG_X_ROTATE = "xRotate", TAG_BIDIRECTIONAL = "bidirectional",
        TAG_BACKGROUND = "renderBackground", TAG_SHADOW = "dropShadow", TAG_X_OFFSET = "xOffset",
        TAG_Y_OFFSET = "yOffset", TAG_Z_OFFSET = "zOffset", TAG_LIT = "lit", TAG_EDITED_BY_OP = "editedByOp",
        TAG_OWNER_MOST = "ownerMost", TAG_OWNER_LEAST = "ownerLeast", TAG_TEAM_MOST = "teamMost",
        TAG_TEAM_LEAST = "teamLeast", TAG_SHOWN = "shown", TAG_CONTENT = "content", TAG_SAME_CONTENT = "sameContent",
        TAG_MOUNT_SIDE = "mountSide", TAG_FACING = "facing";
    private static final List<String> CONTENT_TAGS = ObjectList
        .of(TAG_CONTENT, TileHoloSignLink.TAG_URL, TileHoloSignLink.TAG_TEXT);

    public int color = DEFAULT_COLOR;
    public float scale = 1F;
    public Align align = Align.CENTER;
    public boolean renderBackground = true;
    public boolean dropShadow;
    public boolean lockDirection;
    public int yRotate, xRotate;
    public float xOffset, yOffset, zOffset;
    public boolean doubleSided;
    public boolean lit = true;
    public int mountSide = PanelMount.FLOATING;
    public int facing;
    public UUID owner;
    public UUID ownerTeam;
    public boolean editedByOp;

    public List<String> shownLines = new ObjectArrayList<>();
    public int revision;
    public Object renderCache;
    public volatile SignBounds renderBounds;
    public volatile TextSize textSize;
    public boolean clientEditing;
    private NBTTagCompound heldSync;

    public boolean hasPlaceholders;
    public boolean needsRefresh = true;

    public abstract SignType getType();

    public abstract List<String> getRawLines();

    /** Writes the player-editable content (lines, url) into the tag. */
    protected abstract void writeContent(NBTTagCompound tag);

    /**
     * Reads the player-editable content. When {@code validate} is true the content comes from a player and must be
     * trimmed to the configured limits.
     */
    protected abstract void readContent(NBTTagCompound tag, boolean validate);

    protected boolean isJsonContent() {
        return false;
    }

    public NBTTagCompound writeEditTag() {
        final NBTTagCompound tag = new NBTTagCompound();
        writeEditTag(tag);
        return tag;
    }

    private void writeEditTag(NBTTagCompound tag) {
        tag.setInteger(TAG_VERSION, DATA_VERSION);
        tag.setInteger(TAG_COLOR, color);
        tag.setFloat(TAG_SCALE, scale);
        tag.setInteger(TAG_ALIGN, align.ordinal());
        tag.setBoolean(TAG_LOCK, lockDirection);
        tag.setInteger(TAG_Y_ROTATE, yRotate);
        tag.setInteger(TAG_X_ROTATE, xRotate);
        tag.setBoolean(TAG_BIDIRECTIONAL, doubleSided);
        tag.setBoolean(TAG_BACKGROUND, renderBackground);
        tag.setBoolean(TAG_SHADOW, dropShadow);
        tag.setFloat(TAG_X_OFFSET, xOffset);
        tag.setFloat(TAG_Y_OFFSET, yOffset);
        tag.setFloat(TAG_Z_OFFSET, zOffset);
        tag.setBoolean(TAG_LIT, lit);
        tag.setByte(TAG_MOUNT_SIDE, (byte) mountSide);
        tag.setInteger(TAG_FACING, facing);
        writeContent(tag);
    }

    public void readEditTag(NBTTagCompound tag, boolean validate) {
        if (tag.hasKey(TAG_COLOR)) color = tag.getInteger(TAG_COLOR);
        if (tag.hasKey(TAG_SCALE)) scale = clampFloat(tag.getFloat(TAG_SCALE), 0F, maxScale(), 1F);
        if (tag.hasKey(TAG_ALIGN)) align = Align.byIndex(tag.getInteger(TAG_ALIGN));
        if (tag.hasKey(TAG_LOCK)) lockDirection = tag.getBoolean(TAG_LOCK);
        if (tag.hasKey(TAG_Y_ROTATE)) yRotate = MathHelper
            .clamp_int(tag.getInteger(TAG_Y_ROTATE), -PanelPlacement.MAX_ROTATION, PanelPlacement.MAX_ROTATION);
        if (tag.hasKey(TAG_X_ROTATE)) xRotate = MathHelper
            .clamp_int(tag.getInteger(TAG_X_ROTATE), -PanelPlacement.MAX_ROTATION, PanelPlacement.MAX_ROTATION);
        if (tag.hasKey(TAG_BIDIRECTIONAL)) doubleSided = tag.getBoolean(TAG_BIDIRECTIONAL);
        if (tag.hasKey(TAG_BACKGROUND)) renderBackground = tag.getBoolean(TAG_BACKGROUND);
        if (tag.hasKey(TAG_SHADOW)) dropShadow = tag.getBoolean(TAG_SHADOW);
        if (tag.hasKey(TAG_X_OFFSET)) xOffset = clampFloat(tag.getFloat(TAG_X_OFFSET), -maxOffset(), maxOffset(), 0F);
        if (tag.hasKey(TAG_Y_OFFSET)) yOffset = clampFloat(tag.getFloat(TAG_Y_OFFSET), -maxOffset(), maxOffset(), 0F);
        if (tag.hasKey(TAG_Z_OFFSET)) zOffset = clampFloat(tag.getFloat(TAG_Z_OFFSET), -maxOffset(), maxOffset(), 0F);
        if (tag.hasKey(TAG_LIT)) lit = tag.getBoolean(TAG_LIT);
        if (tag.hasKey(TAG_MOUNT_SIDE)) mountSide = PanelMount.sanitizeSide(tag.getByte(TAG_MOUNT_SIDE));
        if (tag.hasKey(TAG_FACING)) facing = Math.floorMod(PanelMount.snapRotation(tag.getInteger(TAG_FACING)), 360);
        if (isMounted()) yRotate = PanelMount.snapRotation(yRotate);
        readContent(tag, validate);
        hasPlaceholders = containsServerPlaceholder(getRawLines());
    }

    // Being edited by an operator is what lets a sign run commands. Looking at a sign or restyling it does not approve
    // the commands another player wrote on it, but any change by another player takes the approval back.
    public void readPlayerEdit(NBTTagCompound tag, boolean operator) {
        final NBTTagCompound before = writeEditTag(), content = new NBTTagCompound();
        writeContent(content);
        // Content saved under higher limits is cut by any edit; that is no change by this player.
        readContent(content, true);
        final List<String> linesBefore = getRawLines();
        readEditTag(tag, true);
        final boolean sameContent = tag.getBoolean(TAG_SAME_CONTENT);
        if (sameContent) readEditTag(content, false);
        if (operator) editedByOp |= !sameContent && !getRawLines().equals(linesBefore);
        else editedByOp &= writeEditTag().equals(before);
    }

    // Another player may have saved the sign since this editor opened, so an edit only carries the style that was
    // changed in it. The content always comes along, and the edit says when that is the same.
    public static NBTTagCompound changes(NBTTagCompound edited, NBTTagCompound original) {
        final NBTTagCompound changes = (NBTTagCompound) edited.copy();
        boolean sameContent = true;
        for (String key : original.func_150296_c()) {
            final boolean same = original.getTag(key)
                .equals(edited.getTag(key));
            if (CONTENT_TAGS.contains(key)) sameContent &= same;
            else if (same) changes.removeTag(key);
        }
        changes.setBoolean(TAG_SAME_CONTENT, sameContent);
        return changes;
    }

    public static NBTTagCompound continueEdit(NBTTagCompound changes, NBTTagCompound current) {
        final NBTTagCompound edited = (NBTTagCompound) current.copy();
        final boolean sameContent = changes.getBoolean(TAG_SAME_CONTENT);
        for (String key : changes.func_150296_c()) {
            if (key.equals(TAG_SAME_CONTENT) || sameContent && CONTENT_TAGS.contains(key)) continue;
            edited.setTag(
                key,
                changes.getTag(key)
                    .copy());
        }
        return edited;
    }

    // The server refuses an edit whose sync packet would be too large, and an even larger one cannot be sent at all.
    public static boolean canSave(NBTTagCompound edit) {
        final NBTTagCompound sync = (NBTTagCompound) edit.copy();
        final NBTBase lines = edit.getTag(TAG_CONTENT);
        if (lines != null) sync.setTag(TAG_SHOWN, lines.copy());
        try {
            return CompressedStreamTools.compress(sync).length <= SyncSize.MAX_COMPRESSED_BYTES;
        } catch (IOException | RuntimeException e) {
            return false;
        }
    }

    private static float clampFloat(float value, float min, float max, float fallback) {
        if (Float.isNaN(value) || Float.isInfinite(value)) return fallback;
        return Math.max(min, Math.min(max, value));
    }

    @Override
    public void writeToNBT(NBTTagCompound tag) {
        super.writeToNBT(tag);
        writeEditTag(tag);
        tag.setBoolean(TAG_EDITED_BY_OP, editedByOp);
        EditPermission.writeUuid(tag, TAG_OWNER_MOST, TAG_OWNER_LEAST, owner);
    }

    @Override
    public void readFromNBT(NBTTagCompound tag) {
        super.readFromNBT(tag);
        readEditTag(tag, false);
        editedByOp = tag.getBoolean(TAG_EDITED_BY_OP);
        owner = EditPermission.readUuid(tag, TAG_OWNER_MOST, TAG_OWNER_LEAST);
        shownLines = new ObjectArrayList<>(getRawLines());
        needsRefresh = true;
    }

    public NBTTagCompound writeSyncTag() {
        final NBTTagCompound tag = writeEditTag();
        EditPermission.writeUuid(tag, TAG_OWNER_MOST, TAG_OWNER_LEAST, owner);
        EditPermission.writeUuid(tag, TAG_TEAM_MOST, TAG_TEAM_LEAST, EditPermission.teamOf(owner));
        tag.setTag(TAG_SHOWN, writeLines(shownLines));
        return tag;
    }

    @Override
    public Packet getDescriptionPacket() {
        return new S35PacketUpdateTileEntity(xCoord, yCoord, zCoord, 0, writeSyncTag());
    }

    @Override
    public void onDataPacket(NetworkManager manager, S35PacketUpdateTileEntity packet) {
        if (clientEditing) heldSync = packet.func_148857_g();
        else readSync(packet.func_148857_g());
    }

    private void readSync(NBTTagCompound tag) {
        readEditTag(tag, false);
        owner = EditPermission.readUuid(tag, TAG_OWNER_MOST, TAG_OWNER_LEAST);
        ownerTeam = EditPermission.readUuid(tag, TAG_TEAM_MOST, TAG_TEAM_LEAST);
        shownLines = readLines(tag, TAG_SHOWN, Integer.MAX_VALUE, Integer.MAX_VALUE);
        revision++;
    }

    public void startClientEdit() {
        clientEditing = true;
        heldSync = null;
    }

    // Drops the preview of an edit that is not sent. Another player may have saved the sign meanwhile.
    public void cancelClientEdit(NBTTagCompound before, List<String> shownBefore) {
        clientEditing = false;
        final NBTTagCompound latest = heldSync;
        heldSync = null;
        if (latest != null) {
            readSync(latest);
            return;
        }
        readEditTag(before, false);
        shownLines = shownBefore;
        revision++;
    }

    public void showRawLinesForPreview() {
        shownLines = new ObjectArrayList<>(getRawLines());
        revision++;
    }

    @Override
    public boolean canUpdate() {
        return true;
    }

    @Override
    public void updateEntity() {
        if (worldObj == null || worldObj.isRemote) return;
        if (needsRefresh) {
            needsRefresh = false;
            refreshShownLines();
            return;
        }
        if (!hasPlaceholders) return;
        final long time = worldObj.getTotalWorldTime() + Math.abs(xCoord * 31 + zCoord * 17 + yCoord);
        if (time % HoloSigns.placeholderRefreshTicks == 0) refreshShownLines();
    }

    public void refreshShownLines() {
        final List<String> raw = getRawLines();
        final List<String> resolved = new ObjectArrayList<>(raw.size());
        for (String line : raw) resolved.add(hasPlaceholders ? resolvePlaceholders(line) : line);
        if (resolved.equals(shownLines)) return;
        shownLines = resolved;
        revision++;
        if (worldObj != null && !worldObj.isRemote) worldObj.markBlockForUpdate(xCoord, yCoord, zCoord);
    }

    private static boolean containsServerPlaceholder(List<String> lines) {
        for (String line : lines) {
            if (line.contains(ONLINE_PLACEHOLDER) || SCORE_PLACEHOLDER.matcher(line)
                .find()) return true;
        }
        return false;
    }

    private String resolvePlaceholders(String line) {
        if (line.indexOf('{') < 0) return line;
        final MinecraftServer server = MinecraftServer.getServer();
        String result = line;
        if (server != null && result.contains(ONLINE_PLACEHOLDER)) {
            result = result.replace(ONLINE_PLACEHOLDER, String.valueOf(server.getCurrentPlayerCount()));
        }
        final Matcher matcher = SCORE_PLACEHOLDER.matcher(result);
        final StringBuffer buffer = new StringBuffer();
        while (matcher.find()) {
            final String value = escapeValue(getScoreText(matcher.group(1), matcher.group(2)));
            matcher.appendReplacement(buffer, Matcher.quoteReplacement(value));
        }
        matcher.appendTail(buffer);
        return buffer.toString();
    }

    private String getScoreText(String holder, String objectiveName) {
        final Scoreboard scoreboard = worldObj.getScoreboard();
        final ScoreObjective objective = scoreboard.getObjective(objectiveName);
        if (objective == null) return MISSING_OBJECTIVE;
        if (ANY_HOLDER.equals(holder)) {
            final Collection<Score> scores = scoreboard.func_96534_i(objective);
            Integer best = null;
            for (Score score : scores) {
                if (best == null || score.getScorePoints() > best) best = score.getScorePoints();
            }
            return best == null ? MISSING_SCORE : String.valueOf(best);
        }
        final Score score = scoreboard.func_96510_d(holder)
            .get(objective);
        return score == null ? MISSING_SCORE : String.valueOf(score.getScorePoints());
    }

    public String escapeValue(String value) {
        if (!isJsonContent()) return value;
        return value.replace("\\", "\\\\")
            .replace("\"", "\\\"");
    }

    public String withPlayerName(String line, String playerName) {
        return line.contains(PLAYER_PLACEHOLDER) ? line.replace(PLAYER_PLACEHOLDER, escapeValue(playerName)) : line;
    }

    public static NBTTagList writeLines(List<String> lines) {
        final NBTTagList list = new NBTTagList();
        for (String line : lines) list.appendTag(new NBTTagString(line));
        return list;
    }

    public static List<String> readLines(NBTTagCompound tag, String key, int maxLines, int maxLength) {
        final NBTTagList list = tag.getTagList(key, Constants.NBT.TAG_STRING);
        final int count = Math.min(list.tagCount(), maxLines);
        final List<String> lines = new ObjectArrayList<>(count);
        for (int i = 0; i < count; i++) lines.add(truncate(list.getStringTagAt(i), maxLength));
        while (!lines.isEmpty() && lines.get(lines.size() - 1)
            .isEmpty()) lines.remove(lines.size() - 1);
        return lines;
    }

    @Override
    public int getMountSide() {
        return mountSide;
    }

    public boolean isMounted() {
        return PanelMount.isMounted(mountSide);
    }

    public static float maxScale() {
        return (float) HoloSigns.LIMITS.maxScale;
    }

    public static float maxOffset() {
        return (float) HoloSigns.LIMITS.maxOffset;
    }

    protected static String truncate(String text, int maxLength) {
        return text.length() > maxLength ? text.substring(0, maxLength) : text;
    }

    public double furthestOffset() {
        return Math.max(Math.abs(xOffset), Math.max(Math.abs(yOffset), Math.abs(zOffset)));
    }

    @Override
    @SideOnly(Side.CLIENT)
    public double getMaxRenderDistanceSquared() {
        final double reach = reach(Config.viewDistance);
        return reach * reach;
    }

    public double reach(double base) {
        return isMounted() ? base : ViewDistance.reach(base, scale, furthestOffset());
    }

    // How far the text of one content revision reaches from its middle, in font pixels, as the renderer measured it.
    public static class TextSize {

        public final int revision;
        public final double reach;

        public TextSize(int revision, int width, int height) {
            this.revision = revision;
            this.reach = reachOf(width, height);
        }
    }

    private static double reachOf(int width, int height) {
        return Math.hypot(width, height) / 2 + 1;
    }

    // Text that was not drawn yet has no measured size, so its size is guessed from the number of letters.
    private double textReach() {
        final TextSize measured = textSize;
        if (measured != null && measured.revision == revision) return measured.reach;
        final List<String> lines = shownLines;
        int longest = 0;
        for (String line : lines) longest = Math.max(longest, line.length());
        return reachOf(longest * MAX_LETTER_WIDTH, lines.size() * MAX_LINE_HEIGHT);
    }

    public static class SignBounds {

        public final double radius;
        public final AxisAlignedBB box;

        public SignBounds(double radius, AxisAlignedBB box) {
            this.radius = radius;
            this.box = box;
        }
    }

    // Kept with what it was computed from and swapped in one write, since Angelica may ask from another thread. Without
    // a direction lock the text turns with the camera, so it can reach the same distance every way.
    @Override
    @SideOnly(Side.CLIENT)
    public AxisAlignedBB getRenderBoundingBox() {
        final double radius = isMounted() ? 0
            : Math.max(RENDER_RADIUS * Math.max(1F, scale), textReach() * TEXT_SCALE * scale)
                + Math.sqrt(xOffset * xOffset + yOffset * yOffset + zOffset * zOffset);
        final SignBounds cached = renderBounds;
        if (cached != null && cached.radius == radius) return cached.box;
        final AxisAlignedBB box = computeRenderBounds(radius);
        renderBounds = new SignBounds(radius, box);
        return box;
    }

    private AxisAlignedBB computeRenderBounds(double radius) {
        return AxisAlignedBB.getBoundingBox(
            xCoord - radius,
            yCoord - radius,
            zCoord - radius,
            xCoord + 1 + radius,
            yCoord + 1 + radius,
            zCoord + 1 + radius);
    }
}
