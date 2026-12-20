package dev.middlekeyping.client;

import java.util.UUID;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PingManagerTest {
    private static final Identifier OVERWORLD = Identifier.of("minecraft", "overworld");
    private static final UUID ENTITY = UUID.fromString("aaaaaaaa-0000-0000-0000-000000000000");

    @AfterEach
    void clearMarkers() {
        PingManager.clear();
    }

    @Test
    void choosesOneStableSenderWhenSeveralPlayersMarkTheSameEntity() {
        PingMarker second = entityPing("21111111-0000-0000-0000-000000000000", "Bee");
        PingMarker first = entityPing("11111111-0000-0000-0000-000000000000", "Alice");
        PingManager.put(second);
        PingManager.put(first);

        assertSame(first, PingManager.entityMarker(OVERWORLD, ENTITY));
        assertEquals("Alice", PingManager.entityMarker(OVERWORLD, ENTITY).senderName());
    }

    @Test
    void entityPingsInAnotherDimensionDoNotColorThisWorld() {
        PingManager.put(new PingMarker(
                UUID.fromString("11111111-0000-0000-0000-000000000000"), "Alice",
                Identifier.of("minecraft", "the_nether"), PingMarker.Type.ENTITY, null, ENTITY));

        org.junit.jupiter.api.Assertions.assertNull(PingManager.entityMarker(OVERWORLD, ENTITY));
    }

    @Test
    void blockMarkersOfDifferentTypesTargetTheSameBlockButRemainDistinctPings() {
        UUID senderId = UUID.fromString("11111111-0000-0000-0000-000000000000");
        PingMarker ordinary = blockPing(senderId, PingMarker.Type.BLOCK, new Vec3d(12.1, 64.0, -3.8));
        PingMarker highlighted = blockPing(
                senderId,
                PingMarker.Type.BLOCK_HIGHLIGHT,
                new Vec3d(12.9, 64.7, -3.1)
        );

        assertTrue(ordinary.targetsSameObject(highlighted));
        assertFalse(ordinary.isSamePing(highlighted));
        assertTrue(highlighted.isSamePing(blockPing(
                senderId,
                PingMarker.Type.BLOCK_HIGHLIGHT,
                new Vec3d(12.2, 64.2, -3.5)
        )));
    }

    @Test
    void itemMarkersTargetTheirContainerSlot() {
        UUID senderId = UUID.fromString("11111111-0000-0000-0000-000000000000");
        PingMarker first = itemPing(senderId, 2, "minecraft:diamond");
        PingMarker sameSlot = itemPing(senderId, 2, "minecraft:stone");
        PingMarker otherSlot = itemPing(senderId, 3, "minecraft:diamond");

        assertTrue(first.targetsSameObject(sameSlot));
        assertTrue(first.isSamePing(sameSlot));
        assertFalse(first.targetsSameObject(otherSlot));
    }

    private static PingMarker entityPing(String senderId, String name) {
        return new PingMarker(UUID.fromString(senderId), name, OVERWORLD, PingMarker.Type.ENTITY, null, ENTITY);
    }

    private static PingMarker blockPing(UUID senderId, PingMarker.Type type, Vec3d position) {
        return new PingMarker(senderId, "Alice", OVERWORLD, type, position, null);
    }

    private static PingMarker itemPing(UUID senderId, int slot, String itemId) {
        return new PingMarker(
                senderId,
                "Alice",
                OVERWORLD,
                PingMarker.Type.ITEM,
                new Vec3d(12.5, 64.0, -3.25),
                null,
                Identifier.of(itemId.split(":", 2)[0], itemId.split(":", 2)[1]),
                3,
                slot
        );
    }
}
