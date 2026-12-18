package com.powertoolclassic.imagedisplay;

public class ImageParts {

    public static final int FULL = 0, THUMBNAIL = 1;

    private ImageParts() {}

    public static boolean isValid(int part) {
        return part == FULL || part == THUMBNAIL;
    }
}
