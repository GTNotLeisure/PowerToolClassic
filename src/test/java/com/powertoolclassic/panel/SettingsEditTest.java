package com.powertoolclassic.panel;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.Collections;

import org.junit.jupiter.api.Test;

import com.powertoolclassic.imagedisplay.PacketUpdateImageDisplay;
import com.powertoolclassic.imagedisplay.TileImageDisplay;
import com.powertoolclassic.imagedisplay.TileImageDisplay.ImageSettings;
import com.powertoolclassic.itemdisplay.PacketUpdateItemDisplay;
import com.powertoolclassic.itemdisplay.TileItemDisplay;
import com.powertoolclassic.itemdisplay.TileItemDisplay.ItemSettings;
import com.powertoolclassic.recipe.PacketUpdateRecipeDisplay;
import com.powertoolclassic.recipe.TileRecipeDisplay;
import com.powertoolclassic.recipe.TileRecipeDisplay.RecipeSettings;
import com.powertoolclassic.status.PacketStatusAction;
import com.powertoolclassic.status.TileMachineStatus;
import com.powertoolclassic.status.TileMachineStatus.StatusSettings;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;

public class SettingsEditTest {

    private static Object another(Object value) {
        if (value instanceof Boolean flag) return !flag;
        if (value instanceof Integer number) return number > 1 ? number - 1 : number + 1;
        return "another";
    }

    // Two players have the display open: one changed the scale, the other changes one setting after the other.
    private static <S extends PanelPlacement & SettingsCopy<S>> void bothKept(TileDisplay<S> display)
        throws IllegalAccessException {
        final S opened = display.settings.copy();
        for (Field field : opened.getClass()
            .getFields()) {
            if (Modifier.isStatic(field.getModifiers())) continue;
            final S byOther = opened.copy(), edited = opened.copy();
            byOther.scale = 150;
            display.applySettings(byOther);
            final Object value = another(field.get(opened));
            field.set(edited, value);
            display.applyEdit(edited, opened);
            final String name = opened.getClass()
                .getSimpleName() + "."
                + field.getName();
            assertEquals(value, field.get(display.settings), name + " is applied");
            if (!field.getName()
                .equals("scale")) assertEquals(150, display.settings.scale, "the scale stays after changing " + name);
            display.applyEdit(opened, edited);
            assertEquals(field.get(opened), field.get(display.settings), name + " can be set back");
        }
    }

    @Test
    public void everySetting() throws IllegalAccessException {
        bothKept(new TileRecipeDisplay());
        bothKept(new TileItemDisplay());
        bothKept(new TileImageDisplay());
        bothKept(new TileMachineStatus());
    }

    @Test
    public void withoutSentBefore() {
        final TileItemDisplay display = new TileItemDisplay();
        final ItemSettings byOther = new ItemSettings(), edited = new ItemSettings();
        byOther.scale = 150;
        display.applySettings(byOther);
        edited.rotation = 45;
        display.applyEdit(edited, null);
        assertEquals(PanelPlacement.DEFAULT_SCALE, display.settings.scale, "all settings of such an edit are applied");
        assertEquals(45, display.settings.rotation, "including the changed one");
    }

    @Test
    public void editIsClamped() {
        final TileItemDisplay display = new TileItemDisplay();
        final ItemSettings edited = new ItemSettings();
        edited.itemScale = Short.MAX_VALUE;
        final ItemSettings shown = display.settings;
        display.applyEdit(edited, new ItemSettings());
        assertEquals(ItemSettings.MAX_ITEM_SCALE, display.settings.itemScale, "a value above its limit is cut");
        assertNotEquals(shown, display.settings, "the settings are replaced, by which render caches notice a change");
    }

    private static ItemSettings sentBefore(int source, byte[] item) {
        final ItemSettings before = new ItemSettings();
        before.rotation = 30;
        final ByteBuf buf = Unpooled.buffer();
        new PacketUpdateItemDisplay(new TileItemDisplay(), new ItemSettings(), before, source, item).toBytes(buf);
        final PacketUpdateItemDisplay read = new PacketUpdateItemDisplay();
        read.fromBytes(buf);
        return read.sentBefore;
    }

    private static ImageSettings sentBefore(boolean link, int source, String hash) {
        final ImageSettings before = new ImageSettings();
        before.rotation = 30;
        final TileImageDisplay display = new TileImageDisplay();
        final ByteBuf buf = Unpooled.buffer();
        (link ? PacketUpdateImageDisplay.link(display, new ImageSettings(), before, "https://example.com/a.png", 30, 20)
            : new PacketUpdateImageDisplay(display, new ImageSettings(), before, source, hash)).toBytes(buf);
        final PacketUpdateImageDisplay read = new PacketUpdateImageDisplay();
        read.fromBytes(buf);
        return read.sentBefore;
    }

    @Test
    public void crossesNetwork() {
        assertEquals(30, sentBefore(PacketUpdateItemDisplay.ITEM_KEEP, null).rotation, "without an item");
        assertEquals(30, sentBefore(PacketUpdateItemDisplay.ITEM_SENT, new byte[] { 1, 2 }).rotation, "after an item");
        assertEquals(30, sentBefore(false, PacketUpdateImageDisplay.IMAGE_KEEP, null).rotation, "without an image");
        final String hash = String.join("", Collections.nCopies(64, "a"));
        assertEquals(30, sentBefore(false, PacketUpdateImageDisplay.IMAGE_SET, hash).rotation, "after an image");
        assertEquals(30, sentBefore(true, 0, null).rotation, "after a link");
        final RecipeSettings before = new RecipeSettings();
        before.rotation = 30;
        final ByteBuf buf = Unpooled.buffer();
        new PacketUpdateRecipeDisplay(new TileRecipeDisplay(), "recipe", new RecipeSettings(), before).toBytes(buf);
        final PacketUpdateRecipeDisplay read = new PacketUpdateRecipeDisplay();
        read.fromBytes(buf);
        assertEquals(30, read.sentBefore.rotation, "after a recipe");
        final StatusSettings statusBefore = new StatusSettings();
        statusBefore.rotation = 30;
        final ByteBuf status = Unpooled.buffer(), again = Unpooled.buffer(), without = Unpooled.buffer();
        PacketStatusAction.settings(new TileMachineStatus(), new StatusSettings(), statusBefore)
            .toBytes(status);
        PacketStatusAction.settings(new TileMachineStatus(), new StatusSettings(), null)
            .toBytes(without);
        final ByteBuf sent = status.copy();
        final PacketStatusAction readStatus = new PacketStatusAction();
        readStatus.fromBytes(status);
        readStatus.toBytes(again);
        assertEquals(sent, again, "the settings of a status display are all read");
        assertNotEquals(without, again, "with the ones sent before");
    }
}
