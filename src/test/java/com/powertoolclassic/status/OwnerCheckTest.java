package com.powertoolclassic.status;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.UUID;

import org.junit.jupiter.api.Test;

public class OwnerCheckTest {

    private static final UUID PLAYER = UUID.fromString("11111111-2222-3333-4444-555555555555");

    @Test
    public void ownerRules() {
        assertTrue(StatusBinding.isOwner(PLAYER, "Alex", PLAYER, "Steve"), "a matching UUID wins over the name");
        assertFalse(
            StatusBinding.isOwner(UUID.randomUUID(), "Steve", PLAYER, "Steve"),
            "another UUID is refused even with the same name");
        assertTrue(
            StatusBinding.isOwner(null, "steve", PLAYER, "Steve"),
            "without a UUID the name decides, ignoring case");
        assertFalse(StatusBinding.isOwner(null, "", PLAYER, "Steve"), "a GT machine with empty owner data is refused");
        assertFalse(
            StatusBinding.isOwner(null, null, PLAYER, "Steve"),
            "a GT machine without any owner data is refused");
    }
}
