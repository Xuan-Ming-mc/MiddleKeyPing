package dev.middlekeyping.client;

import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;

import java.util.Optional;
import java.util.UUID;

public record PingMarker(
        UUID senderId,
        String senderName,
        Identifier dimension,
        Type type,
        Vec3d blockPosition,
        UUID entityId
) {
    public enum Type {
        BLOCK,
        ENTITY
    }

    public Optional<Vec3d> resolvePosition(ClientWorld world) {
        if (type == Type.BLOCK) {
            return Optional.of(blockPosition);
        }

        if (entityId == null) {
            return Optional.empty();
        }

        for (var entity : world.getEntities()) {
            if (entity.getUuid().equals(entityId)) {
                return Optional.of(entity.getLerpedPos(1.0F).add(0.0, entity.getHeight() * 0.5, 0.0));
            }
        }
        return Optional.empty();
    }
}
