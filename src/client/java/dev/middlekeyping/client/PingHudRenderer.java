package dev.middlekeyping.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.Camera;
import net.minecraft.entity.Entity;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.util.math.Vec3d;

public final class PingHudRenderer {
    private static final int LABEL_BACKGROUND = 0xAA101010;

    private PingHudRenderer() {
    }

    public static void render(DrawContext context, float tickDelta) {
        if (!MiddleKeyPingClient.arePingsVisible()) {
            return;
        }
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.world == null || client.player == null) {
            return;
        }

        TextRenderer textRenderer = client.textRenderer;
        for (PingMarker marker : PingManager.markers()) {
            if (!marker.dimension().equals(client.world.getRegistryKey().getValue())) {
                continue;
            }

            Vec3d anchor = marker.blockPosition();
            if (marker.type() == PingMarker.Type.ENTITY) {
                if (!marker.equals(PingManager.entityMarker(marker.dimension(), marker.entityId()))) {
                    continue;
                }
                Entity entity = PingManager.findEntity(client.world, marker.entityId());
                if (entity == null) {
                    continue;
                }
                anchor = entity.getLerpedPos(tickDelta).add(0.0, entity.getHeight() + 0.3, 0.0);
            } else if (marker.type() == PingMarker.Type.ITEM) {
                anchor = marker.blockPosition().add(0.0, 0.85, 0.0);
            }
            ItemStack itemStack = marker.type() == PingMarker.Type.ITEM ? marker.itemStack() : null;
            drawMarker(context, client, textRenderer, marker, anchor, itemStack);
        }
    }

    public static boolean isMarkerAtCrosshair(MinecraftClient client, PingMarker marker) {
        if (client.world == null || client.player == null
                || marker.type() != PingMarker.Type.BLOCK
                || !marker.dimension().equals(client.world.getRegistryKey().getValue())) {
            return false;
        }

        Vec3d target = marker.blockPosition();
        PingProjection.ScreenPoint projection = PingProjection.project(
                client.gameRenderer.getCamera().getPos(),
                client.gameRenderer.getCamera().getRotation(),
                target,
                client.getWindow().getScaledWidth(),
                client.getWindow().getScaledHeight(),
                client.options.getFov().getValue().floatValue()
        );
        if (!projection.onScreen()) {
            return false;
        }
        return Math.abs(projection.x() - client.getWindow().getScaledWidth() * 0.5F) <= 5.0F
                && Math.abs(projection.y() - client.getWindow().getScaledHeight() * 0.5F) <= 5.0F;
    }

    private static void drawMarker(
            DrawContext context,
            MinecraftClient client,
            TextRenderer textRenderer,
            PingMarker marker,
            Vec3d target,
            ItemStack itemStack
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
        drawMarker(context, textRenderer, marker, projection, width, height,
                client.player.getEyePos().distanceTo(target), itemStack);
    }

    static void drawMarker(
            DrawContext context,
            TextRenderer textRenderer,
            PingMarker marker,
            PingProjection.ScreenPoint projection,
            int width,
            int height,
            double distance
    ) {
        drawMarker(context, textRenderer, marker, projection, width, height, distance, null);
    }

    static void drawMarker(
            DrawContext context,
            TextRenderer textRenderer,
            PingMarker marker,
            PingProjection.ScreenPoint projection,
            int width,
            int height,
            double distance,
            ItemStack itemStack
    ) {
        boolean entity = marker.type() == PingMarker.Type.ENTITY;
        boolean blockHighlight = marker.type() == PingMarker.Type.BLOCK_HIGHLIGHT;
        boolean item = marker.type() == PingMarker.Type.ITEM;
        String label = marker.senderName() + ' ' + Math.round(distance) + 'm';
        int labelWidth = textRenderer.getWidth(label);
        int centerX = Math.round(projection.x());
        int centerY = Math.round(projection.y());
        int labelCenterX = Math.max(labelWidth / 2 + 4, Math.min(width - labelWidth / 2 - 4, centerX));
        int color = 0xFF000000 | PingColor.rgb(marker.senderId());

        if (projection.onScreen()) {
            if (item && itemStack != null && !itemStack.isEmpty()) {
                context.drawItem(itemStack, centerX - 8, centerY - 8);
            } else if (!entity && !blockHighlight) {
                context.fill(centerX - 4, centerY - 4, centerX + 4, centerY + 4, 0xEE151515);
                context.fill(centerX - 3, centerY - 3, centerX + 3, centerY + 3, color);
            }
        } else {
            // All marker types share an edge arrow and label outside the view.
            drawEdgeArrow(context, centerX, centerY, width, height, color);
            if (item && itemStack != null && !itemStack.isEmpty()) {
                context.drawItem(itemStack, centerX - 8, centerY - 8);
            }
        }

        int labelY = (entity || item) && projection.onScreen()
                ? centerY - textRenderer.fontHeight - (item ? 10 : 0)
                : centerY + 9;
        if (labelY + textRenderer.fontHeight + 2 > height) labelY = centerY - textRenderer.fontHeight - 8;
        labelY = Math.max(2, Math.min(height - textRenderer.fontHeight - 2, labelY));

        context.fill(
                labelCenterX - labelWidth / 2 - 4,
                labelY - 2,
                labelCenterX + labelWidth / 2 + 4,
                labelY + textRenderer.fontHeight + 2,
                LABEL_BACKGROUND
        );
        context.drawCenteredTextWithShadow(textRenderer, label, labelCenterX, labelY, color);
    }

    private static void drawEdgeArrow(DrawContext context, int x, int y, int width, int height, int color) {
        float angle = (float) Math.atan2(y - height * 0.5F, x - width * 0.5F);
        var matrices = context.getMatrices();
        matrices.push();
        matrices.translate(x, y, 0);
        matrices.multiply(RotationAxis.POSITIVE_Z.rotation(angle));
        // A right-pointing triangle, rotated to the bearing. Dark backing stays legible against bright skies.
        for (int column = -4; column <= 6; column++) {
            int halfHeight = (6 - column) / 2;
            context.fill(column, -halfHeight - 1, column + 1, halfHeight + 2, 0xEE151515);
            if (column > -4 && column < 6) {
                context.fill(column, -halfHeight, column + 1, halfHeight + 1, color);
            }
        }
        matrices.pop();
    }
}
