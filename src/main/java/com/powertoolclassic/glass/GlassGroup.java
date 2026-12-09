package com.powertoolclassic.glass;

public enum GlassGroup {

    POWERTOOL_CLASSIC("powertoolclassic"),
    INVISIBLE("invisible"),
    COMMAND_BLOCK("command_block"),
    SPAWNER("spawner");

    public final String id;

    GlassGroup(String id) {
        this.id = id;
    }

    public String langKey() {
        return "powertoolclassic.glass.group." + id;
    }

    public static GlassGroup byId(String id) {
        for (GlassGroup group : values()) {
            if (group.id.equals(id)) return group;
        }
        return null;
    }
}
