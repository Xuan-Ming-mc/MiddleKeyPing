package dev.middlekeyping.client;

import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.function.BooleanBiFunction;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.util.shape.VoxelShapes;
import org.junit.jupiter.api.Test;

import java.nio.ByteBuffer;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PingBlockHighlightTest {
    private static final int COLOR = PingColor.rgb(UUID.fromString("128c5f82-7bdc-35e7-9f6e-7eb76731e4ed"));

    @Test
    void hopperOutlineKeepsTheSenderColorOnEveryVertex() {
        assertOutlineColor(hopperShape());
    }

    @Test
    void fullCubeOutlineKeepsTheSenderColorOnEveryVertex() {
        assertOutlineColor(VoxelShapes.fullCube());
    }

    @Test
    void hopperOutlineDrawsOnlyTheMergedShapesEdges() {
        VoxelShape shape = hopperShape();
        int[] edgeCount = {0};
        shape.forEachEdge((minX, minY, minZ, maxX, maxY, maxZ) -> edgeCount[0]++);

        BufferBuilder.BuiltBuffer buffer = drawOutline(shape);
        try {
            // The LINES format duplicates both endpoints to expand each edge into a quad.
            assertEquals(edgeCount[0] * 4, buffer.getParameters().vertexCount());
        } finally {
            buffer.release();
        }
    }

    private static void assertOutlineColor(VoxelShape shape) {
        BufferBuilder.BuiltBuffer buffer = drawOutline(shape);
        try {
            int vertexCount = buffer.getParameters().vertexCount();
            assertTrue(vertexCount > 0);
            ByteBuffer vertices = buffer.getVertexBuffer();
            int stride = VertexFormats.LINES.getVertexSizeByte();
            int colorOffset = VertexFormats.POSITION_ELEMENT.getByteLength();
            for (int vertex = 0; vertex < vertexCount; vertex++) {
                int offset = vertex * stride + colorOffset;
                int color = (Byte.toUnsignedInt(vertices.get(offset)) << 16)
                        | (Byte.toUnsignedInt(vertices.get(offset + 1)) << 8)
                        | Byte.toUnsignedInt(vertices.get(offset + 2));
                assertEquals(COLOR, color, "Outline color changed at vertex " + vertex);
                assertEquals(255, Byte.toUnsignedInt(vertices.get(offset + 3)));
            }
        } finally {
            buffer.release();
        }
    }

    private static BufferBuilder.BuiltBuffer drawOutline(VoxelShape shape) {
        BufferBuilder vertices = new BufferBuilder(4096);
        vertices.begin(VertexFormat.DrawMode.LINES, VertexFormats.LINES);
        PingBlockHighlight.drawOutline(new MatrixStack(), vertices, shape, 0, 0, 0, COLOR);
        return vertices.end();
    }

    private static VoxelShape hopperShape() {
        VoxelShape outside = VoxelShapes.union(
                VoxelShapes.cuboid(0, 10.0 / 16, 0, 1, 1, 1),
                VoxelShapes.cuboid(4.0 / 16, 4.0 / 16, 4.0 / 16, 12.0 / 16, 10.0 / 16, 12.0 / 16));
        VoxelShape bowl = VoxelShapes.combineAndSimplify(outside,
                VoxelShapes.cuboid(2.0 / 16, 11.0 / 16, 2.0 / 16, 14.0 / 16, 1, 14.0 / 16),
                BooleanBiFunction.ONLY_FIRST);
        return VoxelShapes.union(bowl,
                VoxelShapes.cuboid(6.0 / 16, 0, 6.0 / 16, 10.0 / 16, 4.0 / 16, 10.0 / 16));
    }
}
