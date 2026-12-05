package dev.middlekeyping.client;

import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Locale;
import java.util.UUID;
import java.util.regex.Pattern;

public final class PingProtocol {
    private static final String V1_PREFIX = "MKP1|";
    private static final String V2_PREFIX = "MKP2|";

    private PingProtocol() {
    }

    public static String block(Identifier dimension, Vec3d position) {
        return V1_PREFIX + "B|" + dimension + "|" + formatPosition(position);
    }

    public static String block(Identifier dimension, Vec3d position, UUID senderId, String senderName) {
        return envelope(PingMarker.Type.BLOCK, dimension, senderId, senderName) + formatPosition(position);
    }

    public static String entity(Identifier dimension, UUID entityId) {
        return V1_PREFIX + "E|" + dimension + "|" + entityId;
    }

    public static String entity(Identifier dimension, UUID entityId, UUID senderId, String senderName) {
        return envelope(PingMarker.Type.ENTITY, dimension, senderId, senderName) + entityId;
    }

    private static String envelope(PingMarker.Type type, Identifier dimension, UUID senderId, String senderName) {
        String encodedName = Base64.getUrlEncoder().withoutPadding()
                .encodeToString(senderName.getBytes(StandardCharsets.UTF_8));
        return V2_PREFIX
                + (type == PingMarker.Type.BLOCK ? "B" : "E") + "|"
                + senderId + "|"
                + encodedName + "|"
                + dimension + "|";
    }

    private static String formatPosition(Vec3d position) {
        return String.format(
                Locale.ROOT,
                "%.3f,%.3f,%.3f",
                position.x,
                position.y,
                position.z
        );
    }

    public static ParsedPing parse(String message) {
        String payload = extractPayload(message);
        if (payload == null) {
            return null;
        }

        String[] parts = payload.split(Pattern.quote("|"), -1);
        if (parts.length == 6 && parts[0].equals("MKP2")) {
            return parseV2(parts);
        }

        if (parts.length == 4 && parts[0].equals("MKP1")) {
            return parseV1(parts);
        }

        return null;
    }

    private static String extractPayload(String message) {
        if (message == null || message.isEmpty()) {
            return null;
        }

        int firstContent = 0;
        while (firstContent < message.length() && Character.isWhitespace(message.charAt(firstContent))) {
            firstContent++;
        }

        int start = -1;
        for (String prefix : new String[]{V2_PREFIX, V1_PREFIX}) {
            int index = message.indexOf(prefix, firstContent);
            while (index >= 0) {
                String wrapper = message.substring(firstContent, index).stripTrailing();
                if (wrapper.isEmpty() || isRecognizedWrapper(wrapper)) {
                    start = index;
                    break;
                }
                index = message.indexOf(prefix, index + 1);
            }
            if (start >= 0) {
                break;
            }
        }
        if (start < 0) {
            return null;
        }

        int end = start;
        while (end < message.length() && !Character.isWhitespace(message.charAt(end))) {
            end++;
        }
        int rawEnd = end;
        while (end > start && isTrailingPunctuation(message.charAt(end - 1))) {
            end--;
        }
        while (rawEnd < message.length() && Character.isWhitespace(message.charAt(rawEnd))) {
            rawEnd++;
        }
        if (rawEnd < message.length()) {
            return null;
        }
        return message.substring(start, end);
    }

    private static boolean isRecognizedWrapper(String wrapper) {
        return wrapper.matches("(?:\\[[^\\[\\]\\r\\n]{1,64}\\]\\s*)?(?:<[^<>\\r\\n]{1,64}>|[A-Za-z0-9_]{1,16}:|\\[[^\\[\\]\\r\\n]{1,64}\\])");
    }

    private static boolean isTrailingPunctuation(char character) {
        return ".,;:!?)]}".indexOf(character) >= 0;
    }

    private static ParsedPing parseV1(String[] parts) {
        Identifier dimension = Identifier.tryParse(parts[2]);
        if (dimension == null) {
            return null;
        }

        try {
            if (parts[1].equals("B")) {
                return parsedBlock(dimension, parts[3], null, null);
            }

            if (parts[1].equals("E")) {
                return new ParsedPing(dimension, PingMarker.Type.ENTITY, null, UUID.fromString(parts[3]), null, null);
            }
        } catch (IllegalArgumentException ignored) {
            return null;
        }

        return null;
    }

    private static ParsedPing parseV2(String[] parts) {
        try {
            PingMarker.Type type = switch (parts[1]) {
                case "B" -> PingMarker.Type.BLOCK;
                case "E" -> PingMarker.Type.ENTITY;
                default -> null;
            };
            if (type == null) {
                return null;
            }

            UUID senderId = UUID.fromString(parts[2]);
            String senderName = new String(Base64.getUrlDecoder().decode(parts[3]), StandardCharsets.UTF_8);
            if (senderName.isBlank() || senderName.length() > 64
                    || senderName.chars().anyMatch(Character::isISOControl)) {
                return null;
            }

            Identifier dimension = Identifier.tryParse(parts[4]);
            if (dimension == null) {
                return null;
            }

            if (type == PingMarker.Type.BLOCK) {
                return parsedBlock(dimension, parts[5], senderId, senderName);
            }
            return new ParsedPing(dimension, type, null, UUID.fromString(parts[5]), senderId, senderName);
        } catch (IllegalArgumentException ignored) {
            return null;
        }
    }

    private static ParsedPing parsedBlock(Identifier dimension, String coordinateText, UUID senderId, String senderName) {
        String[] coordinates = coordinateText.split(",", -1);
        if (coordinates.length != 3) {
            return null;
        }

        try {
            Vec3d position = new Vec3d(
                    Double.parseDouble(coordinates[0]),
                    Double.parseDouble(coordinates[1]),
                    Double.parseDouble(coordinates[2])
            );
            if (!Double.isFinite(position.x) || !Double.isFinite(position.y) || !Double.isFinite(position.z)) {
                return null;
            }
            return new ParsedPing(dimension, PingMarker.Type.BLOCK, position, null, senderId, senderName);
        } catch (IllegalArgumentException ignored) {
            return null;
        }
    }

    public record ParsedPing(
            Identifier dimension,
            PingMarker.Type type,
            Vec3d blockPosition,
            UUID entityId,
            UUID senderId,
            String senderName
    ) {
        public PingMarker toMarker(UUID senderId, String senderName) {
            UUID resolvedSenderId = senderId == null ? this.senderId : senderId;
            String resolvedSenderName = senderName == null ? this.senderName : senderName;
            if (resolvedSenderId == null || resolvedSenderName == null || resolvedSenderName.isBlank()) {
                return null;
            }
            return new PingMarker(resolvedSenderId, resolvedSenderName, dimension, type, blockPosition, entityId);
        }
    }
}
