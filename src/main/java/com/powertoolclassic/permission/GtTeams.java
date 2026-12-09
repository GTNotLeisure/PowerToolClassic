package com.powertoolclassic.permission;

import java.util.UUID;

import gregtech.common.misc.spaceprojects.SpaceProjectManager;

public class GtTeams {

    private GtTeams() {}

    // getLeader would create a team entry for every player it is asked about.
    public static UUID leaderOf(UUID player) {
        final UUID leader = SpaceProjectManager.spaceTeams.get(player);
        return leader != null ? leader : player;
    }
}
