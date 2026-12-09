/*
 * Adapted from PowerTool's ExamineHoloGlassScreen (TeaCon, GPL-3.0),
 * modified for Minecraft 1.7.10 starting 2026-12-08.
 */
package com.powertoolclassic.client.glass;

import java.util.EnumSet;

import net.minecraft.client.Minecraft;
import net.minecraft.item.ItemStack;
import net.minecraft.util.StatCollector;

import com.cleanroommc.modularui.api.drawable.IKey;
import com.cleanroommc.modularui.factory.ClientGUI;
import com.cleanroommc.modularui.screen.ModularPanel;
import com.cleanroommc.modularui.utils.Alignment;
import com.cleanroommc.modularui.widgets.layout.Flow;
import com.powertoolclassic.client.panel.EditorScreen;
import com.powertoolclassic.client.panel.PanelControls;
import com.powertoolclassic.glass.GlassGroup;
import com.powertoolclassic.glass.ItemExamineGlass;
import com.powertoolclassic.glass.PacketGlassSelection;
import com.powertoolclassic.network.PowerToolClassicNetwork;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

@SideOnly(Side.CLIENT)
public class ExamineGlassGui implements EditorScreen.Listener {

    private static final int WIDTH = 234, PADDING = 7, INNER = WIDTH - PADDING * 2;

    private final int slot;
    private final EnumSet<GlassGroup> selected;
    private final EnumSet<GlassGroup> original;

    private ExamineGlassGui(int slot, EnumSet<GlassGroup> selected) {
        this.slot = slot;
        this.selected = EnumSet.copyOf(selected);
        this.original = EnumSet.copyOf(selected);
    }

    public static void open(int slot, EnumSet<GlassGroup> selected) {
        final ExamineGlassGui gui = new ExamineGlassGui(slot, selected);
        EditorScreen.open(gui.buildPanel(), gui);
    }

    private ModularPanel buildPanel() {
        final Flow column = Flow.column()
            .widthRel(1f)
            .coverChildrenHeight()
            .childPadding(PanelControls.GAP)
            .child(
                PanelControls.label(INNER, IKey.lang("powertoolclassic.glass.screen.title"))
                    .alignment(Alignment.Center))
            .child(
                IKey.lang("powertoolclassic.glass.screen.hint")
                    .asWidget()
                    .width(INNER)
                    .alignment(Alignment.Center));
        for (GlassGroup group : GlassGroup.values()) {
            column.child(
                PanelControls
                    .button(INNER, () -> label(group), () -> { if (!selected.remove(group)) selected.add(group); }));
        }
        column.child(PanelControls.button(INNER, () -> StatCollector.translateToLocal("gui.done"), ClientGUI::close));
        return new ModularPanel("powertoolclassic_examine_glass").width(WIDTH)
            .coverChildrenHeight()
            .padding(PADDING)
            .child(column);
    }

    private String label(GlassGroup group) {
        final String state = StatCollector.translateToLocal(
            selected.contains(group) ? "powertoolclassic.glass.screen.on" : "powertoolclassic.glass.screen.off");
        return StatCollector.translateToLocalFormatted(
            "powertoolclassic.glass.screen.group",
            StatCollector.translateToLocal(group.langKey()),
            state);
    }

    @Override
    public void update() {}

    @Override
    public void opened() {}

    @Override
    public void closed() {
        final Minecraft mc = Minecraft.getMinecraft();
        if (selected.equals(original) || mc.thePlayer == null) return;
        final ItemStack stack = mc.thePlayer.inventory.getStackInSlot(slot);
        if (stack == null || !(stack.getItem() instanceof ItemExamineGlass)) return;
        ItemExamineGlass.writeGroups(stack, selected);
        PowerToolClassicNetwork.CHANNEL.sendToServer(new PacketGlassSelection(slot, selected));
        original.clear();
        original.addAll(selected);
    }
}
