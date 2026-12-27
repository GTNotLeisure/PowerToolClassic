package com.powertoolclassic.recipe;

import java.nio.charset.StandardCharsets;

import net.minecraft.entity.player.EntityPlayerMP;

import com.powertoolclassic.network.PowerToolClassicNetwork;
import com.powertoolclassic.panel.DisplayEdits;
import com.powertoolclassic.panel.SyncSize;
import com.powertoolclassic.permission.EditGate;
import com.powertoolclassic.recipe.TileRecipeDisplay.RecipeSettings;

import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.IMessageHandler;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;
import io.netty.buffer.ByteBuf;

public class PacketUpdateRecipeDisplay implements IMessage {

    public int x, y, z;
    public String recipe;
    public boolean malformed;
    public RecipeSettings settings, sentBefore;

    // A client cannot send a packet above 32766 bytes, and everything but the recipe takes 19 of them.
    private static final int MAX_SENT_BYTES = 32766 - 19;

    public PacketUpdateRecipeDisplay() {}

    public PacketUpdateRecipeDisplay(TileRecipeDisplay display, String recipe, RecipeSettings settings,
        RecipeSettings sentBefore) {
        this.x = display.xCoord;
        this.y = display.yCoord;
        this.z = display.zCoord;
        this.recipe = recipe;
        this.settings = settings;
        this.sentBefore = sentBefore;
    }

    public static boolean canSend(String recipe) {
        return TileRecipeDisplay.isStorableRecipe(recipe)
            && recipe.getBytes(StandardCharsets.UTF_8).length <= MAX_SENT_BYTES
            && RecipeJson.isSafe(recipe);
    }

    // ByteBufUtils.writeUTF8String refuses strings above 16383 bytes, which recipes with item NBT exceed.
    @Override
    public void toBytes(ByteBuf buf) {
        buf.writeInt(x);
        buf.writeInt(y);
        buf.writeInt(z);
        buf.writeBoolean(settings != null);
        if (settings != null) settings.write(buf);
        buf.writeBoolean(recipe != null);
        if (recipe != null) {
            final byte[] bytes = recipe.getBytes(StandardCharsets.UTF_8);
            buf.writeInt(bytes.length);
            buf.writeBytes(bytes);
        }
        if (sentBefore != null) sentBefore.write(buf);
    }

    @Override
    public void fromBytes(ByteBuf buf) {
        x = buf.readInt();
        y = buf.readInt();
        z = buf.readInt();
        settings = buf.readBoolean() ? RecipeSettings.read(buf) : null;
        if (buf.readBoolean()) readRecipe(buf);
        if (!malformed && buf.isReadable()) sentBefore = RecipeSettings.read(buf);
    }

    private void readRecipe(ByteBuf buf) {
        final int length = buf.readInt();
        if (length < 0 || length > TileRecipeDisplay.MAX_RECIPE_BYTES || length > buf.readableBytes()) {
            malformed = true;
            return;
        }
        final byte[] bytes = new byte[length];
        buf.readBytes(bytes);
        recipe = new String(bytes, StandardCharsets.UTF_8);
        malformed = !TileRecipeDisplay.isStorableRecipe(recipe) || !RecipeJson.isSafe(recipe);
    }

    private void apply(EntityPlayerMP player) {
        final TileRecipeDisplay display = DisplayEdits
            .editable(player, x, y, z, TileRecipeDisplay.class, tile -> tile.owner, recipe != null);
        if (display == null) return;
        if (settings != null) display.applyEdit(settings, sentBefore);
        if (recipe != null) {
            final String before = display.recipe;
            display.recipe = recipe;
            if (!SyncSize.fits(display.writeSyncTag())) {
                display.recipe = before;
                EditGate.tell(player, "powertoolclassic.gui.too_large");
            }
        }
        display.changed();
    }

    public static class Handler implements IMessageHandler<PacketUpdateRecipeDisplay, IMessage> {

        @Override
        public IMessage onMessage(PacketUpdateRecipeDisplay message, MessageContext context) {
            if (message.malformed) return null;
            final EntityPlayerMP player = context.getServerHandler().playerEntity;
            PowerToolClassicNetwork.runOnServerThread(() -> message.apply(player));
            return null;
        }
    }
}
