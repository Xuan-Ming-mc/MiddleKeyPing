package dev.middlekeyping.client;

import net.minecraft.util.math.Vec3d;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PingProjectionTest {
    @Test
    void rearTargetsStayOnTheMatchingEdgeWithoutMirroring() {
        PingProjection.ScreenPoint leftRear = project(1.0, 0.0, -20.0);
        PingProjection.ScreenPoint rightRear = project(-1.0, 0.0, -20.0);
        PingProjection.ScreenPoint aboveRear = project(0.0, 1.0, -20.0);
        PingProjection.ScreenPoint deadBehind = project(0.0, 0.0, -20.0);

        assertTrue(leftRear.behindCamera());
        assertFalse(leftRear.onScreen());
        assertEquals(18.0F, leftRear.x(), 0.01F, "left rear marker must reach the left edge");
        assertEquals(782.0F, rightRear.x(), 0.01F);
        assertEquals(18.0F, aboveRear.y(), 0.01F);
        assertEquals(400.0F, deadBehind.x(), 0.01F);
        assertEquals(432.0F, deadBehind.y(), 0.01F);
    }

    @Test
    void shallowOffscreenRayMeetsTheFrameWithoutSlidingIntoTheCorner() {
        PingProjection.ScreenPoint point = project(-100.0, 25.0, 2.0);
        assertFalse(point.onScreen());
        assertFalse(point.behindCamera());
        assertEquals(782.0F, point.x(), 0.01F);
        assertEquals(225.0F - 382.0F * 0.25F, point.y(), 0.01F);
    }

    @Test
    void sideEdgeIsContinuousAsATargetPassesTheCameraPlane() {
        PingProjection.ScreenPoint justInFront = project(-10, 2, 0.02);
        PingProjection.ScreenPoint onPlane = project(-10, 2, 0);
        PingProjection.ScreenPoint justBehind = project(-10, 2, -0.02);
        assertEquals(782, justInFront.x(), 0.01F);
        assertEquals(justInFront.x(), onPlane.x(), 0.01F);
        assertEquals(justInFront.x(), justBehind.x(), 0.01F);
        assertEquals(justInFront.y(), justBehind.y(), 0.01F);
    }

    private static PingProjection.ScreenPoint project(double x, double y, double z) {
        return PingProjection.project(Vec3d.ZERO, new Quaternionf(), new Vec3d(x, y, z), 800, 450, 70);
    }

    @Test
    void aWorldPointStraightAheadRemainsCenteredAtDifferentViewAngles() {
        for (float yaw : new float[]{0.0F, 37.0F, -121.0F}) {
            for (float pitch : new float[]{-65.0F, 0.0F, 48.0F}) {
                Quaternionf rotation = new Quaternionf().rotationYXZ(
                        (float) Math.toRadians(-yaw),
                        (float) Math.toRadians(pitch),
                        0.0F
                );
                Vector3f forward = rotation.transform(new Vector3f(0.0F, 0.0F, 1.0F));
                PingProjection.ScreenPoint point = PingProjection.project(
                        Vec3d.ZERO,
                        rotation,
                        new Vec3d(forward.x * 10.0, forward.y * 10.0, forward.z * 10.0),
                        1920,
                        1080,
                        70.0F
                );

                assertFalse(point.behindCamera(), "camera-facing world point must be in front");
                assertEquals(960.0F, point.x(), 0.1F);
                assertEquals(540.0F, point.y(), 0.1F);
            }
        }
    }

    @Test
    void worldUpProjectsAboveAndCameraRightProjectsToMinecraftScreenLeft() {
        Quaternionf rotation = new Quaternionf().rotationYXZ(0.0F, 0.0F, 0.0F);

        PingProjection.ScreenPoint above = PingProjection.project(
                Vec3d.ZERO,
                rotation,
                new Vec3d(0.0, 2.0, 10.0),
                1920,
                1080,
                70.0F
        );
        PingProjection.ScreenPoint cameraRight = PingProjection.project(
                Vec3d.ZERO,
                rotation,
                new Vec3d(2.0, 0.0, 10.0),
                1920,
                1080,
                70.0F
        );

        assertTrue(above.y() < 540.0F);
        assertTrue(cameraRight.x() < 960.0F);
    }

    @Test
    void fixedWorldPointMovesInTheCorrectDirectionWhenPitchChanges() {
        Vec3d fixedWorldPoint = new Vec3d(0.0, 0.0, 10.0);
        PingProjection.ScreenPoint lookingDown = PingProjection.project(
                Vec3d.ZERO,
                new Quaternionf().rotationYXZ(0.0F, (float) Math.toRadians(20.0F), 0.0F),
                fixedWorldPoint,
                1920,
                1080,
                70.0F
        );
        PingProjection.ScreenPoint lookingUp = PingProjection.project(
                Vec3d.ZERO,
                new Quaternionf().rotationYXZ(0.0F, (float) Math.toRadians(-20.0F), 0.0F),
                fixedWorldPoint,
                1920,
                1080,
                70.0F
        );

        assertFalse(lookingDown.behindCamera());
        assertFalse(lookingUp.behindCamera());
        assertTrue(lookingDown.y() < 540.0F, "horizontal world point should appear above center when looking down");
        assertTrue(lookingUp.y() > 540.0F, "horizontal world point should appear below center when looking up");
    }
}
