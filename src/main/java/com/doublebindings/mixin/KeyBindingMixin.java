package com.doublebindings.mixin;

import com.doublebindings.Bindings;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(KeyBinding.class)
abstract class KeyBindingMixin {
    @Inject(method = "onKeyPressed", at = @At("TAIL"))
    private static void doublebindings$press(InputUtil.Key key, CallbackInfo ci) {
        Bindings.onPress(key);
    }

    @Inject(method = "setKeyPressed", at = @At("TAIL"))
    private static void doublebindings$state(InputUtil.Key key, boolean pressed, CallbackInfo ci) {
        Bindings.onState(key, pressed);
    }

    @Inject(method = "unpressAll", at = @At("TAIL"))
    private static void doublebindings$clear(CallbackInfo ci) {
        Bindings.clearHeld();
    }
}
