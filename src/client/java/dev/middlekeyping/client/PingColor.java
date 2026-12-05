package dev.middlekeyping.client;

import java.awt.Color;
import java.util.UUID;

public final class PingColor {
    private PingColor() {
    }

    /** A bright, stable 24-bit RGB color shared by a sender's HUD marker and entity outline. */
    public static int rgb(UUID senderId) {
        long mixed = senderId.getMostSignificantBits()
                ^ Long.rotateLeft(senderId.getLeastSignificantBits(), 29);
        mixed = (mixed ^ (mixed >>> 30)) * 0xBF58476D1CE4E5B9L;
        mixed = (mixed ^ (mixed >>> 27)) * 0x94D049BB133111EBL;
        mixed ^= mixed >>> 31;
        float hue = (mixed >>> 40) / 16777216.0F;
        return Color.HSBtoRGB(hue, 0.62F, 1.0F) & 0xFFFFFF;
    }
}
