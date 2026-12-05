package dev.middlekeyping.client;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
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

public final class MiddleKeyPingClient implements ClientModInitializer {
    private static final String KEY_CATEGORY = "key.category.middlekeyping";
    private static KeyBinding pingKey;

    @Override
    public void onInitializeClient() {
        pingKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.middlekeyping.ping",
                InputUtil.Type.MOUSE,
                GLFW.GLFW_MOUSE_BUTTON_MIDDLE,
                KEY_CATEGORY
        ));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (pingKey.wasPressed()) {
                if (client.currentScreen == null) {
                    createPing(client);
                }
            }
        });

        ClientReceiveMessageEvents.ALLOW_CHAT.register((message, signedMessage, sender, params, timestamp) -> {
            if (sender == null) {
                return true;
            }

            String chatContent = signedMessage == null
                    ? message.getString()
                    : signedMessage.getSignedContent();
            PingProtocol.ParsedPing parsed = PingProtocol.parse(chatContent);
            if (parsed == null) {
                return true;
            }

            PingManager.put(parsed.toMarker(sender.getId(), sender.getName()));
            return false;
        });

        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> PingManager.clear());
        HudRenderCallback.EVENT.register(PingHudRenderer::render);
    }

    private static void createPing(MinecraftClient client) {
        if (client.player == null || client.world == null || client.getNetworkHandler() == null) {
            return;
        }

        HitResult target = client.crosshairTarget;
        String payload;
        PingMarker marker;

        if (target instanceof BlockHitResult blockHit && target.getType() == HitResult.Type.BLOCK) {
            Vec3d position = blockHit.getPos();
            marker = new PingMarker(
                    client.player.getUuid(),
                    client.player.getName().getString(),
                    client.world.getRegistryKey().getValue(),
                    PingMarker.Type.BLOCK,
                    position,
                    null
            );
            payload = PingProtocol.block(marker.dimension(), position);
        } else if (target instanceof EntityHitResult entityHit && target.getType() == HitResult.Type.ENTITY) {
            Entity entity = entityHit.getEntity();
            marker = new PingMarker(
                    client.player.getUuid(),
                    client.player.getName().getString(),
                    client.world.getRegistryKey().getValue(),
                    PingMarker.Type.ENTITY,
                    null,
                    entity.getUuid()
            );
            payload = PingProtocol.entity(marker.dimension(), entity.getUuid());
        } else {
            return;
        }

        if (payload.length() > 256) {
            client.player.sendMessage(Text.translatable("middlekeyping.message.too_long"), true);
            return;
        }

        PingManager.put(marker);
        client.getNetworkHandler().sendChatMessage(payload);
    }
}
