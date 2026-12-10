package com.powertoolclassic;

import com.powertoolclassic.client.config.ConfigGuiFactory;
import com.powertoolclassic.client.glass.ExamineGlassClient;
import com.powertoolclassic.client.itemdisplay.ItemDisplaysClient;
import com.powertoolclassic.client.panel.ClientMods;
import com.powertoolclassic.client.permission.ClientEditPermission;
import com.powertoolclassic.client.recipe.RecipeDisplaysClient;
import com.powertoolclassic.client.sign.HoloSignsClient;
import com.powertoolclassic.client.status.MachineStatusClient;
import com.powertoolclassic.itemdisplay.TileItemDisplay;
import com.powertoolclassic.permission.EditPermission;
import com.powertoolclassic.recipe.TileRecipeDisplay;
import com.powertoolclassic.sign.TileHoloSignCommon;
import com.powertoolclassic.sign.TileHoloSignJson;
import com.powertoolclassic.sign.TileHoloSignLink;
import com.powertoolclassic.status.TileMachineStatus;

public class ClientProxy extends CommonProxy {

    @Override
    public void init() {
        super.init();
        ClientMods.init();
        ConfigGuiFactory.register();
        ClientMods.registerChangingBounds(
            TileRecipeDisplay.class,
            TileHoloSignCommon.class,
            TileHoloSignLink.class,
            TileHoloSignJson.class,
            TileMachineStatus.class,
            TileItemDisplay.class);
        RecipeDisplaysClient.init();
        HoloSignsClient.init();
        MachineStatusClient.init();
        ExamineGlassClient.init();
        ItemDisplaysClient.init();
        EditPermission.rightsHandler = message -> ClientEditPermission
            .update(message.team, message.operator, message.placerCanEdit);
    }
}
