package dev.middlekeyping.client;

import java.util.UUID;

public final class PingMessageRouter {
    private PingMessageRouter() {
    }

    public static Result receiveChat(String visibleMessage, String signedContent, UUID senderId, String senderName) {
        PingProtocol.ParsedMessage message = PingProtocol.parseMessage(signedContent);
        if (message == null) {
            message = PingProtocol.parseMessage(visibleMessage);
        }
        return resultFor(message, senderId, senderName);
    }

    public static Result receiveGame(String message) {
        return resultFor(PingProtocol.parseMessage(message), null, null);
    }

    private static Result resultFor(
            PingProtocol.ParsedMessage message,
            UUID senderId,
            String senderName
    ) {
        if (message == null) {
            return new Result(true, null, null);
        }
        if (message.senderToRemove() != null) {
            UUID resolvedSenderId = senderId == null ? message.senderToRemove() : senderId;
            return new Result(false, null, resolvedSenderId);
        }
        return new Result(false, message.ping().toMarker(senderId, senderName), null);
    }

    public record Result(boolean allowDisplay, PingMarker marker, UUID senderToRemove) {
    }
}
