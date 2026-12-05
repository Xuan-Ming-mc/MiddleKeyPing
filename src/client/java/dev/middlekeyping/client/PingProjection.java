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

        float cx = width * 0.5F;
        float cy = height * 0.5F;
        float halfFrameX = Math.max(1.0F, cx - EDGE_PADDING);
        float halfFrameY = Math.max(1.0F, cy - EDGE_PADDING);
        // Minecraft camera space: +Z forward, +X left, +Y up.
        double dx = -cameraSpace.x;
        double dy = -cameraSpace.y;
        boolean behind = cameraSpace.z <= 0.0F;
        if (!behind) {
            double scale = cy / (cameraSpace.z * Math.tan(Math.toRadians(fov * 0.5)));
            double offsetX = dx * scale;
            double offsetY = dy * scale;
            if (Math.abs(offsetX) <= halfFrameX && Math.abs(offsetY) <= halfFrameY) {
                return new ScreenPoint((float) (cx + offsetX), (float) (cy + offsetY), false, true);
            }
        } else if (Math.hypot(dx, dy) <= 1.0e-5 * Math.abs(cameraSpace.z)) {
            // Directly behind has no unique turn direction. Pick a stable bottom edge.
            dx = 0;
            dy = 1;
        }

        // Intersect a ray from the screen centre with the inset frame. This preserves
        // the direction even as the target crosses the camera plane or moves behind us.
        double edgeScale = 1.0 / Math.max(Math.abs(dx) / halfFrameX, Math.abs(dy) / halfFrameY);
        return new ScreenPoint((float) (cx + dx * edgeScale), (float) (cy + dy * edgeScale), behind, false);
    }

    public record ScreenPoint(float x, float y, boolean behindCamera, boolean onScreen) {
    }
}
