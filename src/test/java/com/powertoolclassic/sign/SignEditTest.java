package com.powertoolclassic.sign;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.util.Collections;
import java.util.List;
import java.util.Random;

import net.minecraft.nbt.CompressedStreamTools;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.nbt.NBTTagString;
import net.minecraft.network.play.server.S35PacketUpdateTileEntity;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import com.powertoolclassic.panel.PanelPlacement;
import com.powertoolclassic.panel.PlacementLimits;
import com.powertoolclassic.panel.SyncSize;
import com.powertoolclassic.sign.TileHoloSign.TextSize;

public class SignEditTest {

    @AfterEach
    public void reset() {
        HoloSigns.LIMITS.maxScale = PlacementLimits.DEFAULT_MAX_SCALE;
        HoloSigns.LIMITS.maxOffset = PlacementLimits.DEFAULT_MAX_OFFSET;
    }

    private static TileHoloSignPlain edit(NBTTagCompound tag) {
        final TileHoloSignPlain sign = new TileHoloSignPlain();
        sign.readEditTag(tag, true);
        return sign;
    }

    @Test
    public void placementLimits() {
        final NBTTagCompound tag = new NBTTagCompound();
        tag.setFloat(TileHoloSign.TAG_SCALE, 100F);
        tag.setFloat(TileHoloSign.TAG_X_OFFSET, -50F);
        tag.setFloat(TileHoloSign.TAG_Y_OFFSET, Float.NaN);
        tag.setFloat(TileHoloSign.TAG_Z_OFFSET, Float.POSITIVE_INFINITY);
        tag.setInteger(TileHoloSign.TAG_Y_ROTATE, 999);
        final TileHoloSignPlain sign = edit(tag);
        assertEquals(4F, sign.scale, "the default sign scale limit is 4");
        assertEquals(-4F, sign.xOffset, "the default sign offset limit is 4 blocks");
        assertEquals(0F, sign.yOffset, "a NaN offset falls back to 0");
        assertEquals(0F, sign.zOffset, "an infinite offset falls back to 0");
        assertEquals(PanelPlacement.MAX_ROTATION, sign.yRotate, "rotation is limited");
        tag.setFloat(TileHoloSign.TAG_SCALE, Float.NaN);
        assertEquals(1F, edit(tag).scale, "a NaN scale falls back to 1");
    }

    private static NBTTagCompound manyLetters(int lines, int length) {
        final Random random = new Random(1);
        final NBTTagList content = new NBTTagList();
        for (int i = 0; i < lines; i++) {
            final StringBuilder line = new StringBuilder();
            for (int j = 0; j < length; j++) line.append((char) (0x4E00 + random.nextInt(3000)));
            content.appendTag(new NBTTagString(line.toString()));
        }
        final NBTTagCompound tag = new TileHoloSignRawJson().writeEditTag();
        tag.setTag(TileHoloSign.TAG_CONTENT, content);
        return tag;
    }

    @Test
    public void textTooLongToSave() throws IOException {
        for (int length = 256; length <= TileHoloSignRawJson.MAX_JSON_LINE_LENGTH; length += 256) {
            final NBTTagCompound edit = manyLetters(HoloSigns.DEFAULT_MAX_LINES, length);
            final TileHoloSignRawJson saved = new TileHoloSignRawJson();
            saved.readPlayerEdit(edit, false);
            saved.refreshShownLines();
            final NBTTagCompound sent = ((S35PacketUpdateTileEntity) saved.getDescriptionPacket()).func_148857_g();
            assertEquals(
                CompressedStreamTools.compress(sent).length <= SyncSize.MAX_COMPRESSED_BYTES,
                TileHoloSign.canSave(edit),
                "the editor knows whether the server takes lines of " + length);
        }
        assertTrue(
            TileHoloSign.canSave(manyLetters(HoloSigns.DEFAULT_MAX_LINES, HoloSigns.DEFAULT_MAX_LINE_LENGTH)),
            "a full plain sign can be saved");
        assertFalse(
            TileHoloSign.canSave(manyLetters(HoloSigns.DEFAULT_MAX_LINES, TileHoloSignRawJson.MAX_JSON_LINE_LENGTH)),
            "a full JSON sign of different letters is too large");
    }

    private static double reach(TileHoloSign sign) {
        return 0 - sign.getRenderBoundingBox().minX;
    }

    @Test
    public void longTextBounds() {
        final TileHoloSignPlain sign = new TileHoloSignPlain();
        assertEquals(8, reach(sign), "a short sign reaches 8 blocks");
        sign.shownLines = Collections.singletonList(String.join("", Collections.nCopies(256, "W")));
        sign.revision++;
        assertTrue(reach(sign) >= 256 * 6 / 2 * 0.025, "a long line that was never drawn is not cut off");
        sign.textSize = new TextSize(sign.revision, 1536, 9);
        assertEquals(1536 / 2 * 0.025, reach(sign), 0.1, "once drawn, its measured width counts");
        sign.scale = 2;
        assertEquals(1536 * 0.025, reach(sign), 0.1, "larger text reaches further");
        sign.xOffset = 3;
        sign.yOffset = 4;
        assertEquals(1536 * 0.025 + 5, reach(sign), 0.1, "the offset is added");
        sign.shownLines = Collections.singletonList("short");
        sign.revision++;
        assertEquals(16 + 5, reach(sign), "new text does not keep the old size");
        sign.mountSide = 2;
        assertEquals(0, reach(sign), "text on a wall is shrunk into its block");
    }

