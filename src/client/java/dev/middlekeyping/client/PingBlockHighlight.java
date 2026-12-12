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
import net.minecraft.registry.RegistryKey;
import net.minecraft.world.World;

final class PingBlockHighlight {
    private static final long DISPLAY_DURATION_NANOS = 1_000_000_000L;

    private static BlockPos blockPosition;
    private static RegistryKey<World> dimension;
    private static long expiresAt;

    private PingBlockHighlight() {
    }

    static void show(RegistryKey<World> targetDimension, BlockPos targetPosition) {
        dimension = targetDimension;
        blockPosition = targetPosition.toImmutable();
        expiresAt = System.nanoTime() + DISPLAY_DURATION_NANOS;
    }

    static boolean shouldRenderVanillaOutline(WorldRenderContext context, HitResult hitResult) {
        if (!isActive(context) || !(hitResult instanceof BlockHitResult blockHit)) {
            return true;
        }
        return !blockPosition.equals(blockHit.getBlockPos());
    }

    static void render(WorldRenderContext context) {
        if (!isActive(context)) {
            return;
        }

        MinecraftClient client = MinecraftClient.getInstance();
        if (client.world == null || client.player == null || context.consumers() == null) {
            return;
        }

        var state = client.world.getBlockState(blockPosition);
        if (state.isAir()) {
            clear();
            return;
        }

        Entity cameraEntity = client.getCameraEntity();
        if (cameraEntity == null) {
            return;
        }

        Vec3d cameraPosition = context.camera().getPos();
        var shape = state.getOutlineShape(client.world, blockPosition, ShapeContext.of(cameraEntity));
        WorldRenderer.drawShapeOutline(
                context.matrixStack(),
                context.consumers().getBuffer(RenderLayer.getLines()),
                shape,
                blockPosition.getX() - cameraPosition.x,
                blockPosition.getY() - cameraPosition.y,
                blockPosition.getZ() - cameraPosition.z,
                1.0F,
                0.8F,
                0.1F,
                1.0F,
                true
        );
    }

    static void clear() {
        blockPosition = null;
        dimension = null;
        expiresAt = 0L;
    }

    private static boolean isActive(WorldRenderContext context) {
        if (blockPosition == null || !MiddleKeyPingClient.arePingsVisible()) {
            clear();
            return false;
        }
        if (System.nanoTime() >= expiresAt) {
            clear();
            return false;
        }

        MinecraftClient client = MinecraftClient.getInstance();
        if (client.world == null || !client.world.getRegistryKey().equals(dimension)
                || context.world() != client.world) {
            clear();
            return false;
        }
        return true;
    }
}
