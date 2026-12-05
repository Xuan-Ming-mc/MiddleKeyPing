package dev.middlekeyping.client;

import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;

import java.util.Locale;
import java.util.UUID;
import java.util.regex.Pattern;

public final class PingProtocol {
    private static final String PREFIX = "MKP1|";

    private PingProtocol() {
    }

    public static String block(Identifier dimension, Vec3d position) {
        return PREFIX + "B|" + dimension + "|" + String.format(
                Locale.ROOT,
                "%.3f,%.3f,%.3f",
                position.x,
                position.y,
                position.z
        );
    }

    public static String entity(Identifier dimension, UUID entityId) {
        return PREFIX + "E|" + dimension + "|" + entityId;
    }

    public static ParsedPing parse(String message) {
        if (!message.startsWith(PREFIX)) {
            return null;
        }

        String[] parts = message.split(Pattern.quote("|"), -1);
        if (parts.length != 4 || !parts[0].equals("MKP1")) {
            return null;
        }

        Identifier dimension = Identifier.tryParse(parts[2]);
        if (dimension == null) {
            return null;
        }

        try {
            if (parts[1].equals("B")) {
                String[] coordinates = parts[3].split(",", -1);
                if (coordinates.length != 3) {
                    return null;
                }

                Vec3d position = new Vec3d(
                        Double.parseDouble(coordinates[0]),
                        Double.parseDouble(coordinates[1]),
                        Double.parseDouble(coordinates[2])
                );
                if (!Double.isFinite(position.x) || !Double.isFinite(position.y) || !Double.isFinite(position.z)) {
                    return null;
                }
                return new ParsedPing(dimension, PingMarker.Type.BLOCK, position, null);
            }

            if (parts[1].equals("E")) {
                return new ParsedPing(dimension, PingMarker.Type.ENTITY, null, UUID.fromString(parts[3]));
            }
        } catch (IllegalArgumentException ignored) {
            return null;
        }

        return null;
    }

    public record ParsedPing(Identifier dimension, PingMarker.Type type, Vec3d blockPosition, UUID entityId) {
        public PingMarker toMarker(UUID senderId, String senderName) {
            return new PingMarker(senderId, senderName, dimension, type, blockPosition, entityId);
        }
    }
}
