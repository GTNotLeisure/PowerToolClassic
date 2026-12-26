package com.powertoolclassic.panel;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Collections;
import java.util.Random;

import net.minecraft.network.play.server.S35PacketUpdateTileEntity;

import org.junit.jupiter.api.Test;

import com.powertoolclassic.recipe.TileRecipeDisplay;
import com.powertoolclassic.sign.TileHoloSignPlain;

public class SyncSizeTest {

    @Test
    public void recipeUsesCompressedSize() {
        final TileRecipeDisplay display = new TileRecipeDisplay();
        display.recipe = String.join("", Collections.nCopies(TileRecipeDisplay.MAX_RECIPE_LENGTH, "a"));
        assertTrue(SyncSize.fits(display.writeSyncTag()), "a compressible recipe fits even at the character limit");
        final TileRecipeDisplay client = new TileRecipeDisplay();
        client.onDataPacket(null, (S35PacketUpdateTileEntity) display.getDescriptionPacket());
        assertEquals(display.recipe, client.recipe);

        display.recipe = largeText();
        assertTrue(TileRecipeDisplay.isStorableRecipe(display.recipe));
        assertFalse(SyncSize.fits(display.writeSyncTag()), "a storable recipe can still exceed the sync limit");
    }

    @Test
    public void signIncludesResolvedLines() {
        final TileHoloSignPlain sign = new TileHoloSignPlain();
        sign.shownLines.add("Welcome");
        assertTrue(SyncSize.fits(sign.writeSyncTag()));
        final TileHoloSignPlain client = new TileHoloSignPlain();
        client.onDataPacket(null, (S35PacketUpdateTileEntity) sign.getDescriptionPacket());
        assertEquals(sign.shownLines, client.shownLines);

        sign.shownLines.add(largeText());
        assertTrue(SyncSize.fits(sign.writeEditTag()));
        assertFalse(SyncSize.fits(sign.writeSyncTag()), "the packet also carries the resolved lines");
    }

    private static String largeText() {
        // Random two-byte characters stay within the NBT string limit but compress poorly.
        final Random random = new Random(42);
        final StringBuilder text = new StringBuilder();
        for (int i = 0; i < 24000; i++) text.append((char) (0x80 + random.nextInt(0x800 - 0x80)));
        return text.toString();
    }
}
