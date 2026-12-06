package dev.middlekeyping.client;

import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PingTargetingTest {
    // Targets are one-block-wide boxes intersected by the ray from this eye position.
    private static final Vec3d EYE = new Vec3d(20, 72.5, -12.5);
    private static final Vec3d EAST = new Vec3d(1, 0, 0);

    @Test
    void distantWallOccludesAnEntityBehindIt() {
        HitResult hit = trace(84, 100);
        assertEquals(HitResult.Type.BLOCK, hit.getType());
        assertEquals(84, EYE.distanceTo(hit.getPos()), 1e-6);
    }

    @Test
    void distantEntityInFrontOfTheWallWins() {
        HitResult hit = trace(100, 84);
        assertEquals(HitResult.Type.ENTITY, hit.getType());
        assertEquals(84, EYE.distanceTo(hit.getPos()), 1e-6);
    }

    @Test
    void emptyRayDoesNotMarkItsEndpoint() {
        HitResult hit = trace(130, 129);
        assertEquals(HitResult.Type.MISS, hit.getType());
        assertEquals(128, EYE.distanceTo(hit.getPos()), 1e-6);
    }

    @Test
    void droppedItemsAreValidPingTargetsEvenWhenTheyCannotBeHit() {
        assertTrue(PingTargeting.isPingTarget(false, false, true));
    }

    @Test
    void spectatorsRemainExcludedFromPingTargets() {
        assertFalse(PingTargeting.isPingTarget(true, true, true));
    }

    private static HitResult trace(double wallDistance, double entityDistance) {
        return PingTargeting.trace(EYE, EAST,
                end -> boxAt(wallDistance).raycast(EYE, end)
                        .map(pos -> new BlockHitResult(pos, Direction.WEST, BlockPos.ofFloored(pos), false))
                        .orElseGet(() -> BlockHitResult.createMissed(end, Direction.EAST, BlockPos.ofFloored(end))),
                end -> boxAt(entityDistance).raycast(EYE, end).map(pos -> new EntityHitResult(null, pos)).orElse(null));
    }

    private static Box boxAt(double distance) {
        Vec3d min = EYE.add(distance, -0.5, -0.5);
        return new Box(min, min.add(1, 1, 1));
    }
}
