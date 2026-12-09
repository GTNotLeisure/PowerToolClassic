package com.powertoolclassic;

import com.powertoolclassic.client.glass.ExamineGlassClient;
import com.powertoolclassic.client.permission.ClientEditPermission;
import com.powertoolclassic.client.recipe.RecipeDisplaysClient;
import com.powertoolclassic.client.sign.HoloSignsClient;
import com.powertoolclassic.client.status.MachineStatusClient;
import com.powertoolclassic.permission.EditPermission;

public class ClientProxy extends CommonProxy {

    @Override
    public void init() {
        super.init();
        RecipeDisplaysClient.init();
        HoloSignsClient.init();
        MachineStatusClient.init();
        ExamineGlassClient.init();
        EditPermission.rightsHandler = message -> ClientEditPermission
            .update(message.team, message.operator, message.placerCanEdit);
    }
}
