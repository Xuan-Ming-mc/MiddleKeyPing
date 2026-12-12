package dev.middlekeyping.client;

import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.util.Identifier;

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

    public static PingMarker get(UUID senderId) {
        return MARKERS.get(senderId);
    }

    public static void remove(UUID senderId) {
        MARKERS.remove(senderId);
    }

    /** Resolve only a currently loaded entity; unloaded entity markers are removed separately. */
    public static Entity findEntity(ClientWorld world, UUID entityId) {
        for (Entity entity : world.getEntities()) {
            if (entity.getUuid().equals(entityId)) {
                return entity;
            }
        }
        return null;
    }

    /**
     * A client can receive pings for the same entity from multiple senders. Keep every sender's
     * marker, while selecting a stable representative for the entity's single outline and label.
     */
    public static PingMarker entityMarker(Identifier dimension, UUID entityId) {
        return MARKERS.values().stream()
                .filter(marker -> marker.type() == PingMarker.Type.ENTITY
                        && marker.entityId().equals(entityId)
                        && marker.dimension().equals(dimension))
                .min((a, b) -> a.senderId().compareTo(b.senderId()))
                .orElse(null);
    }

    /** A target that leaves the client world no longer has a valid entity ping. */
    public static void removeEntity(ClientWorld world, UUID entityId) {
        MARKERS.values().removeIf(marker -> marker.type() == PingMarker.Type.ENTITY
                && marker.entityId().equals(entityId)
                && marker.dimension().equals(world.getRegistryKey().getValue()));
    }

    public static Collection<PingMarker> markers() {
        return MARKERS.values();
    }

    public static void clear() {
        MARKERS.clear();
    }
}
