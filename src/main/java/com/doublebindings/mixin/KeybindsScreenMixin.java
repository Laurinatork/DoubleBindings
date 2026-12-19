package com.doublebindings.mixin;

import com.doublebindings.Editor;
import com.doublebindings.Bindings;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.screen.option.KeybindsScreen;
import net.minecraft.client.input.KeyInput;
import net.minecraft.client.util.InputUtil;
import org.lwjgl.glfw.GLFW;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(KeybindsScreen.class)
abstract class KeybindsScreenMixin {
    @Inject(method = "keyPressed", at = @At("HEAD"), cancellable = true)
    private void doublebindings$key(KeyInput input, CallbackInfoReturnable<Boolean> cir) {
        if (!Editor.capturing()) return;
        if (input.key() == GLFW.GLFW_KEY_ESCAPE) Editor.cancel();
        else {
            InputUtil.Key key = InputUtil.fromKeyCode(input);
            if (Bindings.modifierFor(key) != 0) Editor.deferModifier(key);
            else Editor.finish(key, input.modifiers());
        }
        cir.setReturnValue(true);
    }

    @Inject(method = "mouseClicked", at = @At("HEAD"), cancellable = true)
    private void doublebindings$mouse(Click click, boolean doubled, CallbackInfoReturnable<Boolean> cir) {
        if (!Editor.capturing()) return;
        Editor.finish(InputUtil.Type.MOUSE.createFromCode(click.button()), click.modifiers());
        cir.setReturnValue(true);
    }
}
