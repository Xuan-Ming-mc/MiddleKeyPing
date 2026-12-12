package dev.middlekeyping.client;

import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.block.ShapeContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.entity.Entity;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

final class PingBlockHighlight {
    private PingBlockHighlight() {
    }

    static boolean shouldRenderVanillaOutline(WorldRenderContext context, HitResult hitResult) {
        if (!(hitResult instanceof BlockHitResult blockHit) || context.world() == null
                || !MiddleKeyPingClient.arePingsVisible()) {
            return true;
        }

        for (PingMarker marker : PingManager.markers()) {
            if (marker.type() == PingMarker.Type.BLOCK_HIGHLIGHT
                    && marker.dimension().equals(context.world().getRegistryKey().getValue())
                    && BlockPos.ofFloored(marker.blockPosition()).equals(blockHit.getBlockPos())) {
                return false;
            }
        }
        return true;
    }

    static void render(WorldRenderContext context) {
        if (!MiddleKeyPingClient.arePingsVisible() || context.world() == null || context.consumers() == null) {
            return;
        }

        MinecraftClient client = MinecraftClient.getInstance();
        Entity cameraEntity = client.getCameraEntity();
        if (cameraEntity == null) {
            return;
        }

        Vec3d cameraPosition = context.camera().getPos();
        for (PingMarker marker : PingManager.markers()) {
            if (marker.type() != PingMarker.Type.BLOCK_HIGHLIGHT
                    || !marker.dimension().equals(context.world().getRegistryKey().getValue())) {
                continue;
            }

            BlockPos blockPosition = BlockPos.ofFloored(marker.blockPosition());
            var state = context.world().getBlockState(blockPosition);
            var shape = state.getOutlineShape(context.world(), blockPosition, ShapeContext.of(cameraEntity));
            int color = PingColor.rgb(marker.senderId());
            WorldRenderer.drawShapeOutline(
                    context.matrixStack(),
                    context.consumers().getBuffer(RenderLayer.getLines()),
                    shape,
                    blockPosition.getX() - cameraPosition.x,
                    blockPosition.getY() - cameraPosition.y,
                    blockPosition.getZ() - cameraPosition.z,
                    ((color >> 16) & 0xFF) / 255.0F,
                    ((color >> 8) & 0xFF) / 255.0F,
                    (color & 0xFF) / 255.0F,
                    1.0F,
                    true
            );
        }
    }
}
