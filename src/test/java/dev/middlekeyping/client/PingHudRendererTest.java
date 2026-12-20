package dev.middlekeyping.client;

import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

import java.awt.Rectangle;
import java.awt.geom.Rectangle2D;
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
        RecordingDrawContext context = drawItemMarker(new Vec3d(0, 0, 20));
        assertEquals(List.of(new Rectangle(392, 217, 16, 16)), context.icons);
        assertEquals(1, context.labels.size());
        Label label = context.labels.get(0);
        assertEquals("Player 20m", label.text);
        assertEquals(0xFF000000 | PingColor.rgb(SENDER), label.color);
        assertEquals(400, label.x);
        assertTrue(label.y + TEXT_RENDERER.fontHeight < 215);
        assertItemLayout(context, false);
    }

    @Test
    void nearTheTopOfTheScreenTheLabelMovesBelowTheItemTile() {
        Vec3d target = new Vec3d(0, 12.8, 20);
        assertTrue(project(target).onScreen());
        RecordingDrawContext context = drawItemMarker(target);
        assertTrue(context.labels.get(0).y > context.icons.get(0).getMaxY());
        assertItemLayout(context, false);
    }

    @Test
    void edgeArrowDoesNotCoverTheItemIcon() {
        for (Vec3d target : List.of(
                new Vec3d(0, 100, 2), new Vec3d(0, -100, 2),
                new Vec3d(-100, 0, 2), new Vec3d(100, 0, 2),
                new Vec3d(-382, 207, 2), new Vec3d(382, 207, 2),
                new Vec3d(-382, -207, 2), new Vec3d(382, -207, 2),
                new Vec3d(1, 1, -20), new Vec3d(0, 0, -20)
        )) {
            assertFalse(project(target).onScreen());
            RecordingDrawContext context = drawItemMarker(target);
            assertItemLayout(context, true);
            assertEquals(draw(PingMarker.Type.BLOCK, target).fills.get(0).transform,
                    context.fills.get(0).transform, "Arrow bearing differs for " + target);
        }
    }

    private static void assertItemLayout(RecordingDrawContext context, boolean offScreen) {
        Rectangle screen = new Rectangle(WIDTH, HEIGHT);
        assertEquals(1, context.icons.size());
        Rectangle tile = new Rectangle(context.icons.get(0));
        tile.grow(2, 2);
        assertTrue(screen.contains(tile));
        assertEquals(1, context.labels.size());
        Label label = context.labels.get(0);
        int textWidth = TEXT_RENDERER.getWidth(label.text);
        Rectangle caption = new Rectangle(label.x - textWidth / 2 - 4, label.y - 2,
                textWidth + 8, TEXT_RENDERER.fontHeight + 4);
        assertTrue(screen.contains(caption));
        assertFalse(tile.intersects(caption), "Caption overlaps the item background");
        List<Rectangle2D> backgrounds = new ArrayList<>();
        for (Fill fill : context.fills) {
            Rectangle2D bounds = fill.bounds();
            if (fill.color == 0xAA101010) {
                backgrounds.add(bounds);
            } else {
                assertTrue(offScreen);
                assertTrue(screen.contains(bounds));
                assertFalse(bounds.intersects(tile), "Arrow overlaps the item background");
                assertFalse(bounds.intersects(caption), "Arrow overlaps the caption");
            }
        }
        assertEquals(List.of(tile, caption), backgrounds);
        assertTrue(!offScreen || context.fills.size() > 2);
        assertEquals(new Matrix4f(), context.getMatrices().peek().getPositionMatrix());
    }

    private static RecordingDrawContext drawItemMarker(Vec3d target) {
        PingMarker item = new PingMarker(SENDER, "Player", new Identifier("minecraft:overworld"),
                PingMarker.Type.ITEM, target, null, new Identifier("minecraft:diamond"), 3, 2);
        RecordingDrawContext context = new RecordingDrawContext();
        PingHudRenderer.drawMarker(context, TEXT_RENDERER, item, project(target),
                WIDTH, HEIGHT, target.length(), context::drawIcon);
        return context;
    }

    private static PingProjection.ScreenPoint project(Vec3d target) {
        return PingProjection.project(Vec3d.ZERO, new Quaternionf(), target, WIDTH, HEIGHT, 70);
    }

    private static RecordingDrawContext draw(PingMarker.Type type, Vec3d target) {
        PingMarker marker = new PingMarker(SENDER, "Player", new Identifier("minecraft:overworld"),
                type, target, null);
        RecordingDrawContext context = new RecordingDrawContext();
        PingHudRenderer.drawMarker(context, TEXT_RENDERER, marker, project(target),
                WIDTH, HEIGHT, target.length(), null);
        return context;
    }

    private record Fill(int x1, int y1, int x2, int y2, int color, Matrix4f transform) {
        Rectangle2D bounds() {
            Vector3f min = new Vector3f();
            Vector3f max = new Vector3f();
            transform.transformAab(x1, y1, 0, x2, y2, 0, min, max);
            return new Rectangle2D.Float(min.x, min.y, max.x - min.x, max.y - min.y);
        }
    }

    private record Label(String text, int x, int y, int color) {
    }

    private static final class RecordingDrawContext extends DrawContext {
        private final List<Fill> fills = new ArrayList<>();
        private final List<Rectangle> icons = new ArrayList<>();
        private final List<Label> labels = new ArrayList<>();

        private RecordingDrawContext() {
            super(null, null);
        }

        private void drawIcon(int x, int y) {
            assertEquals(new Matrix4f(), getMatrices().peek().getPositionMatrix());
            icons.add(new Rectangle(x, y, 16, 16));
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
