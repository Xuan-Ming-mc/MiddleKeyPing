package dev.middlekeyping.client;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientEntityEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.entity.Entity;
import net.minecraft.text.Text;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Vec3d;
import org.lwjgl.glfw.GLFW;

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

        ClientReceiveMessageEvents.ALLOW_CHAT.register((message, signedMessage, sender, params, timestamp) -> {
            PingMessageRouter.Result result = PingMessageRouter.receiveChat(
                    message.getString(),
                    signedMessage == null ? null : signedMessage.getSignedContent(),
                    sender == null ? null : sender.getId(),
                    sender == null ? null : sender.getName()
            );
            if (result.marker() != null) {
                PingManager.put(result.marker());
            }
            if (result.senderToRemove() != null) {
                PingManager.remove(result.senderToRemove());
            }
            return result.allowDisplay();
        });

        ClientReceiveMessageEvents.ALLOW_GAME.register((message, overlay) -> {
            PingMessageRouter.Result result = PingMessageRouter.receiveGame(message.getString());
            if (result.marker() != null) {
                PingManager.put(result.marker());
            }
            if (result.senderToRemove() != null) {
                PingManager.remove(result.senderToRemove());
            }
            return result.allowDisplay();
        });

        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            PingManager.clear();
        });
        ClientEntityEvents.ENTITY_UNLOAD.register((entity, world) -> PingManager.removeEntity(world, entity.getUuid()));
        HudRenderCallback.EVENT.register(PingHudRenderer::render);
        WorldRenderEvents.BEFORE_BLOCK_OUTLINE.register(PingBlockHighlight::shouldRenderVanillaOutline);
        WorldRenderEvents.AFTER_ENTITIES.register(PingBlockHighlight::render);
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
            cancelPing(client, senderId);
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

        if (currentMarker != null
                && marker.type() != PingMarker.Type.BLOCK
                && currentMarker.isSamePing(marker)) {
            cancelPing(client, senderId);
            return;
        }

        String payload = marker.type() == PingMarker.Type.ENTITY
                ? PingProtocol.entity(
                        marker.dimension(),
                        marker.entityId(),
                        marker.senderId(),
                        marker.senderName())
                : PingProtocol.block(
                        marker.dimension(),
                        marker.blockPosition(),
                        marker.senderId(),
                        marker.senderName(),
                        marker.type() == PingMarker.Type.BLOCK_HIGHLIGHT);

        if (payload.length() > 256) {
            client.player.sendMessage(Text.translatable("middlekeyping.message.too_long"), true);
            return;
        }

        PingManager.put(marker);
        client.getNetworkHandler().sendChatMessage(payload);
    }

    private static void cancelPing(MinecraftClient client, UUID senderId) {
        PingManager.remove(senderId);
        client.getNetworkHandler().sendChatMessage(PingProtocol.cancel(senderId));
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
