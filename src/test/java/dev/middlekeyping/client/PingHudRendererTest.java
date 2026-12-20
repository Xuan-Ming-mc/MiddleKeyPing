package dev.middlekeyping.client;

import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PingHudRendererTest {
    private static final int WIDTH = 800;
    private static final int HEIGHT = 450;
    private static final UUID SENDER = UUID.fromString("128c5f82-7bdc-35e7-9f6e-7eb76731e4ed");
    private static final TextRenderer TEXT_RENDERER = new TextRenderer(unused -> null, false) {
        @Override
        public int getWidth(String text) {
            return text.length() * 6;
        }
    };

    @Test
    void highlightedBlocksShowTheSameEdgeArrowAndLabelAsOrdinaryMarkers() {
        for (Vec3d target : List.of(
                new Vec3d(-100, 0, 2),
                new Vec3d(100, 0, 2),
                new Vec3d(0, 100, 2),
                new Vec3d(0, -100, 2),
                new Vec3d(-1, 0, -20),
                new Vec3d(1, 0, -20),
                new Vec3d(0, 0, -20)
        )) {
            PingProjection.ScreenPoint projection = project(target);
            assertFalse(projection.onScreen());
            RecordingDrawContext ordinary = draw(PingMarker.Type.BLOCK, target);
            RecordingDrawContext highlighted = draw(PingMarker.Type.BLOCK_HIGHLIGHT, target);

            assertTrue(ordinary.fills.size() > 1, "The arrow and label background must be drawn");
            assertEquals(ordinary.fills, highlighted.fills, "Arrow rendering differs for " + target);
            assertEquals(ordinary.labels, highlighted.labels, "Label rendering differs for " + target);
            assertEquals(new Matrix4f(), highlighted.getMatrices().peek().getPositionMatrix());
        }
    }

    @Test
    void visibleHighlightedBlocksKeepTheirLabelWithoutTheOrdinaryMarkerIcon() {
        Vec3d target = new Vec3d(0, 0, 20);
        assertTrue(project(target).onScreen());

        RecordingDrawContext highlighted = draw(PingMarker.Type.BLOCK_HIGHLIGHT, target);
        assertEquals(1, highlighted.fills.size(), "Only the label background belongs on the HUD");
        assertEquals(List.of(new Label("Player 20m", 400, 234,
                0xFF000000 | PingColor.rgb(SENDER))), highlighted.labels);
    }

    @Test
    void itemMarkersShowTheSenderAndDistanceWithoutTheItemName() {
        PingMarker item = new PingMarker(
                SENDER,
                "Player",
                new Identifier("minecraft", "overworld"),
                PingMarker.Type.ITEM,
                new Vec3d(0, 0, 20),
                null,
                new Identifier("minecraft", "diamond"),
                3,
                2
        );

        RecordingDrawContext context = new RecordingDrawContext();
        PingHudRenderer.drawMarker(context, TEXT_RENDERER, item, project(new Vec3d(0, 0, 20)),
                WIDTH, HEIGHT, 20);

        assertEquals(List.of(new Label("Player 20m", 400, 225 - TEXT_RENDERER.fontHeight - 10,
                0xFF000000 | PingColor.rgb(SENDER))), context.labels);
    }

    private static PingProjection.ScreenPoint project(Vec3d target) {
        return PingProjection.project(Vec3d.ZERO, new Quaternionf(), target, WIDTH, HEIGHT, 70);
    }

    private static RecordingDrawContext draw(PingMarker.Type type, Vec3d target) {
        PingMarker marker = new PingMarker(SENDER, "Player", new Identifier("minecraft:overworld"),
                type, target, null);
        RecordingDrawContext context = new RecordingDrawContext();
        PingHudRenderer.drawMarker(context, TEXT_RENDERER, marker, project(target),
                WIDTH, HEIGHT, target.length());
        return context;
    }

    private record Fill(int x1, int y1, int x2, int y2, int color, Matrix4f transform) {
    }

    private record Label(String text, int x, int y, int color) {
    }

    private static final class RecordingDrawContext extends DrawContext {
        private final List<Fill> fills = new ArrayList<>();
        private final List<Label> labels = new ArrayList<>();

        private RecordingDrawContext() {
            super(null, null);
        }

        @Override
        public void fill(int x1, int y1, int x2, int y2, int color) {
            fills.add(new Fill(x1, y1, x2, y2, color,
                    new Matrix4f(getMatrices().peek().getPositionMatrix())));
        }

        @Override
        public void drawCenteredTextWithShadow(TextRenderer renderer, String text, int x, int y, int color) {
            labels.add(new Label(text, x, y, color));
        }
    }
}
