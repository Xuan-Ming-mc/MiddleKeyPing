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
    private static final String V3_PREFIX = "MKP3|";
    private static final String V4_PREFIX = "MKP4|";

    private PingProtocol() {
    }

    static String encode(PingMarker marker) {
        return switch (marker.type()) {
            case ENTITY -> entity(marker.dimension(), marker.entityId(), marker.senderId(), marker.senderName());
            case ITEM -> item(marker.dimension(), marker.blockPosition(), marker.slotIndex(),
                    marker.itemId(), marker.itemCount(), marker.senderId(), marker.senderName());
            case BLOCK, BLOCK_HIGHLIGHT -> block(marker.dimension(), marker.blockPosition(),
                    marker.senderId(), marker.senderName(), marker.type() == PingMarker.Type.BLOCK_HIGHLIGHT);
        };
    }

    public static String block(Identifier dimension, Vec3d position) {
        return V1_PREFIX + "B|" + dimension + "|" + formatPosition(position);
    }

    public static String block(Identifier dimension, Vec3d position, UUID senderId, String senderName) {
        return block(dimension, position, senderId, senderName, false);
    }

    public static String block(
            Identifier dimension,
            Vec3d position,
            UUID senderId,
            String senderName,
            boolean highlight
    ) {
        return envelope(highlight ? "H" : "B", dimension, senderId, senderName) + formatPosition(position);
    }

    public static String entity(Identifier dimension, UUID entityId) {
        return V1_PREFIX + "E|" + dimension + "|" + entityId;
    }

    public static String entity(Identifier dimension, UUID entityId, UUID senderId, String senderName) {
        return envelope("E", dimension, senderId, senderName) + entityId;
    }

    public static String cancel(UUID senderId) {
        return V3_PREFIX + "C|" + senderId;
    }

    public static String item(
            Identifier dimension,
            Vec3d position,
            int slotIndex,
            Identifier itemId,
            int itemCount,
            UUID senderId,
            String senderName
    ) {
        String encodedName = Base64.getUrlEncoder().withoutPadding()
                .encodeToString(senderName.getBytes(StandardCharsets.UTF_8));
        return V4_PREFIX
                + "I|" + senderId + "|" + encodedName + "|" + dimension + "|"
                + formatPosition(position) + "|" + slotIndex + "|" + itemId + "|" + itemCount;
    }

    private static String envelope(String type, Identifier dimension, UUID senderId, String senderName) {
        String encodedName = Base64.getUrlEncoder().withoutPadding()
                .encodeToString(senderName.getBytes(StandardCharsets.UTF_8));
        return V3_PREFIX
                + type + "|"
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
        ParsedMessage parsedMessage = parseMessage(message);
        return parsedMessage == null ? null : parsedMessage.ping();
    }

    public static ParsedMessage parseMessage(String message) {
        String payload = extractPayload(message);
        if (payload == null) {
            return null;
        }

        String[] parts = payload.split(Pattern.quote("|"), -1);
        if (parts.length == 3 && parts[0].equals("MKP3") && parts[1].equals("C")) {
            try {
                return new ParsedMessage(null, UUID.fromString(parts[2]));
            } catch (IllegalArgumentException ignored) {
                return null;
            }
        }

        if (parts.length == 6 && parts[0].equals("MKP3")) {
            ParsedPing ping = parseV3(parts);
            return ping == null ? null : new ParsedMessage(ping, null);
        }

        if (parts.length == 9 && parts[0].equals("MKP4")) {
            ParsedPing ping = parseV4(parts);
            return ping == null ? null : new ParsedMessage(ping, null);
        }

        if (parts.length == 6 && parts[0].equals("MKP2")) {
            ParsedPing ping = parseV2(parts);
            return ping == null ? null : new ParsedMessage(ping, null);
        }

        if (parts.length == 4 && parts[0].equals("MKP1")) {
            ParsedPing ping = parseV1(parts);
            return ping == null ? null : new ParsedMessage(ping, null);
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
        for (String prefix : new String[]{V4_PREFIX, V3_PREFIX, V2_PREFIX, V1_PREFIX}) {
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

    private static ParsedPing parseV3(String[] parts) {
        try {
            PingMarker.Type type = switch (parts[1]) {
                case "B" -> PingMarker.Type.BLOCK;
                case "H" -> PingMarker.Type.BLOCK_HIGHLIGHT;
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

            if (type == PingMarker.Type.BLOCK || type == PingMarker.Type.BLOCK_HIGHLIGHT) {
                return parsedBlock(dimension, parts[5], senderId, senderName, type);
            }
            return new ParsedPing(dimension, type, null, UUID.fromString(parts[5]), senderId, senderName);
        } catch (IllegalArgumentException ignored) {
            return null;
        }
    }

    private static ParsedPing parseV4(String[] parts) {
        try {
            if (!parts[1].equals("I")) {
                return null;
            }

            UUID senderId = UUID.fromString(parts[2]);
            String senderName = new String(Base64.getUrlDecoder().decode(parts[3]), StandardCharsets.UTF_8);
            if (senderName.isBlank() || senderName.length() > 64
                    || senderName.chars().anyMatch(Character::isISOControl)) {
                return null;
            }

            Identifier dimension = Identifier.tryParse(parts[4]);
            Identifier itemId = Identifier.tryParse(parts[7]);
            if (dimension == null || itemId == null) {
                return null;
            }

            Vec3d position = parsePosition(parts[5]);
            if (position == null) {
                return null;
            }

            int slotIndex = Integer.parseInt(parts[6]);
            int itemCount = Integer.parseInt(parts[8]);
            if (slotIndex < 0 || slotIndex > 255 || itemCount < 1 || itemCount > 99) {
                return null;
            }

            return new ParsedPing(
                    dimension,
                    PingMarker.Type.ITEM,
                    position,
                    null,
                    senderId,
                    senderName,
                    itemId,
                    itemCount,
                    slotIndex
            );
        } catch (IllegalArgumentException ignored) {
            return null;
        }
    }

    private static Vec3d parsePosition(String coordinateText) {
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
            return Double.isFinite(position.x) && Double.isFinite(position.y) && Double.isFinite(position.z)
                    ? position
                    : null;
        } catch (IllegalArgumentException ignored) {
            return null;
        }
    }

    private static ParsedPing parsedBlock(
            Identifier dimension,
            String coordinateText,
            UUID senderId,
            String senderName
    ) {
        return parsedBlock(dimension, coordinateText, senderId, senderName, PingMarker.Type.BLOCK);
    }

    private static ParsedPing parsedBlock(
            Identifier dimension,
            String coordinateText,
            UUID senderId,
            String senderName,
            PingMarker.Type type
    ) {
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
            return new ParsedPing(dimension, type, position, null, senderId, senderName);
        } catch (IllegalArgumentException ignored) {
            return null;
        }
    }

    public record ParsedMessage(ParsedPing ping, UUID senderToRemove) {
    }

    public record ParsedPing(
            Identifier dimension,
            PingMarker.Type type,
            Vec3d blockPosition,
            UUID entityId,
            UUID senderId,
            String senderName,
            Identifier itemId,
            int itemCount,
            int slotIndex
    ) {
        public ParsedPing(
                Identifier dimension,
                PingMarker.Type type,
                Vec3d blockPosition,
                UUID entityId,
                UUID senderId,
                String senderName
        ) {
            this(dimension, type, blockPosition, entityId, senderId, senderName, null, 0, -1);
        }

        public PingMarker toMarker(UUID senderId, String senderName) {
            UUID resolvedSenderId = senderId == null ? this.senderId : senderId;
            String resolvedSenderName = senderName == null ? this.senderName : senderName;
            if (resolvedSenderId == null || resolvedSenderName == null || resolvedSenderName.isBlank()) {
                return null;
            }
            return new PingMarker(
                    resolvedSenderId,
                    resolvedSenderName,
                    dimension,
                    type,
                    blockPosition,
                    entityId,
                    itemId,
                    itemCount,
                    slotIndex
            );
        }
    }
}