    @Test
    public void configuredLimits() {
        HoloSigns.LIMITS.maxScale = 10;
        HoloSigns.LIMITS.maxOffset = 1;
        final NBTTagCompound tag = new NBTTagCompound();
        tag.setFloat(TileHoloSign.TAG_SCALE, 8F);
        tag.setFloat(TileHoloSign.TAG_Z_OFFSET, 3F);
        final TileHoloSignPlain sign = edit(tag);
        assertEquals(8F, sign.scale, "a raised scale limit lets larger signs through");
        assertEquals(1F, sign.zOffset, "a lowered offset limit applies");
    }

    @Test
    public void contentLimits() {
        final NBTTagList list = new NBTTagList();
        final String longLine = String.join("", Collections.nCopies(HoloSigns.maxLineLength + 10, "x"));
        for (int i = 0; i < HoloSigns.maxLines + 3; i++) list.appendTag(new NBTTagString(longLine));
        final NBTTagCompound tag = new NBTTagCompound();
        tag.setTag(TileHoloSign.TAG_CONTENT, list);
        final TileHoloSignPlain sign = edit(tag);
        assertEquals(HoloSigns.maxLines, sign.content.size(), "extra lines are dropped");
        assertEquals(
            HoloSigns.maxLineLength,
            sign.content.get(0)
                .length(),
            "long lines are cut");
    }

    private static NBTTagCompound editOf(TileHoloSign sign, String key, int value) {
        final NBTTagCompound tag = sign.writeEditTag();
        tag.setInteger(key, value);
        return tag;
    }

    private static NBTTagCompound jsonOf(String line) {
        final TileHoloSignRawJson sign = new TileHoloSignRawJson();
        sign.content = Collections.singletonList(line);
        return sign.writeEditTag();
    }

    @Test
    public void commandApproval() {
        final TileHoloSignRawJson sign = new TileHoloSignRawJson();
        sign.readPlayerEdit(jsonOf("\"by a player\""), false);
        assertFalse(sign.editedByOp, "a player's sign starts without approval");
        sign.readPlayerEdit(sign.writeEditTag(), true);
        assertFalse(sign.editedByOp, "an operator closing the editor unchanged approves nothing");
        sign.readPlayerEdit(editOf(sign, TileHoloSign.TAG_COLOR, 0xFF112233), true);
        assertEquals(0xFF112233, sign.color, "an operator's style change is kept");
        assertFalse(sign.editedByOp, "but does not approve the content");
        sign.readPlayerEdit(jsonOf("\"by an operator\""), true);
        assertTrue(sign.editedByOp, "an operator writing the content approves it");
        sign.readPlayerEdit(editOf(sign, TileHoloSign.TAG_COLOR, 0xFF445566), true);
        assertTrue(sign.editedByOp, "an operator restyling an approved sign keeps the approval");
        sign.readPlayerEdit(sign.writeEditTag(), false);
        assertTrue(sign.editedByOp, "a player changing nothing keeps it as well");
        sign.readPlayerEdit(editOf(sign, TileHoloSign.TAG_COLOR, 0xFF778899), false);
        assertFalse(sign.editedByOp, "any change by a player takes it back");
    }

    @Test
    public void restyleMeanwhile() {
        final TileHoloSignRawJson sign = new TileHoloSignRawJson();
        sign.readPlayerEdit(jsonOf("\"first\""), false);
        final NBTTagCompound opened = sign.writeEditTag();
        sign.readPlayerEdit(jsonOf("\"changed meanwhile\""), false);
        final NBTTagCompound restyled = (NBTTagCompound) opened.copy();
        restyled.setInteger(TileHoloSign.TAG_COLOR, 0xFF112233);
        sign.readPlayerEdit(TileHoloSign.changes(restyled, opened), true);
        assertEquals("\"changed meanwhile\"", sign.content.get(0), "a restyle does not bring the old content back");
        assertEquals(0xFF112233, sign.color, "the style is applied");
        assertFalse(sign.editedByOp, "and the content is not approved");
        final NBTTagCompound rewritten = jsonOf("\"by an operator\"");
        sign.readPlayerEdit(TileHoloSign.changes(rewritten, opened), true);
        assertEquals("\"by an operator\"", sign.content.get(0), "new content is applied");
        assertTrue(sign.editedByOp, "and approved");
    }

