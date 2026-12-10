package com.powertoolclassic.recipe;

import java.nio.charset.StandardCharsets;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.world.World;

import com.powertoolclassic.network.PowerToolClassicNetwork;
import com.powertoolclassic.panel.SyncSize;
import com.powertoolclassic.permission.EditGate;
import com.powertoolclassic.recipe.TileRecipeDisplay.DisplaySettings;

import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.IMessageHandler;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;
import io.netty.buffer.ByteBuf;

public class PacketUpdateRecipeDisplay implements IMessage {

    private int x, y, z;
    private String recipe;
    private boolean malformed;
    private DisplaySettings settings;

    public PacketUpdateRecipeDisplay() {}

    public PacketUpdateRecipeDisplay(TileRecipeDisplay display, String recipe, DisplaySettings settings) {
        this.x = display.xCoord;
        this.y = display.yCoord;
        this.z = display.zCoord;
        this.recipe = recipe;
        this.settings = settings;
    }

    public boolean isMalformed() {
        return malformed;
    }

    public String getRecipe() {
        return recipe;
    }

    public DisplaySettings getSettings() {
        return settings;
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
    }

    @Override
    public void fromBytes(ByteBuf buf) {
        x = buf.readInt();
        y = buf.readInt();
        z = buf.readInt();
        settings = buf.readBoolean() ? DisplaySettings.read(buf) : null;
        if (!buf.readBoolean()) return;
        final int length = buf.readInt();
        if (length < 0 || length > TileRecipeDisplay.MAX_RECIPE_BYTES || length > buf.readableBytes()) {
            malformed = true;
            return;
        }
        final byte[] bytes = new byte[length];
        buf.readBytes(bytes);
        recipe = new String(bytes, StandardCharsets.UTF_8);
        malformed = !TileRecipeDisplay.isStorableRecipe(recipe);
    }

    private void apply(EntityPlayerMP player) {
        final World world = player.worldObj;
        if (!world.blockExists(x, y, z)) return;
        if (!(world.getTileEntity(x, y, z) instanceof TileRecipeDisplay display)) return;
        if (!EditGate.mayEdit(player, display, display.owner)) return;
        if (recipe != null ? EditGate.contentTooFast(player, display) : EditGate.settingsTooFast(player, display))
            return;
        if (settings != null) display.applySettings(settings);
        if (recipe != null) {
            final String before = display.recipe;
            display.recipe = recipe;
            if (!SyncSize.fits(display)) {
                display.recipe = before;
                EditGate.tell(player, "powertoolclassic.gui.too_large");
            }
        }
        display.markDirty();
        world.markBlockForUpdate(x, y, z);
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
