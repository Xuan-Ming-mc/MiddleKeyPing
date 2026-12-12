package dev.middlekeyping.client.mixin;

import dev.middlekeyping.client.MiddleKeyPingClient;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Map;

@Mixin(KeyBinding.class)
public abstract class KeyBindingMixin {
    @Shadow
    @Final
    private static Map<InputUtil.Key, KeyBinding> KEY_TO_BINDINGS;

    @Shadow
    private int timesPressed;

    @Unique
    private void middlekeyping$incrementPressCount() {
        timesPressed++;
    }

    @Inject(method = "onKeyPressed", at = @At("HEAD"))
    private static void middlekeyping$forwardSharedPingAndPickPress(InputUtil.Key key, CallbackInfo ci) {
        KeyBinding pickItemKey = middlekeyping$getSharedPickItemKey(key);
        if (pickItemKey == null) {
            return;
        }

        KeyBinding pingKey = MiddleKeyPingClient.getPingKey();
        KeyBinding routedBinding = KEY_TO_BINDINGS.get(key);
        if (routedBinding != pingKey) {
            ((KeyBindingMixin) (Object) pingKey).middlekeyping$incrementPressCount();
        }
        if (routedBinding != pickItemKey) {
            ((KeyBindingMixin) (Object) pickItemKey).middlekeyping$incrementPressCount();
        }
    }

    @Inject(method = "setKeyPressed", at = @At("HEAD"))
    private static void middlekeyping$forwardSharedPingAndPickState(
            InputUtil.Key key,
            boolean pressed,
            CallbackInfo ci
    ) {
        KeyBinding pickItemKey = middlekeyping$getSharedPickItemKey(key);
        if (pickItemKey == null) {
            return;
        }

        MiddleKeyPingClient.getPingKey().setPressed(pressed);
        pickItemKey.setPressed(pressed);
    }

    @Unique
    private static KeyBinding middlekeyping$getSharedPickItemKey(InputUtil.Key key) {
        KeyBinding pingKey = MiddleKeyPingClient.getPingKey();
        if (pingKey == null) {
            return null;
        }

        KeyBinding pickItemKey = MinecraftClient.getInstance().options.pickItemKey;
        InputUtil.Key pingBoundKey = ((KeyBindingAccessor) (Object) pingKey).middlekeyping$getBoundKey();
        InputUtil.Key pickItemBoundKey =
                ((KeyBindingAccessor) (Object) pickItemKey).middlekeyping$getBoundKey();
        return key.equals(pingBoundKey) && pingBoundKey.equals(pickItemBoundKey)
                ? pickItemKey
                : null;
    }
}
