package com.powertoolclassic.client.glass;

import net.minecraft.client.Minecraft;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraftforge.common.MinecraftForge;

import com.powertoolclassic.glass.ItemExamineGlass;

import cpw.mods.fml.common.FMLCommonHandler;

public class ExamineGlassClient {

    private ExamineGlassClient() {}

    public static void init() {
        final GlassOutlines outlines = new GlassOutlines();
        FMLCommonHandler.instance()
            .bus()
            .register(outlines);
        MinecraftForge.EVENT_BUS.register(outlines);
        ItemExamineGlass.clientOpenScreen = ExamineGlassClient::openScreen;
    }

    private static void openScreen() {
        final Minecraft mc = Minecraft.getMinecraft();
        final EntityPlayer player = mc.thePlayer;
        if (player == null) return;
        final int slot = player.inventory.currentItem;
        final ItemStack stack = player.inventory.getStackInSlot(slot);
        if (stack == null || !(stack.getItem() instanceof ItemExamineGlass)) return;
        ExamineGlassGui.open(slot, ItemExamineGlass.readGroups(stack));
    }
}
