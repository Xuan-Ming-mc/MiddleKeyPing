package dev.middlekeyping.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.projectile.ProjectileUtil;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import org.jetbrains.annotations.Nullable;

import java.util.function.Function;

final class PingTargeting {
    private static final double RANGE = 128.0;

    private PingTargeting() {
    }

    static boolean isPingTarget(boolean spectator, boolean canHit, boolean droppedItem) {
        return !spectator && (canHit || droppedItem);
    }

    /** Returns a vanilla block/entity hit, MISS for empty space, or null outside a world. */
    @Nullable
    static HitResult pick(MinecraftClient client) {
        Entity camera = client.getCameraEntity();
        if (camera == null || client.world == null) {
            return null;
        }

        float tickDelta = client.getTickDelta();
        Vec3d eye = camera.getCameraPosVec(tickDelta);
        return trace(eye, camera.getRotationVec(tickDelta),
                end -> camera.getWorld().raycast(new RaycastContext(eye, end,
                        RaycastContext.ShapeType.OUTLINE, RaycastContext.FluidHandling.NONE, camera)),
                end -> ProjectileUtil.raycast(camera, eye, end, new Box(eye, end).expand(1.0),
                        entity -> isPingTarget(entity.isSpectator(), entity.canHit(),
                                entity instanceof ItemEntity), eye.squaredDistanceTo(end)));
    }

    static HitResult trace(Vec3d eye, Vec3d look, Function<Vec3d, BlockHitResult> blocks,
                           Function<Vec3d, EntityHitResult> entities) {
        Vec3d end = eye.add(look.normalize().multiply(RANGE));
        BlockHitResult block = blocks.apply(end);
        // Clip the entity query at the first block face; an entity behind it is occluded.
        EntityHitResult entity = entities.apply(block.getType() == HitResult.Type.BLOCK ? block.getPos() : end);
        return entity == null ? block : entity;
    }
}
