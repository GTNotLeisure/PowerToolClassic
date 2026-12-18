/*
 * Adapted from PowerTool's HolographicSignBlock (TeaCon, GPL-3.0),
 * modified for Minecraft 1.7.10 starting 2026-12-08.
 */
package com.powertoolclassic.sign;

import java.util.function.Predicate;

import net.minecraft.block.BlockContainer;
import net.minecraft.block.material.Material;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.event.ClickEvent;
import net.minecraft.item.ItemStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.Vec3;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

import com.powertoolclassic.network.PowerToolClassicNetwork;
import com.powertoolclassic.panel.PanelMount;
import com.powertoolclassic.permission.EditGate;
import com.powertoolclassic.permission.EditPermission;

public class BlockHoloSign extends BlockContainer {

    public static final int META_LIT = 0, META_UNLIT = 1;
    public static final int FULL_LIGHT = 15;

    public static Predicate<TileHoloSign> clientPassThrough = sign -> false;

    public final SignType type;

    public BlockHoloSign(SignType type) {
        super(Material.glass);
        this.type = type;
        setHardness(1.0F);
        setBlockName("powertoolclassic." + type.registryName);
        setBlockTextureName("powertoolclassic:" + type.textureName);
        setCreativeTab(CreativeTabs.tabDecorations);
    }

    @Override
    public TileEntity createNewTileEntity(World world, int meta) {
        return type.createTile();
    }

    @Override
    public int getRenderType() {
        return -1;
    }

    @Override
    public boolean isOpaqueCube() {
        return false;
    }

    @Override
    public boolean renderAsNormalBlock() {
        return false;
    }

    @Override
    public AxisAlignedBB getCollisionBoundingBoxFromPool(World world, int x, int y, int z) {
        return null;
    }

    @Override
    public void setBlockBoundsBasedOnState(IBlockAccess world, int x, int y, int z) {
        final int side = PanelMount.sideAt(world, x, y, z);
        if (PanelMount.isMounted(side)) PanelMount.setPlateBounds(this, side);
        else setBlockBounds(0, 0, 0, 1, 1, 1);
    }

    @Override
    public void setBlockBoundsForItemRender() {
        setBlockBounds(0, 0, 0, 1, 1, 1);
    }

    @Override
    public int getLightValue(IBlockAccess world, int x, int y, int z) {
        if (world.getBlock(x, y, z) != this) return super.getLightValue(world, x, y, z);
        return world.getBlockMetadata(x, y, z) == META_UNLIT ? 0 : FULL_LIGHT;
    }

    @Override
    public int damageDropped(int meta) {
        return 0;
    }

    @Override
    public MovingObjectPosition collisionRayTrace(World world, int x, int y, int z, Vec3 start, Vec3 end) {
        if (world.isRemote && type == SignType.PLAIN
            && world.getTileEntity(x, y, z) instanceof TileHoloSign sign
            && clientPassThrough.test(sign)) {
            return null;
        }
        return super.collisionRayTrace(world, x, y, z, start, end);
    }

    @Override
    public void onBlockPlacedBy(World world, int x, int y, int z, EntityLivingBase placer, ItemStack stack) {
        if (world.getTileEntity(x, y, z) instanceof TileHoloSign sign && placer instanceof EntityPlayer player) {
            sign.owner = player.getUniqueID();
        }
    }

    @Override
    public boolean onBlockActivated(World world, int x, int y, int z, EntityPlayer player, int side, float hitX,
        float hitY, float hitZ) {
        if (PanelMount.forwardClickToSupport(world, x, y, z, player, hitX, hitY, hitZ)) return true;
        if (world.isRemote) return true;
        if (!(world.getTileEntity(x, y, z) instanceof TileHoloSign sign) || !(player instanceof EntityPlayerMP mp)) {
            return true;
        }
        final boolean editable = EditPermission.canEdit(mp, sign.owner);
        if (editable && (!player.isSneaking() || sign.isMounted())) {
            PowerToolClassicNetwork.CHANNEL.sendTo(new PacketSignInteract(sign, PacketSignInteract.ACTION_EDIT), mp);
            return true;
        }
        if (type == SignType.PLAIN) {
            if (!editable) EditGate.tell(mp, EditGate.NO_PERMISSION);
            return true;
        }
        if (sign instanceof TileHoloSignRawJson json) runClickCommand(mp, json);
        PowerToolClassicNetwork.CHANNEL.sendTo(new PacketSignInteract(sign, PacketSignInteract.ACTION_USE), mp);
        return true;
    }

    private static void runClickCommand(EntityPlayerMP player, TileHoloSignRawJson sign) {
        final ClickEvent event = sign.findClickEvent(player.getCommandSenderName());
        if (event == null || event.getAction() != ClickEvent.Action.RUN_COMMAND) return;
        if (!HoloSigns.allowClickCommands || HoloSigns.clickCommandsNeedOperatorEditor && !sign.editedByOp) {
            player.addChatMessage(new ChatComponentTranslation("powertoolclassic.sign.command_disabled"));
            return;
        }
        MinecraftServer.getServer()
            .getCommandManager()
            .executeCommand(player, event.getValue());
    }
}
