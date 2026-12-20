package dev.middlekeyping.client;

import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PingProtocolTest {
    @Test
    void parsesPingWhenUnsignedChatAddsPlayerPrefix() {
        PingProtocol.ParsedPing parsed = PingProtocol.parse(
                "<xuanming_bot> MKP1|B|minecraft:overworld|22984.381,291.462,-12954.000"
        );

        assertNotNull(parsed, "formatted chat must still be recognized and hidden");
        assertEquals(Identifier.of("minecraft", "overworld"), parsed.dimension());
        assertEquals(22984.381, parsed.blockPosition().x, 0.0001);
    }

    @Test
    void profilelessLegacySystemMessageIsHiddenEvenThoughItCannotIdentifyItsSender() {
        PingMessageRouter.Result result = PingMessageRouter.receiveGame(
                "<xuanming_bot> MKP1|E|minecraft:overworld|128c5f82-7bdc-35e7-9f6e-7eb76731e4ed"
        );

        assertFalse(result.allowDisplay());
        assertNull(result.marker());
    }

    @Test
    void systemRelayEnvelopeRetainsThePeerIdentity() {
        UUID senderId = UUID.fromString("128c5f82-7bdc-35e7-9f6e-7eb76731e4ed");
        String payload = PingProtocol.block(
                Identifier.of("minecraft", "overworld"),
                new Vec3d(12.5, 64.0, -3.25),
                senderId,
                "xuanming_bot"
        );

        PingMessageRouter.Result result = PingMessageRouter.receiveGame("<xuanming_bot> " + payload);

        assertFalse(result.allowDisplay());
        assertNotNull(result.marker());
        assertEquals(senderId, result.marker().senderId());
        assertEquals("xuanming_bot", result.marker().senderName());
        assertEquals(new Vec3d(12.5, 64.0, -3.25), result.marker().blockPosition());
    }

    @Test
    void profilelessFormattedChatCanUseTheEncodedPeerIdentity() {
        UUID senderId = UUID.fromString("128c5f82-7bdc-35e7-9f6e-7eb76731e4ed");
        String payload = PingProtocol.entity(
                Identifier.of("minecraft", "overworld"),
                UUID.fromString("92c5c42d-b7f4-4ea7-9001-2f01f521f202"),
                senderId,
                "xuanming_bot"
        );

        PingMessageRouter.Result result = PingMessageRouter.receiveChat(
                "<xuanming_bot> " + payload,
                "unrelated signed content",
                null,
                null
        );

        assertFalse(result.allowDisplay());
        assertNotNull(result.marker());
        assertEquals(senderId, result.marker().senderId());
        assertEquals("xuanming_bot", result.marker().senderName());
        assertEquals(PingMarker.Type.ENTITY, result.marker().type());
    }

    @Test
    void unsignedFormattedChatUsesTheActualChatSenderForLegacyPings() {
        UUID senderId = UUID.fromString("128c5f82-7bdc-35e7-9f6e-7eb76731e4ed");
        PingMessageRouter.Result result = PingMessageRouter.receiveChat(
                "<xuanming_bot> MKP1|E|minecraft:overworld|128c5f82-7bdc-35e7-9f6e-7eb76731e4ed",
                null,
                senderId,
                "xuanming_bot"
        );

        assertFalse(result.allowDisplay());
        assertNotNull(result.marker());
        assertEquals(senderId, result.marker().senderId());
        assertEquals("xuanming_bot", result.marker().senderName());
        assertEquals(PingMarker.Type.ENTITY, result.marker().type());
    }

    @Test
    void highlightedBlockPingKeepsTheEncodedSenderAndUsesHighlightType() {
        UUID senderId = UUID.fromString("128c5f82-7bdc-35e7-9f6e-7eb76731e4ed");
        String payload = PingProtocol.block(
                Identifier.of("minecraft", "overworld"),
                new Vec3d(12.5, 64.0, -3.25),
                senderId,
                "xuanming_bot",
                true
        );

        PingMessageRouter.Result result = PingMessageRouter.receiveGame("<xuanming_bot> " + payload);

        assertFalse(result.allowDisplay());
        assertNotNull(result.marker());
        assertEquals(PingMarker.Type.BLOCK_HIGHLIGHT, result.marker().type());
        assertEquals(senderId, result.marker().senderId());
    }

    @Test
    void itemPingCarriesTheContainerSlotAndItemIconIdentity() {
        UUID senderId = UUID.fromString("128c5f82-7bdc-35e7-9f6e-7eb76731e4ed");
        String payload = PingProtocol.item(
                Identifier.of("minecraft", "overworld"),
                new Vec3d(12.5, 64.0, -3.25),
                5,
                Identifier.of("minecraft", "diamond"),
                3,
                senderId,
                "xuanming_bot"
        );

        PingMessageRouter.Result result = PingMessageRouter.receiveGame("<xuanming_bot> " + payload);

        assertFalse(result.allowDisplay());
        assertNotNull(result.marker());
        assertEquals(PingMarker.Type.ITEM, result.marker().type());
        assertEquals(senderId, result.marker().senderId());
        assertEquals(Identifier.of("minecraft", "diamond"), result.marker().itemId());
        assertEquals(3, result.marker().itemCount());
        assertEquals(5, result.marker().slotIndex());
        assertEquals(new Vec3d(12.5, 64.0, -3.25), result.marker().blockPosition());
    }

    @Test
    void cancellationMessageIsHiddenAndUsesTheActualChatSender() {
        UUID encodedSenderId = UUID.fromString("128c5f82-7bdc-35e7-9f6e-7eb76731e4ed");
        UUID actualSenderId = UUID.fromString("aaaaaaaa-bbbb-cccc-dddd-eeeeeeeeeeee");

        PingMessageRouter.Result result = PingMessageRouter.receiveChat(
                PingProtocol.cancel(encodedSenderId),
                PingProtocol.cancel(encodedSenderId),
                actualSenderId,
                "xuanming_bot"
        );

        assertFalse(result.allowDisplay());
        assertNull(result.marker());
        assertEquals(actualSenderId, result.senderToRemove());
    }

    @Test
    void ordinaryMessageQuotingAnEnvelopeIsNotConsumedAsAStandalonePing() {
        UUID senderId = UUID.fromString("128c5f82-7bdc-35e7-9f6e-7eb76731e4ed");
        String payload = PingProtocol.block(
                Identifier.of("minecraft", "overworld"),
                new Vec3d(12.5, 64.0, -3.25),
                senderId,
                "xuanming_bot"
        );

        PingMessageRouter.Result result = PingMessageRouter.receiveChat(
                "For testing, try this code: " + payload,
                null,
                senderId,
                "xuanming_bot"
        );

        assertTrue(result.allowDisplay());
        assertNull(result.marker());
    }
}
