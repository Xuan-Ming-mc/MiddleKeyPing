package dev.middlekeyping.client;

import java.util.UUID;

public final class PingMessageRouter {
    private PingMessageRouter() {
    }

    public static Result receiveChat(String visibleMessage, String signedContent, UUID senderId, String senderName) {
        PingProtocol.ParsedPing ping = PingProtocol.parse(signedContent);
        if (ping == null) {
            ping = PingProtocol.parse(visibleMessage);
        }
        return resultFor(ping, senderId, senderName);
    }

    public static Result receiveGame(String message) {
        return resultFor(PingProtocol.parse(message), null, null);
    }

    private static Result resultFor(PingProtocol.ParsedPing ping, UUID senderId, String senderName) {
        if (ping == null) {
            return new Result(true, null);
        }
        return new Result(false, ping.toMarker(senderId, senderName));
    }

    public record Result(boolean allowDisplay, PingMarker marker) {
    }
}
