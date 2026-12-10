package com.powertoolclassic.client.itemdisplay;

import java.awt.Dimension;

import net.minecraft.item.ItemStack;

import org.lwjgl.opengl.GL11;

import com.slprime.chromatictooltips.TooltipHandler;
import com.slprime.chromatictooltips.api.TooltipContext;
import com.slprime.chromatictooltips.api.TooltipLines;
import com.slprime.chromatictooltips.api.TooltipRequest;
import com.slprime.chromatictooltips.api.TooltipTarget;
import com.slprime.chromatictooltips.util.TooltipUtils;

public class ChromaticTooltipBox implements ItemContent.TooltipBox {

    private static long built;

    private final TooltipContext context;
    private final long id = ++built;
    private final Dimension size;

    private ChromaticTooltipBox(TooltipContext context, Dimension size) {
        this.context = context;
        this.size = size;
    }

    public static ChromaticTooltipBox create(ItemStack stack) {
        final TooltipContext context = TooltipHandler.createTooltipContext(
            new TooltipRequest(null, TooltipTarget.ofItem(stack), new TooltipLines(), null),
            null);
        // The canvas is drawn one pixel per GUI unit, so the tooltip keeps the GUI scale instead of its own.
        context.setScaleFactor(
            TooltipUtils.getScaledResolution()
                .getScaleFactor());
        final Dimension size = context.isEmpty() ? null : context.getTooltipSize();
        return size == null || size.width <= 0 || size.height <= 0 ? null : new ChromaticTooltipBox(context, size);
    }

    @Override
    public int getWidth() {
        return size.width;
    }

    @Override
    public int getHeight() {
        return size.height;
    }

    @Override
    public String getKey() {
        return "chromatic#" + id;
    }

    @Override
    public void draw(int x, int y) {
        GL11.glPushAttrib(
            GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_LIGHTING_BIT | GL11.GL_DEPTH_BUFFER_BIT);
        try {
            context.drawAt(x, y);
        } finally {
            GL11.glPopAttrib();
        }
    }
}
