package com.powertoolclassic.imagedisplay;

import com.google.common.hash.Hashing;
import com.google.common.io.BaseEncoding;

import io.netty.buffer.ByteBuf;

public class ImageHash {

    public static final int BYTES = 32, HEX_LENGTH = BYTES * 2;
    private static final BaseEncoding HEX = BaseEncoding.base16()
        .lowerCase();

    private ImageHash() {}

    public static String of(byte[] data) {
        return Hashing.sha256()
            .hashBytes(data)
            .toString();
    }

    // The hash names a file in the client cache, so anything else could reach outside that folder.
    public static boolean isValid(String hash) {
        if (hash == null || hash.length() != HEX_LENGTH) return false;
        for (int i = 0; i < HEX_LENGTH; i++) {
            final char c = hash.charAt(i);
            if ((c < '0' || c > '9') && (c < 'a' || c > 'f')) return false;
        }
        return true;
    }

    public static String toHex(byte[] bytes) {
        return HEX.encode(bytes);
    }

    public static void write(ByteBuf buf, String hash) {
        buf.writeBytes(toBytes(hash));
    }

    public static String read(ByteBuf buf) {
        if (buf.readableBytes() < BYTES) return null;
        final byte[] bytes = new byte[BYTES];
        buf.readBytes(bytes);
        return toHex(bytes);
    }

    public static byte[] toBytes(String hash) {
        return HEX.decode(hash);
    }
}
