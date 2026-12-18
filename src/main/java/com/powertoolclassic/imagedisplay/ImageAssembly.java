package com.powertoolclassic.imagedisplay;

import java.util.Arrays;

// Chunks must arrive in order; a gap or an overflow ruins the transfer instead of leaving holes in the picture.
// The buffer grows as chunks arrive, so an offer alone does not reserve its full size.
public class ImageAssembly {

    private static final int FIRST_CAPACITY = 64 * 1024;

    public final int total;
    private byte[] data = new byte[0];
    public int received;
    public boolean broken;

    public ImageAssembly(int total) {
        this.total = total;
    }

    public boolean accept(int offset, byte[] chunk) {
        if (broken || offset != received || chunk.length == 0 || chunk.length > total - received) {
            broken = true;
            data = new byte[0];
            return false;
        }
        if (received + chunk.length > data.length) {
            data = Arrays
                .copyOf(data, (int) Math.min(total, Math.max(FIRST_CAPACITY, (long) data.length * 2 + chunk.length)));
        }
        System.arraycopy(chunk, 0, data, offset, chunk.length);
        received += chunk.length;
        return true;
    }

    public boolean complete() {
        return !broken && received == total;
    }

    public byte[] data() {
        return data.length == received ? data : Arrays.copyOf(data, received);
    }
}
