package com.powertoolclassic.recipe;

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
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

import com.powertoolclassic.network.PowerToolClassicNetwork;
import com.powertoolclassic.panel.PanelMount;
import com.powertoolclassic.panel.PanelPlacement;
import com.powertoolclassic.permission.EditPermission;

public class BlockRecipeDisplay extends BlockContainer {

    public BlockRecipeDisplay() {
        super(Material.glass);
        setHardness(1.0F);
        setBlockName("powertoolclassic." + RecipeDisplays.REGISTRY_NAME);
        setBlockTextureName("powertoolclassic:" + RecipeDisplays.REGISTRY_NAME);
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
    public void onBlockPlacedBy(World world, int x, int y, int z, EntityLivingBase placer, ItemStack stack) {
        if (!(world.getTileEntity(x, y, z) instanceof TileRecipeDisplay display)) return;
        display.facing = PanelPlacement.facingOf(placer);
        if (placer instanceof EntityPlayer player) display.owner = player.getUniqueID();
    }

    @Override
    public boolean onBlockActivated(World world, int x, int y, int z, EntityPlayer player, int side, float hitX,
        float hitY, float hitZ) {
        if (PanelMount.forwardClickToSupport(world, x, y, z, player, hitX, hitY, hitZ)) return true;
        if (world.isRemote) return true;
        if (!(world.getTileEntity(x, y, z) instanceof TileRecipeDisplay display)) return true;
        if (EditPermission.canEdit(player, display.owner) && player instanceof EntityPlayerMP playerMP) {
            PowerToolClassicNetwork.CHANNEL.sendTo(new PacketOpenRecipeDisplay(display), playerMP);
        } else {
            player.addChatMessage(new ChatComponentTranslation("powertoolclassic.recipe_display.no_permission"));
        }
        return true;
    }
}
