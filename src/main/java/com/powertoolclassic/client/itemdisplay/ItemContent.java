package com.powertoolclassic.client.itemdisplay;

import com.powertoolclassic.client.panel.ContentSurface;

public class ItemContent implements ContentSurface.Content {

    public interface TooltipBox {

        /** Box width in GUI pixels. */
        int getWidth();

        /** Box height in GUI pixels. */
        int getHeight();

        /** Two boxes with equal keys draw the same picture. */
        String getKey();

        /** Draws the box with its top-left corner at the given position, into the bound framebuffer. */
        void draw(int x, int y);
    }

    private final TooltipBox box;

    public ItemContent(TooltipBox box) {
        this.box = box;
    }

    @Override
    public int getWidth() {
        return box.getWidth();
    }

    @Override
    public int getHeight() {
        return box.getHeight();
    }

    @Override
    public String getKey() {
        return "tooltip|" + box.getKey();
    }

    @Override
    public String getTitle() {
        return "";
    }

    @Override
    public void draw() {
        box.draw(0, 0);
    }
}
