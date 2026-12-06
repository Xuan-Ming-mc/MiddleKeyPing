package dev.middlekeyping.client;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PingVisibilityTest {
    @Test
    void toggleHidesAndRestoresMarkersWithoutChangingTheStoredMarkerState() {
        PingVisibility visibility = new PingVisibility();

        assertTrue(visibility.isVisible());
        assertFalse(visibility.toggle());
        assertFalse(visibility.isVisible());
        assertTrue(visibility.toggle());
        assertTrue(visibility.isVisible());
    }
}
