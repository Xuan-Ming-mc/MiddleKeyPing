package dev.middlekeyping.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.middlekeyping.client.MiddleKeyPingClient;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(WorldRenderer.class)
public abstract class WorldRendererMixin {
    // Only the outline buffer receives the ping color. Nametags, teams and entity flags are untouched.
    @WrapOperation(method = "render", at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/Entity;getTeamColorValue()I"))
    private int middlekeyping$outlineColor(Entity entity, Operation<Integer> original) {
        int color = MiddleKeyPingClient.getEntityPingColor(entity);
        return color != -1 ? color : original.call(entity);
    }
}
