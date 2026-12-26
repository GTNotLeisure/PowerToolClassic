package com.powertoolclassic.client.panel;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import org.junit.jupiter.api.Test;

import com.powertoolclassic.recipe.TileRecipeDisplay;
import com.powertoolclassic.recipe.TileRecipeDisplay.RecipeSettings;

public class PanelEditorTest {

    private static class Editor extends PanelEditor<RecipeSettings> {

        private RecipeSettings sentBefore;

        private Editor(TileRecipeDisplay display) {
            super(display);
        }

        @Override
        protected void applyLocally() {
            tile.applySettings(settings);
        }

        @Override
        protected void send() {
            sentBefore = markSent();
        }

        private int scaleBefore(int scale) {
            settings.scale = scale;
            changed();
            closed();
            return sentBefore.scale;
        }
    }

    @Test
    public void sentBefore() {
        final TileRecipeDisplay display = new TileRecipeDisplay();
        display.settings.scale = 80;
        final Editor editor = new Editor(display);
        assertEquals(80, editor.scaleBefore(150), "the first change is told from what the display had");
        assertEquals(150, editor.scaleBefore(80), "the next one from the first, so it can be taken back");
        assertFalse(editor.unsent, "nothing is left to send");
    }
}
