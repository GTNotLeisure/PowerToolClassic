package com.powertoolclassic.client.mui;

import net.minecraft.client.gui.GuiScreen;

import com.cleanroommc.modularui.api.IMuiScreen;
import com.cleanroommc.modularui.factory.ClientGUI;
import com.cleanroommc.modularui.screen.ModularContainer;
import com.cleanroommc.modularui.screen.ModularPanel;
import com.cleanroommc.modularui.screen.ModularScreen;
import com.cleanroommc.modularui.screen.RecipeViewerSettingsImpl;
import com.cleanroommc.modularui.screen.UISettings;
import com.powertoolclassic.PowerToolClassic;
import com.powertoolclassic.client.panel.ClientMods;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

@SideOnly(Side.CLIENT)
public class EditorScreen extends ModularScreen {

    public interface Listener {

        /** Called once per client tick while the screen is open. */
        void update();

        /** Called when the screen opens, and again when it comes back from a screen opened on top of it. */
        void opened();

        /** Called when the screen closes or another screen replaces it. */
        void closed();
    }

    private final Listener listener;

    public EditorScreen(ModularPanel panel, Listener listener) {
        super(PowerToolClassic.MODID, panel);
        this.listener = listener;
    }

    public static void open(ModularPanel panel, Listener listener) {
        ClientGUI.open(new EditorScreen(panel, listener));
    }

    public static void openWithRecipeViewer(ModularPanel panel, Listener listener) {
        if (!ClientMods.neiLoaded) {
            open(panel, listener);
            return;
        }
        final RecipeViewerSettingsImpl recipeViewer = new RecipeViewerSettingsImpl();
        recipeViewer.enable();
        final UISettings settings = new UISettings(recipeViewer);
        settings.customContainer(ModularContainer::new);
        ClientGUI.open(new EditorScreen(panel, listener), settings);
    }

    public static Listener listenerOf(GuiScreen screen) {
        if (screen instanceof IMuiScreen muiScreen && muiScreen.getScreen() instanceof EditorScreen editor) {
            return editor.listener;
        }
        return null;
    }

    @Override
    public void onUpdate() {
        super.onUpdate();
        listener.update();
    }

    @Override
    public void onOpen() {
        listener.opened();
    }

    @Override
    public void onClose() {
        // A field commits its typed value only when it loses focus.
        getContext().removeFocus();
        listener.closed();
    }
}
