package com.powertoolclassic.sign;

public class TileHoloSignPlain extends TileHoloSignLines {

    @Override
    public SignType getType() {
        return SignType.PLAIN;
    }

    @Override
    protected int maxLineLength() {
        return HoloSigns.maxLineLength;
    }
}
