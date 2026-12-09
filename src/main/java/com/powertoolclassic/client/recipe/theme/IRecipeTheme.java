package com.powertoolclassic.client.recipe.theme;

/**
 * Look of the frame around a recipe on a recipe display. All sizes are GUI pixels of the recipe page.
 */
public interface IRecipeTheme {

    /** Gap between the frame edge and the recipe page or the fallback card content. */
    int getPadding();

    /** Pixels the frame texture reaches past the frame edge, such as a transparent shadow ring. */
    int getBleed();

    /** Height of the title bar above the recipe page; 0 for no title bar. */
    int getTitleHeight();

    /**
     * Draws the frame whose visible edge is (left, top) to (right, bottom) on an offscreen canvas; it may draw up to
     * getBleed() pixels outside. GL color is white on entry.
     */
    void drawFrame(int left, int top, int right, int bottom);

    /** Draws the title bar spanning (0, -getTitleHeight()) to (width, 0) with the recipe name in it. */
    void drawTitle(String title, int width);

    /** Color of plain text drawn on the frame, as 0xRRGGBB. */
    int getTextColor();
}
