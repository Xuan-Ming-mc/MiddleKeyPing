package dev.middlekeyping.client;

import java.util.UUID;
import net.minecraft.util.Identifier;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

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

    private static PingMarker entityPing(String senderId, String name) {
        return new PingMarker(UUID.fromString(senderId), name, OVERWORLD, PingMarker.Type.ENTITY, null, ENTITY);
    }
}
