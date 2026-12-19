package com.doublebindings.mixin;

import com.doublebindings.Editor;
import net.minecraft.client.gui.screen.option.ControlsListWidget;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ControlsListWidget.class)
abstract class ControlsListMixin {
    @Inject(method = "<init>", at = @At("RETURN"))
    private void doublebindings$restoreRows(CallbackInfo ci) {
        Editor.rebuild((ControlsListWidget) (Object) this);
    }
}
