package com.powertoolclassic.itemdisplay;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.Random;

import net.minecraft.nbt.NBTTagCompound;

import org.junit.jupiter.api.Test;

public class ItemCodecTest {

    @Test
    public void roundTrip() {
        final NBTTagCompound tag = new NBTTagCompound();
        tag.setString("id", "minecraft:stone");
        tag.setShort("Damage", (short) 3);
        final NBTTagCompound decoded = ItemCodec.decode(ItemCodec.encode(tag));
        assertNotNull(decoded, "a small item tag survives encoding");
        assertEquals(3, decoded.getShort("Damage"), "the decoded tag keeps its values");
    }

    @Test
    public void tooLarge() {
        final byte[] noise = new byte[ItemCodec.MAX_ITEM_BYTES * 2];
        new Random(1).nextBytes(noise);
        final NBTTagCompound tag = new NBTTagCompound();
        tag.setByteArray("data", noise);
        assertNull(ItemCodec.encode(tag), "an item that does not compress under the limit is refused");
    }

    @Test
    public void badBytes() {
        assertNull(ItemCodec.decode(new byte[] { 1, 2, 3 }), "garbage bytes decode to nothing");
        assertNull(ItemCodec.decode(null), "missing bytes decode to nothing");
    }

    @Test
    public void bombCapped() {
        final NBTTagCompound tag = new NBTTagCompound();
        tag.setByteArray("zeros", new byte[(int) ItemCodec.MAX_ITEM_NBT_BYTES * 2]);
        final byte[] bytes = ItemCodec.encode(tag);
        assertNotNull(bytes, "zeros compress far below the byte limit");
        assertNull(ItemCodec.decode(bytes), "a tag that unpacks past the size limit is refused");
    }
}