    @Test
    public void bothRestyle() {
        final TileHoloSignPlain sign = new TileHoloSignPlain();
        final NBTTagCompound opened = sign.writeEditTag();
        sign.readPlayerEdit(TileHoloSign.changes(editOf(sign, TileHoloSign.TAG_COLOR, 0xFF112233), opened), false);
        final NBTTagCompound larger = (NBTTagCompound) opened.copy();
        larger.setFloat(TileHoloSign.TAG_SCALE, 2F);
        larger.setTag(TileHoloSign.TAG_CONTENT, TileHoloSign.writeLines(Collections.singletonList("typed")));
        sign.readPlayerEdit(TileHoloSign.changes(larger, opened), false);
        assertEquals(0xFF112233, sign.color, "the color another player chose meanwhile stays");
        assertEquals(2F, sign.scale, "the changed style is applied");
        assertEquals("typed", sign.content.get(0), "and so is the text");
    }

    @Test
    public void restyleWithLowerLimits() {
        final TileHoloSignRawJson sign = new TileHoloSignRawJson();
        final List<String> lines = Collections.nCopies(HoloSigns.maxLines + 1, "\"by a player\"");
        sign.content = lines;
        sign.readPlayerEdit(editOf(sign, TileHoloSign.TAG_COLOR, 0xFF112233), true);
        assertEquals(HoloSigns.maxLines, sign.content.size(), "lines above a lowered limit are cut");
        assertFalse(sign.editedByOp, "which is no change by the operator");
        sign.content = lines;
        final NBTTagCompound restyled = editOf(sign, TileHoloSign.TAG_COLOR, 0xFF445566);
        sign.readPlayerEdit(TileHoloSign.changes(restyled, sign.writeEditTag()), true);
        assertEquals(lines, sign.content, "a marked restyle leaves them alone");
        assertFalse(sign.editedByOp, "and approves nothing");
    }

    @Test
    public void continuedDraft() {
        final NBTTagCompound before = jsonOf("\"before\""), now = jsonOf("\"now\"");
        final NBTTagCompound restyled = (NBTTagCompound) before.copy();
        restyled.setInteger(TileHoloSign.TAG_COLOR, 0xFF112233);
        final TileHoloSignRawJson sign = new TileHoloSignRawJson();
        sign.readEditTag(TileHoloSign.continueEdit(TileHoloSign.changes(restyled, before), now), false);
        assertEquals("\"now\"", sign.content.get(0), "a kept restyle goes on from the present content");
        assertEquals(0xFF112233, sign.color, "with its own style");
        now.setFloat(TileHoloSign.TAG_SCALE, 2F);
        final NBTTagCompound continued = TileHoloSign.continueEdit(TileHoloSign.changes(restyled, before), now);
        assertEquals(2F, continued.getFloat(TileHoloSign.TAG_SCALE), "and from the present style it left alone");
        assertFalse(continued.hasKey(TileHoloSign.TAG_SAME_CONTENT), "and counts as unmarked again");
        final NBTTagCompound rewritten = jsonOf("\"typed\"");
        sign.readEditTag(TileHoloSign.continueEdit(TileHoloSign.changes(rewritten, before), now), false);
        assertEquals("\"typed\"", sign.content.get(0), "typed content is kept");
        final TileHoloSignLink link = new TileHoloSignLink();
        final NBTTagCompound linkBefore = link.writeEditTag(), linkEdit = link.writeEditTag();
        linkEdit.setString(TileHoloSignLink.TAG_URL, "https://example.com");
        assertFalse(
            TileHoloSign.changes(linkEdit, linkBefore)
                .getBoolean(TileHoloSign.TAG_SAME_CONTENT),
            "an address is content as well");
    }

    @Test
    public void unsentEdit() {
        final TileHoloSignPlain sign = new TileHoloSignPlain();
        sign.shownLines = Collections.singletonList("as the server shows it");
        final NBTTagCompound before = sign.writeEditTag();
        final int color = sign.color;
        sign.startClientEdit();
        sign.readEditTag(editOf(sign, TileHoloSign.TAG_COLOR, 0xFF112233), false);
        sign.showRawLinesForPreview();
        sign.cancelClientEdit(before, Collections.singletonList("as the server shows it"));
        assertEquals(color, sign.color, "the preview is taken back");
        assertEquals("as the server shows it", sign.shownLines.get(0), "and so are the shown lines");
        assertFalse(sign.clientEditing, "the sign listens to the server again");
    }

    @Test
    public void syncWhileEditing() {
        final TileHoloSignPlain sign = new TileHoloSignPlain();
        final NBTTagCompound before = sign.writeEditTag();
        sign.startClientEdit();
        sign.onDataPacket(
            null,
            new S35PacketUpdateTileEntity(0, 0, 0, 0, editOf(sign, TileHoloSign.TAG_COLOR, 0xFF445566)));
        assertEquals(before, sign.writeEditTag(), "an update does not disturb the open editor");
        sign.cancelClientEdit(before, sign.shownLines);
        assertEquals(0xFF445566, sign.color, "what another player saved meanwhile shows once the editor closes");
    }
}
