package dev.middlekeyping.client;

import net.minecraft.util.math.Vec3d;
import org.joml.Quaternionf;
import org.joml.Vector3f;

public final class PingProjection {
    private static final float EDGE_PADDING = 18.0F;

    private PingProjection() {
    }

    public static ScreenPoint project(
            Vec3d cameraPosition,
            Quaternionf cameraRotation,
            Vec3d target,
            int width,
            int height,
            float fov
    ) {
        Vec3d relative = target.subtract(cameraPosition);
        Quaternionf inverseRotation = new Quaternionf(cameraRotation).conjugate();
        Vector3f cameraSpace = new Vector3f((float) relative.x, (float) relative.y, (float) relative.z);
        inverseRotation.transform(cameraSpace);

        float tanHalfFov = (float) Math.tan(Math.toRadians(fov * 0.5F));
        float aspect = width / (float) height;
        float depth = cameraSpace.z;
        boolean behindCamera = depth <= 0.01F;
        if (behindCamera) {
            depth = Math.max(0.01F, -depth);
        }

        float ndcX = -cameraSpace.x / (depth * tanHalfFov * aspect);
        float ndcY = cameraSpace.y / (depth * tanHalfFov);
        if (behindCamera) {
            ndcX = -ndcX;
            ndcY = -ndcY;
            if (Math.abs(ndcX) < 0.01F && Math.abs(ndcY) < 0.01F) {
                ndcY = -2.0F;
            }
        }

        float screenX = width * 0.5F + ndcX * width * 0.5F;
        float screenY = height * 0.5F - ndcY * height * 0.5F;
        boolean onScreen = !behindCamera && screenX >= EDGE_PADDING && screenX <= width - EDGE_PADDING
                && screenY >= EDGE_PADDING && screenY <= height - EDGE_PADDING;

        screenX = clamp(screenX, EDGE_PADDING, width - EDGE_PADDING);
        screenY = clamp(screenY, EDGE_PADDING, height - EDGE_PADDING);
        return new ScreenPoint(screenX, screenY, behindCamera, onScreen);
    }

    private static float clamp(float value, float min, float max) {
        return Math.max(min, Math.min(max, value));
    }

    public record ScreenPoint(float x, float y, boolean behindCamera, boolean onScreen) {
    }
}
