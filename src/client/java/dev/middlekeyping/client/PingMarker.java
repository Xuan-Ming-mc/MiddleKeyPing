package dev.middlekeyping.client;

import net.minecraft.client.world.ClientWorld;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Identifier;
import net.minecraft.registry.Registries;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

import java.util.Optional;
import java.util.UUID;

public record PingMarker(
        UUID senderId,
        String senderName,
        Identifier dimension,
        Type type,
        Vec3d blockPosition,
        UUID entityId,
        Identifier itemId,
        int itemCount,
        int slotIndex
) {
    public PingMarker(
            UUID senderId,
            String senderName,
            Identifier dimension,
            Type type,
            Vec3d blockPosition,
            UUID entityId
    ) {
        this(senderId, senderName, dimension, type, blockPosition, entityId, null, 0, -1);
    }

    public enum Type {
        BLOCK,
        BLOCK_HIGHLIGHT,
        ENTITY,
        ITEM
    }

    public Optional<Vec3d> resolvePosition(ClientWorld world) {
        if (type != Type.ENTITY) {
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

    public boolean targetsSameObject(PingMarker other) {
        if (other == null || !dimension.equals(other.dimension)) {
            return false;
        }
        if (type == Type.ENTITY || other.type == Type.ENTITY) {
            return type == Type.ENTITY
                    && other.type == Type.ENTITY
                    && entityId.equals(other.entityId);
        }
        if (type == Type.ITEM || other.type == Type.ITEM) {
            return type == Type.ITEM
                    && other.type == Type.ITEM
                    && slotIndex == other.slotIndex
                    && BlockPos.ofFloored(blockPosition).equals(BlockPos.ofFloored(other.blockPosition));
        }
        return BlockPos.ofFloored(blockPosition).equals(BlockPos.ofFloored(other.blockPosition));
    }

    public boolean isSamePing(PingMarker other) {
        return other != null && type == other.type && targetsSameObject(other)
                && (type != Type.ITEM || itemId.equals(other.itemId));
    }

    public ItemStack itemStack() {
        if (type != Type.ITEM || itemId == null || itemCount <= 0) {
            return ItemStack.EMPTY;
        }
        return new ItemStack(Registries.ITEM.get(itemId), itemCount);
    }
}
