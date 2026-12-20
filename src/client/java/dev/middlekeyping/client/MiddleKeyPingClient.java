package dev.middlekeyping.client;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientEntityEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.entity.Entity;
import net.minecraft.inventory.Inventory;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.screen.slot.Slot;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Vec3d;
import org.lwjgl.glfw.GLFW;

import dev.middlekeyping.client.mixin.HandledScreenAccessor;

import java.util.UUID;

public final class MiddleKeyPingClient implements ClientModInitializer {
    private static final String KEY_CATEGORY = "key.category.middlekeyping";
    private static final PingVisibility PING_VISIBILITY = new PingVisibility();
    private static KeyBinding pingKey;
    private static KeyBinding toggleVisibilityKey;

    @Override
    public void onInitializeClient() {
        pingKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.middlekeyping.ping",
                InputUtil.Type.MOUSE,
                GLFW.GLFW_MOUSE_BUTTON_MIDDLE,
                KEY_CATEGORY
        ));
        toggleVisibilityKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.middlekeyping.toggle_visibility",
                InputUtil.Type.KEYSYM,
                GLFW.GLFW_KEY_H,
                KEY_CATEGORY
        ));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (toggleVisibilityKey.wasPressed()) {
                if (client.currentScreen == null) {
                    PING_VISIBILITY.toggle();
                }
            }
            while (pingKey.wasPressed()) {
                if (client.currentScreen == null) {
                    createPing(client);
                }
            }
        });
        ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
            if (screen instanceof HandledScreen<?> handledScreen && client.world != null
                    && client.crosshairTarget instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK
                    && client.world.getBlockEntity(hit.getBlockPos()) instanceof Inventory) {
                // Keep the same container even if the player moves while the screen is open.
                Vec3d position = Vec3d.ofCenter(hit.getBlockPos());
                ScreenMouseEvents.beforeMouseClick(screen).register((current, x, y, button) -> {
                    if (client.currentScreen == current && pingKey.matchesMouse(button)) {
                        createContainerItemPing(client, handledScreen, position, x, y);
                    }
                });
            }
        });

        ClientReceiveMessageEvents.ALLOW_CHAT.register((message, signedMessage, sender, params, timestamp) ->
                receivePing(PingMessageRouter.receiveChat(
                        message.getString(),
                        signedMessage == null ? null : signedMessage.getSignedContent(),
                        sender == null ? null : sender.getId(),
                        sender == null ? null : sender.getName()
                )));
        ClientReceiveMessageEvents.ALLOW_GAME.register((message, overlay) ->
                receivePing(PingMessageRouter.receiveGame(message.getString())));

        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            PingManager.clear();
        });
        ClientEntityEvents.ENTITY_UNLOAD.register((entity, world) -> PingManager.removeEntity(world, entity.getUuid()));
        HudRenderCallback.EVENT.register(PingHudRenderer::render);
        WorldRenderEvents.BEFORE_BLOCK_OUTLINE.register(PingBlockHighlight::shouldRenderVanillaOutline);
        WorldRenderEvents.LAST.register(PingBlockHighlight::render);
    }

    private static boolean receivePing(PingMessageRouter.Result result) {
        var player = MinecraftClient.getInstance().player;
        PingManager.applyReceived(result, player == null ? null : player.getUuid());
        return result.allowDisplay();
    }

    private static void createPing(MinecraftClient client) {
        if (client.player == null || client.world == null || client.getNetworkHandler() == null) {
            return;
        }

        HitResult target = PingTargeting.pick(client);
        UUID senderId = client.player.getUuid();
        PingMarker currentMarker = PingManager.get(senderId);
        PingMarker marker;
        boolean highlightBlock = InputUtil.isKeyPressed(client.getWindow().getHandle(), GLFW.GLFW_KEY_LEFT_CONTROL);

        if (currentMarker != null
                && currentMarker.type() == PingMarker.Type.BLOCK
                && !highlightBlock
                && PingHudRenderer.isMarkerAtCrosshair(client, currentMarker)) {
            client.getNetworkHandler().sendChatMessage(PingManager.cancelLocalPing(senderId));
            return;
        }

        if (target instanceof BlockHitResult blockHit && target.getType() == HitResult.Type.BLOCK) {
            Vec3d position = highlightBlock
                    ? Vec3d.ofCenter(blockHit.getBlockPos())
                    : blockHit.getPos();
            marker = new PingMarker(
                    senderId,
                    client.player.getGameProfile().getName(),
                    client.world.getRegistryKey().getValue(),
                    highlightBlock ? PingMarker.Type.BLOCK_HIGHLIGHT : PingMarker.Type.BLOCK,
                    position,
                    null
            );
        } else if (target instanceof EntityHitResult entityHit && target.getType() == HitResult.Type.ENTITY) {
            Entity entity = entityHit.getEntity();
            marker = new PingMarker(
                    senderId,
                    client.player.getGameProfile().getName(),
                    client.world.getRegistryKey().getValue(),
                    PingMarker.Type.ENTITY,
                    null,
                    entity.getUuid()
            );
        } else {
            return;
        }

        sendMarker(client, marker);
    }

    private static void createContainerItemPing(
            MinecraftClient client,
            HandledScreen<?> screen,
            Vec3d position,
            double mouseX,
            double mouseY
    ) {
        if (client.player == null || client.world == null || client.getNetworkHandler() == null
                || !arePingsVisible()) {
            return;
        }

        Slot slot = ((HandledScreenAccessor) screen).middlekeyping$getSlotAt(mouseX, mouseY);
        if (slot == null || !slot.hasStack() || slot.inventory == client.player.getInventory()) {
            return;
        }

        ItemStack stack = slot.getStack();
        Identifier itemId = Registries.ITEM.getId(stack.getItem());
        PingMarker marker = new PingMarker(
                client.player.getUuid(),
                client.player.getGameProfile().getName(),
                client.world.getRegistryKey().getValue(),
                PingMarker.Type.ITEM,
                position,
                null,
                itemId,
                Math.min(stack.getCount(), stack.getMaxCount()),
                slot.id
        );
        sendMarker(client, marker);
    }

    private static void sendMarker(MinecraftClient client, PingMarker marker) {
        String payload = PingManager.prepareLocalPing(marker);
        if (payload == null) {
            client.player.sendMessage(Text.translatable("middlekeyping.message.too_long"), true);
            return;
        }

        client.getNetworkHandler().sendChatMessage(payload);
    }

    /** Returns the RGB outline color for a currently pinged entity, or -1 when unmarked. */
    public static int getEntityPingColor(Entity entity) {
        if (!PING_VISIBILITY.isVisible() || entity == null || !entity.getWorld().isClient()) {
            return -1;
        }
        var marker = PingManager.entityMarker(
                entity.getWorld().getRegistryKey().getValue(), entity.getUuid());
        return marker == null ? -1 : PingColor.rgb(marker.senderId());
    }

    public static boolean arePingsVisible() {
        return PING_VISIBILITY.isVisible();
    }

    public static KeyBinding getPingKey() {
        return pingKey;
    }
}
