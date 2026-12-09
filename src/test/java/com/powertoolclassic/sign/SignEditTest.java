package com.powertoolclassic.sign;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Collections;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.nbt.NBTTagString;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import com.powertoolclassic.panel.PanelPlacement;
import com.powertoolclassic.panel.PlacementLimits;

public class SignEditTest {

    @AfterEach
    public void reset() {
        PlacementLimits.SIGN.maxScale = PlacementLimits.DEFAULT_MAX_SCALE;
        PlacementLimits.SIGN.maxOffset = PlacementLimits.DEFAULT_MAX_OFFSET;
    }

    private static TileHoloSignCommon edit(NBTTagCompound tag) {
        final TileHoloSignCommon sign = new TileHoloSignCommon();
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
        final TileHoloSignCommon sign = edit(tag);
        assertEquals(4F, sign.scale, "the default sign scale limit is 4");
        assertEquals(-4F, sign.xOffset, "the default sign offset limit is 4 blocks");
        assertEquals(0F, sign.yOffset, "a NaN offset falls back to 0");
        assertEquals(0F, sign.zOffset, "an infinite offset falls back to 0");
        assertEquals(PanelPlacement.MAX_ROTATION, sign.yRotate, "rotation is limited");
        tag.setFloat(TileHoloSign.TAG_SCALE, Float.NaN);
        assertEquals(1F, edit(tag).scale, "a NaN scale falls back to 1");
    }

    @Test
    public void configuredLimits() {
        PlacementLimits.SIGN.maxScale = 10;
        PlacementLimits.SIGN.maxOffset = 1;
        final NBTTagCompound tag = new NBTTagCompound();
        tag.setFloat(TileHoloSign.TAG_SCALE, 8F);
        tag.setFloat(TileHoloSign.TAG_Z_OFFSET, 3F);
        final TileHoloSignCommon sign = edit(tag);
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
        final TileHoloSignCommon sign = edit(tag);
        assertEquals(HoloSigns.maxLines, sign.content.size(), "extra lines are dropped");
        assertEquals(
            HoloSigns.maxLineLength,
            sign.content.get(0)
                .length(),
            "long lines are cut");
    }
}
