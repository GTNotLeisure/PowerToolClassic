package com.powertoolclassic.sign;

import java.util.function.Supplier;

public enum SignType {

    PLAIN("holographic_sign", "holographic_sign", TileHoloSignPlain::new),
    LINK("link_holographic_sign", "holographic_hyperlink", TileHoloSignLink::new),
    RAW_JSON("raw_json_holographic_sign", "holographic_json", TileHoloSignRawJson::new);

    public final String registryName;
    public final String textureName;
    private final Supplier<TileHoloSign> factory;

    SignType(String registryName, String textureName, Supplier<TileHoloSign> factory) {
        this.registryName = registryName;
        this.textureName = textureName;
        this.factory = factory;
    }

    public TileHoloSign createTile() {
        return factory.get();
    }
}
