/*
 * Adapted from PowerTool's ExamineHoloGlass (TeaCon, GPL-3.0),
 * modified for Minecraft 1.7.10 starting 2026-12-08.
 */
package com.powertoolclassic.glass;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;

import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.nbt.NBTTagString;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.StatCollector;
import net.minecraft.world.World;
import net.minecraftforge.common.util.Constants;

import com.powertoolclassic.PowerToolClassic;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

public class ItemExamineGlass extends Item {

    public static final String TAG_GROUPS = "ExamineGroups";
    public static final int HELMET_ARMOR_TYPE = 0, HELMET_ARMOR_INDEX = 3, HELMET_EQUIPMENT_SLOT = 4;

    public static Runnable clientOpenScreen = () -> {};

    public ItemExamineGlass() {
        setMaxStackSize(1);
        setUnlocalizedName(PowerToolClassic.MODID + "." + ExamineGlass.REGISTRY_NAME);
        setTextureName(PowerToolClassic.MODID + ":" + ExamineGlass.REGISTRY_NAME);
        setCreativeTab(CreativeTabs.tabTools);
    }

    @Override
    public ItemStack onItemRightClick(ItemStack stack, World world, EntityPlayer player) {
        if (player.isSneaking()) {
            if (player.getCurrentArmor(HELMET_ARMOR_INDEX) == null) {
                player.setCurrentItemOrArmor(HELMET_EQUIPMENT_SLOT, stack.copy());
                stack.stackSize = 0;
            }
            return stack;
        }
        if (world.isRemote) clientOpenScreen.run();
        return stack;
    }

    @Override
    public boolean isValidArmor(ItemStack stack, int armorType, Entity entity) {
        return armorType == HELMET_ARMOR_TYPE;
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void addInformation(ItemStack stack, EntityPlayer player, List<String> tooltip, boolean advanced) {
        tooltip.add(EnumChatFormatting.GRAY + StatCollector.translateToLocal("powertoolclassic.glass.tooltip"));
        tooltip.add(EnumChatFormatting.GRAY + StatCollector.translateToLocal("powertoolclassic.glass.tooltip.use"));
        final Set<GlassGroup> groups = readGroups(stack);
        if (groups.isEmpty()) {
            tooltip.add(
                EnumChatFormatting.DARK_GRAY + StatCollector.translateToLocal("powertoolclassic.glass.tooltip.none"));
            return;
        }
        for (GlassGroup group : groups) {
            tooltip.add(EnumChatFormatting.AQUA + StatCollector.translateToLocal(group.langKey()));
        }
    }

    public static EnumSet<GlassGroup> readGroups(ItemStack stack) {
        final NBTTagCompound tag = stack.getTagCompound();
        if (tag == null || !tag.hasKey(TAG_GROUPS, Constants.NBT.TAG_LIST))
            return EnumSet.of(GlassGroup.POWERTOOL_CLASSIC);
        final EnumSet<GlassGroup> groups = EnumSet.noneOf(GlassGroup.class);
        final NBTTagList list = tag.getTagList(TAG_GROUPS, Constants.NBT.TAG_STRING);
        for (int i = 0; i < list.tagCount(); i++) {
            final GlassGroup group = GlassGroup.byId(list.getStringTagAt(i));
            if (group != null) groups.add(group);
        }
        return groups;
    }

    public static void writeGroups(ItemStack stack, Set<GlassGroup> groups) {
        NBTTagCompound tag = stack.getTagCompound();
        if (tag == null) {
            tag = new NBTTagCompound();
            stack.setTagCompound(tag);
        }
        final NBTTagList list = new NBTTagList();
        for (GlassGroup group : groups) {
            list.appendTag(new NBTTagString(group.id));
        }
        tag.setTag(TAG_GROUPS, list);
    }
}
