package com.holoboard;

import com.holoboard.client.glass.ExamineGlassClient;
import com.holoboard.client.recipe.RecipeDisplaysClient;
import com.holoboard.client.sign.HoloSignsClient;
import com.holoboard.client.status.MachineStatusClient;

public class ClientProxy extends CommonProxy {

    @Override
    public void init() {
        super.init();
        RecipeDisplaysClient.init();
        HoloSignsClient.init();
        MachineStatusClient.init();
        ExamineGlassClient.init();
    }
}
