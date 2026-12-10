package com.powertoolclassic.itemdisplay;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.nbt.NBTTagCompound;

import org.junit.jupiter.api.Test;

import com.powertoolclassic.itemdisplay.TileItemDisplay.ItemSettings;
import com.powertoolclassic.panel.PlacementLimits;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;

public class ItemSettingsTest {

    @Test
    public void defaults() {
        final ItemSettings settings = new ItemSettings();
        assertEquals(ItemSettings.VIEW_ICON, settings.itemView, "new displays show a 2D icon");
        assertTrue(settings.showTooltip, "new displays show the tooltip");
        assertFalse(settings.tooltipOnLook, "the tooltip is always shown by default");
        assertTrue(settings.spin, "a 3D model floats and spins by default");
        assertEquals(ItemSettings.MAX_OPACITY, settings.backgroundOpacity, "the tooltip background starts solid");
        final ItemSettings loaded = new ItemSettings();
        loaded.read(new NBTTagCompound());
        assertTrue(loaded.spin, "an empty tag keeps the spin on");
    }

    @Test
    public void roundTrip() {
        final ItemSettings changed = new ItemSettings();
        changed.itemView = ItemSettings.VIEW_MODEL;
        changed.showTooltip = false;
        changed.tooltipOnLook = true;
        changed.showAdvanced = true;
        changed.mountWidth = 40;
        changed.backgroundOpacity = 60;
        changed.spin = false;
        changed.tooltipOffsetX = -120;
        changed.tooltipOffsetY = 35;
        changed.itemScale = 250;
        final ByteBuf buf = Unpooled.buffer();
        changed.write(buf);
        assertTrue(changed.sameAs(ItemSettings.read(buf)), "the settings cross the network unchanged");
        final NBTTagCompound tag = new NBTTagCompound();
        changed.write(tag);
        final ItemSettings loaded = new ItemSettings();
        loaded.read(tag);
        assertTrue(changed.sameAs(loaded), "the settings are saved unchanged");
        assertTrue(changed.sameAs(changed.copy()), "a copy keeps every setting");
        assertFalse(changed.sameContent(new ItemSettings()), "the view and tooltip switches rebuild the content");
    }

    @Test
    public void viewClamp() {
        final ItemSettings settings = new ItemSettings();
        settings.itemView = 9;
        settings.clamp();
        assertEquals(ItemSettings.VIEW_NONE, settings.itemView, "an unknown view becomes tooltip only");
        settings.showTooltip = false;
        settings.clamp();
        assertTrue(settings.showTooltip, "a display without the item keeps its tooltip");
        settings.itemScale = 1;
        settings.tooltipOffsetY = 100000;
        settings.clamp();
        assertEquals(
            ItemSettings.maxOffsetSteps(PlacementLimits.ITEM_DISPLAY),
            settings.tooltipOffsetY,
            "the tooltip offset stays within the configured reach");
        assertEquals(ItemSettings.MIN_ITEM_SCALE, settings.itemScale, "the item size has a lower limit");
    }
}
