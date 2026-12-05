package dev.middlekeyping.client.mixin;

import dev.middlekeyping.client.PingManager;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.network.packet.s2c.play.PlayerRemoveS2CPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientPlayNetworkHandler.class)
public abstract class ClientPlayNetworkHandlerMixin {
    @Inject(method = "onPlayerRemove", at = @At("TAIL"))
    private void middlekeyping$onPlayerRemove(PlayerRemoveS2CPacket packet, CallbackInfo ci) {
        for (var profileId : packet.profileIds()) {
            PingManager.remove(profileId);
        }
    }
}
