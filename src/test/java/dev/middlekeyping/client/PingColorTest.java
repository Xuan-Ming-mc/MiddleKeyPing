package dev.middlekeyping.client;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

class PingColorTest {
    @Test
    void hudAndOutlinesReceiveAStableRgbDerivedFromTheSenderUuid() {
        UUID first = UUID.fromString("00000000-0000-0000-0000-000000000001");
        UUID second = UUID.fromString("00000000-0000-0000-0000-000000000002");

        int firstColor = PingColor.rgb(first);
        assertEquals(0, firstColor >>> 24);
        assertEquals(firstColor, PingColor.rgb(first));
        assertNotEquals(firstColor, PingColor.rgb(second));
    }
}
