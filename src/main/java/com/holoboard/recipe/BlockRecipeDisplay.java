package com.holoboard.recipe;

import net.minecraft.block.BlockContainer;
import net.minecraft.block.material.Material;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.world.World;

import com.holoboard.network.HoloBoardNetwork;
import com.holoboard.panel.PanelPlacement;
import com.holoboard.permission.EditPermission;

public class BlockRecipeDisplay extends BlockContainer {

    public BlockRecipeDisplay() {
        super(Material.glass);
        setHardness(1.0F);
        setBlockName("holoboard." + RecipeDisplays.REGISTRY_NAME);
        setBlockTextureName("holoboard:" + RecipeDisplays.REGISTRY_NAME);
        setCreativeTab(CreativeTabs.tabDecorations);
    }

    @Override
    public TileEntity createNewTileEntity(World world, int meta) {
        return new TileRecipeDisplay();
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
    public void onBlockPlacedBy(World world, int x, int y, int z, EntityLivingBase placer, ItemStack stack) {
        if (!(world.getTileEntity(x, y, z) instanceof TileRecipeDisplay display)) return;
        display.facing = PanelPlacement.facingOf(placer);
        if (placer instanceof EntityPlayer player) display.owner = player.getUniqueID();
    }

    @Override
    public boolean onBlockActivated(World world, int x, int y, int z, EntityPlayer player, int side, float hitX,
        float hitY, float hitZ) {
        if (world.isRemote) return true;
        if (!(world.getTileEntity(x, y, z) instanceof TileRecipeDisplay display)) return true;
        if (EditPermission.canEdit(player, display.owner) && player instanceof EntityPlayerMP playerMP) {
            HoloBoardNetwork.CHANNEL.sendTo(new PacketOpenRecipeDisplay(display), playerMP);
        } else {
            player.addChatMessage(new ChatComponentTranslation("holoboard.recipe_display.no_permission"));
        }
        return true;
    }
}
