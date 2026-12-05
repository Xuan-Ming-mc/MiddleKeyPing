package dev.middlekeyping.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.middlekeyping.client.MiddleKeyPingClient;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(MinecraftClient.class)
public abstract class MinecraftClientMixin {
    // Both WorldRenderer and otherwise-invisible entity render layers consult this predicate.
    @ModifyReturnValue(method = "hasOutline", at = @At("RETURN"))
    private boolean middlekeyping$showMarkedEntity(boolean original, Entity entity) {
        return original || MiddleKeyPingClient.getEntityPingColor(entity) != -1;
    }
}
