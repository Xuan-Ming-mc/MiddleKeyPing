package dev.middlekeyping.client;

import com.mojang.blaze3d.systems.RenderSystem;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.block.ShapeContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.BufferRenderer;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.RenderPhase;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.shape.VoxelShape;

final class PingBlockHighlight {
    private static final BufferBuilder OUTLINE_BUFFER = new BufferBuilder(1024);
    private static final RenderPhase OUTLINE_PHASE = new RenderPhase("middlekeyping_block_highlight", () -> {
        // Ignore world depth at draw time and leave it intact for subsequent rendering.
        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableCull();
    }, () -> {
        RenderSystem.enableCull();
        RenderSystem.disableBlend();
        RenderSystem.depthMask(true);
        RenderSystem.enableDepthTest();
    }) { };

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
        if (!MiddleKeyPingClient.arePingsVisible() || context.world() == null) {
            return;
        }

        MinecraftClient client = MinecraftClient.getInstance();
        Entity cameraEntity = client.getCameraEntity();
        if (cameraEntity == null) {
            return;
        }

        Vec3d cameraPosition = context.camera().getPos();
        OUTLINE_BUFFER.begin(VertexFormat.DrawMode.LINES, VertexFormats.LINES);
        for (PingMarker marker : PingManager.markers()) {
            if (marker.type() != PingMarker.Type.BLOCK_HIGHLIGHT
                    || !marker.dimension().equals(context.world().getRegistryKey().getValue())) {
                continue;
            }

            BlockPos blockPosition = BlockPos.ofFloored(marker.blockPosition());
            var state = context.world().getBlockState(blockPosition);
            var shape = state.getOutlineShape(context.world(), blockPosition, ShapeContext.of(cameraEntity));
            int color = PingColor.rgb(marker.senderId());
            drawOutline(
                    context.matrixStack(),
                    OUTLINE_BUFFER,
                    shape,
                    blockPosition.getX() - cameraPosition.x,
                    blockPosition.getY() - cameraPosition.y,
                    blockPosition.getZ() - cameraPosition.z,
                    color
            );
        }

        BufferBuilder.BuiltBuffer buffer = OUTLINE_BUFFER.endNullable();
        if (buffer == null) {
            return;
        }

        float previousLineWidth = RenderSystem.getShaderLineWidth();
        OUTLINE_PHASE.startDrawing();
        try {
            RenderSystem.setShader(GameRenderer::getRenderTypeLinesProgram);
            RenderSystem.lineWidth(Math.max(2.5F, client.getWindow().getFramebufferWidth() / 1920.0F * 2.5F));
            BufferRenderer.drawWithGlobalProgram(buffer);
        } finally {
            RenderSystem.lineWidth(previousLineWidth);
            OUTLINE_PHASE.endDrawing();
        }
    }

    static void drawOutline(MatrixStack matrices, VertexConsumer vertices, VoxelShape shape,
                            double x, double y, double z, int color) {
        MatrixStack.Entry entry = matrices.peek();
        int red = (color >> 16) & 0xFF;
        int green = (color >> 8) & 0xFF;
        int blue = color & 0xFF;

        // drawShapeOutline hue-shifts each component box. Draw the merged edges in one color.
        shape.forEachEdge((minX, minY, minZ, maxX, maxY, maxZ) -> {
            float directionX = (float) (maxX - minX);
            float directionY = (float) (maxY - minY);
            float directionZ = (float) (maxZ - minZ);
            float length = MathHelper.sqrt(directionX * directionX
                    + directionY * directionY + directionZ * directionZ);
            directionX /= length;
            directionY /= length;
            directionZ /= length;

            vertices.vertex(entry.getPositionMatrix(), (float) (minX + x), (float) (minY + y), (float) (minZ + z))
                    .color(red, green, blue, 255)
                    .normal(entry.getNormalMatrix(), directionX, directionY, directionZ)
                    .next();
            vertices.vertex(entry.getPositionMatrix(), (float) (maxX + x), (float) (maxY + y), (float) (maxZ + z))
                    .color(red, green, blue, 255)
                    .normal(entry.getNormalMatrix(), directionX, directionY, directionZ)
                    .next();
        });
    }
}
