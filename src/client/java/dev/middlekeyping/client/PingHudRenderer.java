package dev.middlekeyping.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.render.Camera;
import net.minecraft.util.math.Vec3d;

import java.util.Optional;

public final class PingHudRenderer {
    private static final int MARKER_COLOR = 0xFFFFA21A;
    private static final int LABEL_BACKGROUND = 0xAA101010;
    private static final float EDGE_PADDING = 18.0F;

    private PingHudRenderer() {
    }

    public static void render(DrawContext context, float tickDelta) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.world == null || client.player == null) {
            return;
        }

        TextRenderer textRenderer = client.textRenderer;
        for (PingMarker marker : PingManager.markers()) {
            if (!marker.dimension().equals(client.world.getRegistryKey().getValue())) {
                continue;
            }

            Optional<Vec3d> maybePosition = marker.resolvePosition(client.world);
            if (maybePosition.isEmpty()) {
                continue;
            }

            drawMarker(context, client, textRenderer, marker, maybePosition.get());
        }
    }

    private static void drawMarker(
            DrawContext context,
            MinecraftClient client,
            TextRenderer textRenderer,
            PingMarker marker,
            Vec3d target
    ) {
        Camera camera = client.gameRenderer.getCamera();
        int width = client.getWindow().getScaledWidth();
        int height = client.getWindow().getScaledHeight();
        float fov = client.options.getFov().getValue().floatValue();
        PingProjection.ScreenPoint projection = PingProjection.project(
                camera.getPos(),
                camera.getRotation(),
                target,
                width,
                height,
                fov
        );
        float screenX = projection.x();
        float screenY = projection.y();
        boolean onScreen = projection.onScreen();

        ClientPlayerEntity player = client.player;
        double distance = player.getEyePos().distanceTo(target);
        String label = marker.senderName() + ' ' + Math.round(distance) + 'm';
        int labelWidth = textRenderer.getWidth(label);
        int centerX = Math.round(screenX);
        int centerY = Math.round(screenY);
        int labelCenterX = Math.max(labelWidth / 2 + 4, Math.min(width - labelWidth / 2 - 4, centerX));

        context.fill(centerX - 4, centerY - 4, centerX + 4, centerY + 4, MARKER_COLOR);
        if (!onScreen) {
            drawEdgeArrow(context, centerX, centerY, width, height);
        }

        int labelY = centerY + 8;
        if (!onScreen && screenY > height - EDGE_PADDING - 8) {
            labelY = centerY - textRenderer.fontHeight - 8;
        }
        labelY = Math.max(2, Math.min(height - textRenderer.fontHeight - 2, labelY));

        context.fill(
                labelCenterX - labelWidth / 2 - 4,
                labelY - 2,
                labelCenterX + labelWidth / 2 + 4,
                labelY + textRenderer.fontHeight + 2,
                LABEL_BACKGROUND
        );
        context.drawCenteredTextWithShadow(textRenderer, label, labelCenterX, labelY, 0xFFFFFFFF);
    }

    private static void drawEdgeArrow(DrawContext context, int x, int y, int width, int height) {
        int horizontalDirection = x <= EDGE_PADDING + 1 ? -1 : x >= width - EDGE_PADDING - 1 ? 1 : 0;
        int verticalDirection = y <= EDGE_PADDING + 1 ? -1 : y >= height - EDGE_PADDING - 1 ? 1 : 0;

        if (horizontalDirection != 0) {
            for (int row = -3; row <= 3; row++) {
                int rowWidth = 7 - Math.abs(row) * 2;
                int left = horizontalDirection < 0 ? x - 5 : x + 1;
                if (horizontalDirection < 0) {
                    left -= rowWidth - 1;
                }
                context.fill(left, y + row, left + rowWidth, y + row + 1, MARKER_COLOR);
            }
        } else if (verticalDirection != 0) {
            for (int column = -3; column <= 3; column++) {
                int columnHeight = 7 - Math.abs(column) * 2;
                int top = verticalDirection < 0 ? y - 5 : y + 1;
                if (verticalDirection < 0) {
                    top -= columnHeight - 1;
                }
                context.fill(x + column, top, x + column + 1, top + columnHeight, MARKER_COLOR);
            }
        }
    }
}
