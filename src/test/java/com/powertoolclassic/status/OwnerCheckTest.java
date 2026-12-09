package com.powertoolclassic.status;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.UUID;

import net.minecraft.nbt.NBTTagCompound;

import org.junit.jupiter.api.Test;

public class OwnerCheckTest {

    private static final UUID PLAYER = UUID.fromString("11111111-2222-3333-4444-555555555555");

    private static NBTTagCompound owner(String uuid, String name) {
        final NBTTagCompound tag = new NBTTagCompound();
        tag.setString(StatusBinding.GT_OWNER_UUID, uuid);
        tag.setString(StatusBinding.GT_OWNER_NAME, name);
        return tag;
    }

    @Test
    public void ownerRules() {
        assertTrue(
            StatusBinding.isOwnerInTag(new NBTTagCompound(), PLAYER, "Steve"),
            "a block without owner keys is not a GT machine and is allowed");
        assertTrue(
            StatusBinding.isOwnerInTag(
                owner(
                    PLAYER.toString()
                        .toUpperCase(),
                    "Alex"),
                PLAYER,
                "Steve"),
            "a matching UUID wins over the name, ignoring case");
        assertFalse(
            StatusBinding.isOwnerInTag(
                owner(
                    UUID.randomUUID()
                        .toString(),
                    "Steve"),
                PLAYER,
                "Steve"),
            "another UUID is refused even with the same name");
        assertTrue(
            StatusBinding.isOwnerInTag(owner("", "steve"), PLAYER, "Steve"),
            "without a UUID the name decides, ignoring case");
        assertFalse(
            StatusBinding.isOwnerInTag(owner("", ""), PLAYER, "Steve"),
            "a GT machine with empty owner data is refused");
    }
}
