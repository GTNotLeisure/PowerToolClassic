package com.holoboard.status;

import java.util.List;

import net.minecraft.block.Block;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.StatCollector;
import net.minecraft.world.World;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

public class ItemBlockMachineStatus extends ItemBlock {

    public static final String TAG_TARGET = "HoloBoardTarget", TAG_DIMENSION = "Dimension", TAG_X = "X", TAG_Y = "Y",
        TAG_Z = "Z";

    public ItemBlockMachineStatus(Block block) {
        super(block);
    }

    public static NBTTagCompound getRecordedTarget(ItemStack stack) {
        if (stack == null || !stack.hasTagCompound()
            || !stack.getTagCompound()
                .hasKey(TAG_TARGET))
            return null;
        return stack.getTagCompound()
            .getCompoundTag(TAG_TARGET);
    }

    public static void recordTarget(ItemStack stack, int dimension, int x, int y, int z) {
        final NBTTagCompound target = new NBTTagCompound();
        target.setInteger(TAG_DIMENSION, dimension);
        target.setInteger(TAG_X, x);
        target.setInteger(TAG_Y, y);
        target.setInteger(TAG_Z, z);
        if (!stack.hasTagCompound()) stack.setTagCompound(new NBTTagCompound());
        stack.getTagCompound()
            .setTag(TAG_TARGET, target);
    }

    @Override
    @SideOnly(Side.CLIENT)
    public boolean func_150936_a(World world, int x, int y, int z, int side, EntityPlayer player, ItemStack stack) {
        return player.isSneaking() || super.func_150936_a(world, x, y, z, side, player, stack);
    }

    @Override
    public boolean onItemUse(ItemStack stack, EntityPlayer player, World world, int x, int y, int z, int side,
        float hitX, float hitY, float hitZ) {
        if (!player.isSneaking()) return super.onItemUse(stack, player, world, x, y, z, side, hitX, hitY, hitZ);
        if (!world.isRemote && player instanceof EntityPlayerMP playerMP) {
            StatusBinding.recordTarget(stack, playerMP, world, x, y, z);
        }
        return true;
    }

    @Override
    public boolean placeBlockAt(ItemStack stack, EntityPlayer player, World world, int x, int y, int z, int side,
        float hitX, float hitY, float hitZ, int metadata) {
        if (!super.placeBlockAt(stack, player, world, x, y, z, side, hitX, hitY, hitZ, metadata)) return false;
        if (!world.isRemote && player instanceof EntityPlayerMP playerMP) {
            StatusBinding.bindOnPlace(stack, playerMP, world, x, y, z, side);
        }
        return true;
    }

    @Override
    @SideOnly(Side.CLIENT)
    @SuppressWarnings({ "rawtypes", "unchecked" })
    public void addInformation(ItemStack stack, EntityPlayer player, List lines, boolean advanced) {
        final NBTTagCompound target = getRecordedTarget(stack);
        if (target == null) {
            lines.add(EnumChatFormatting.GRAY + StatCollector.translateToLocal("holoboard.machine_status.item.hint"));
            return;
        }
        lines.add(
            EnumChatFormatting.AQUA + StatCollector.translateToLocalFormatted(
                "holoboard.machine_status.item.target",
                target.getInteger(TAG_X),
                target.getInteger(TAG_Y),
                target.getInteger(TAG_Z),
                target.getInteger(TAG_DIMENSION)));
        lines.add(EnumChatFormatting.GRAY + StatCollector.translateToLocal("holoboard.machine_status.item.place"));
    }
}
