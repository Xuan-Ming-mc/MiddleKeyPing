package dev.middlekeyping.client;

import java.util.UUID;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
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
    void itemMarkersDistinguishAReplacementItemInTheSameSlot() {
        UUID senderId = UUID.fromString("11111111-0000-0000-0000-000000000000");
        PingMarker first = itemPing(senderId, 2, "minecraft:diamond");
        PingMarker sameSlot = itemPing(senderId, 2, "minecraft:stone");
        PingMarker otherSlot = itemPing(senderId, 3, "minecraft:diamond");

        assertTrue(first.targetsSameObject(sameSlot));
        assertFalse(first.isSamePing(sameSlot));
        assertFalse(first.targetsSameObject(otherSlot));
        assertTrue(first.isSamePing(itemPing(senderId, 2, "minecraft:diamond")));
    }

    @Test
    void clickingTheMarkedItemAgainCancelsLocallyAndForOtherPlayers() {
        UUID sender = UUID.fromString("11111111-0000-0000-0000-000000000000");
        UUID teammate = UUID.fromString("22222222-0000-0000-0000-000000000000");
        PingMarker item = itemPing(sender, 2, "minecraft:diamond");
        PingMarker other = itemPing(teammate, 2, "minecraft:diamond");
        PingManager.put(other);

        String ping = PingManager.prepareLocalPing(item);
        assertSame(item, PingManager.get(sender));
        PingMarker smallerStack = new PingMarker(sender, "Alice", OVERWORLD, PingMarker.Type.ITEM,
                item.blockPosition(), null, item.itemId(), 1, item.slotIndex());
        String cancel = PingManager.prepareLocalPing(smallerStack);
        assertEquals(PingProtocol.cancel(sender), cancel);
        assertNull(PingManager.get(sender));
        assertSame(other, PingManager.get(teammate));

        PingMessageRouter.Result original = PingMessageRouter.receiveGame("<Alice> " + ping);
        PingMessageRouter.Result cancelled = PingMessageRouter.receiveChat(cancel, cancel, sender, "Alice");
        assertFalse(cancelled.allowDisplay());
        PingManager.applyReceived(original, sender);
        assertNull(PingManager.get(sender), "A late echo must not restore the cancelled item");

        PingManager.applyReceived(original, teammate);
        assertEquals(item, PingManager.get(sender));
        PingManager.applyReceived(cancelled, teammate);
        assertNull(PingManager.get(sender));
        assertSame(other, PingManager.get(teammate));
    }

    @Test
    void clickingAnotherItemSlotOrContainerReplacesThePreviousPing() {
        UUID sender = UUID.fromString("11111111-0000-0000-0000-000000000000");
        PingMarker stone = itemPing(sender, 2, "minecraft:stone");
        PingMarker nextSlot = itemPing(sender, 3, "minecraft:stone");
        PingMarker nextContainer = new PingMarker(sender, "Alice", OVERWORLD, PingMarker.Type.ITEM,
                nextSlot.blockPosition().add(1, 0, 0), null, nextSlot.itemId(), 3, 3);
        PingManager.prepareLocalPing(itemPing(sender, 2, "minecraft:diamond"));
        for (PingMarker replacement : new PingMarker[]{stone, nextSlot, nextContainer}) {
            String message = PingManager.prepareLocalPing(replacement);
            assertEquals(replacement, PingMessageRouter.receiveGame(message).marker());
            assertSame(replacement, PingManager.get(sender));
            assertEquals(1, PingManager.markers().size());
        }
    }

    @Test
    void switchingFromAnItemKeepsTheExistingWorldPingCancellationRules() {
        UUID sender = UUID.fromString("11111111-0000-0000-0000-000000000000");
        PingMarker item = itemPing(sender, 2, "minecraft:diamond");
        PingManager.prepareLocalPing(item);
        PingMarker block = blockPing(sender, PingMarker.Type.BLOCK, item.blockPosition());
        PingManager.prepareLocalPing(block);
        PingManager.prepareLocalPing(block);
        assertSame(block, PingManager.get(sender), "Ordinary pings require a crosshair hit to cancel");

        PingMarker highlight = blockPing(sender, PingMarker.Type.BLOCK_HIGHLIGHT, item.blockPosition());
        PingManager.prepareLocalPing(highlight);
        assertSame(highlight, PingManager.get(sender));
        assertEquals(PingProtocol.cancel(sender), PingManager.prepareLocalPing(highlight));
        assertNull(PingManager.get(sender));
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
