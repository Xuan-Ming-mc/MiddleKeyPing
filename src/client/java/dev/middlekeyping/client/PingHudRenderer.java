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
    private static final int ITEM_TILE_HALF = 10;
    private static final int ITEM_GAP = 2;
    private static final int ARROW_RADIUS = 9;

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
            drawMarker(context, client, textRenderer, marker, anchor);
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
        ItemStack stack = marker.type() == PingMarker.Type.ITEM ? marker.itemStack() : null;
        drawMarker(context, textRenderer, marker, projection, width, height,
                client.player.getEyePos().distanceTo(target),
                stack == null || stack.isEmpty() ? null : (x, y) -> context.drawItem(stack, x, y));
    }

    @FunctionalInterface
    interface ItemIcon {
        void draw(int x, int y);
    }

    static void drawMarker(
            DrawContext context,
            TextRenderer textRenderer,
            PingMarker marker,
            PingProjection.ScreenPoint projection,
            int width,
            int height,
            double distance,
            ItemIcon icon
    ) {
        boolean entity = marker.type() == PingMarker.Type.ENTITY;
        boolean blockHighlight = marker.type() == PingMarker.Type.BLOCK_HIGHLIGHT;
        String label = marker.senderName() + ' ' + Math.round(distance) + 'm';
        int labelHalfWidth = textRenderer.getWidth(label) / 2 + 4;
        int centerX = Math.round(projection.x());
        int centerY = Math.round(projection.y());
        int color = 0xFF000000 | PingColor.rgb(marker.senderId());

        if (!projection.onScreen()) {
            drawEdgeArrow(context, centerX, centerY, width, height, color);
        }

        int labelCenterX = centerX;
        int labelY;
        if (icon != null) {
            float dx = centerX - width * 0.5F;
            float dy = centerY - height * 0.5F;
            if (!projection.onScreen()) {
                // Separate the square tile from the rotated arrow on at least one axis, even diagonally.
                float inset = (ITEM_TILE_HALF + ITEM_GAP + ARROW_RADIUS) / Math.max(Math.abs(dx), Math.abs(dy));
                centerX -= Math.round(dx * inset);
                centerY -= Math.round(dy * inset);
            }
            context.fill(centerX - ITEM_TILE_HALF, centerY - ITEM_TILE_HALF,
                    centerX + ITEM_TILE_HALF, centerY + ITEM_TILE_HALF, LABEL_BACKGROUND);
            icon.draw(centerX - 8, centerY - 8);

            int sideOffset = ITEM_TILE_HALF + ITEM_GAP + labelHalfWidth;
            int sideX = centerX + (dx < 0 ? sideOffset : -sideOffset);
            if (!projection.onScreen() && Math.abs(dx) >= Math.abs(dy)
                    && sideX >= labelHalfWidth && sideX <= width - labelHalfWidth) {
                labelCenterX = sideX;
                labelY = centerY - textRenderer.fontHeight / 2;
            } else {
                int captionOffset = ITEM_TILE_HALF + ITEM_GAP + 2;
                labelCenterX = centerX;
                labelY = centerY - captionOffset - textRenderer.fontHeight;
                if (labelY < 2 || (!projection.onScreen() && dy < 0)) {
                    labelY = centerY + captionOffset;
                }
            }
        } else {
            if (projection.onScreen() && !entity && !blockHighlight) {
                context.fill(centerX - 4, centerY - 4, centerX + 4, centerY + 4, 0xEE151515);
                context.fill(centerX - 3, centerY - 3, centerX + 3, centerY + 3, color);
            }
            labelY = entity && projection.onScreen() ? centerY - textRenderer.fontHeight : centerY + 9;
            if (labelY + textRenderer.fontHeight + 2 > height) labelY = centerY - textRenderer.fontHeight - 8;
        }
        labelCenterX = Math.max(labelHalfWidth, Math.min(width - labelHalfWidth, labelCenterX));
        labelY = Math.max(2, Math.min(height - textRenderer.fontHeight - 2, labelY));

        context.fill(
                labelCenterX - labelHalfWidth,
                labelY - 2,
                labelCenterX + labelHalfWidth,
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
