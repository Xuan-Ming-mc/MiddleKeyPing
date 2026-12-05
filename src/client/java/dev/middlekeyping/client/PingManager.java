package dev.middlekeyping.client;

import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class PingManager {
    private static final Map<UUID, PingMarker> MARKERS = new HashMap<>();

    private PingManager() {
    }

    public static void put(PingMarker marker) {
        MARKERS.put(marker.senderId(), marker);
    }

    public static void remove(UUID senderId) {
        MARKERS.remove(senderId);
    }

    public static Collection<PingMarker> markers() {
        return MARKERS.values();
    }

    public static void clear() {
        MARKERS.clear();
    }
}
