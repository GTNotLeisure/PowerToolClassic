package com.powertoolclassic.status;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.nbt.NBTTagCompound;

import org.junit.jupiter.api.Test;

import com.powertoolclassic.status.TileMachineStatus.StatusSettings;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;

public class StatusSettingsTest {

    @Test
    public void baseToggle() {
        assertFalse(new StatusSettings().showBase, "new displays hide the base");
        final StatusSettings shown = new StatusSettings();
        shown.showBase = true;
        final NBTTagCompound tag = new NBTTagCompound();
        shown.write(tag);
        final StatusSettings loaded = new StatusSettings();
        loaded.read(tag);
        assertTrue(loaded.showBase, "a shown base is saved");
        final ByteBuf buf = Unpooled.buffer();
        shown.write(buf);
        assertTrue(StatusSettings.read(buf).showBase, "a shown base crosses the network");
        assertFalse(shown.sameAs(new StatusSettings()), "toggling the base counts as a change to send");
    }
}
