package com.doublebindings.mixin;

import com.doublebindings.Bindings;
import com.doublebindings.Editor;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.Element;
import net.minecraft.client.gui.Selectable;
import net.minecraft.client.gui.screen.option.ControlsListWidget;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.ArrayList;
import java.util.List;

@Mixin(targets = "net.minecraft.client.gui.screen.option.ControlsListWidget$KeyBindingEntry")
abstract class KeyBindingEntryMixin extends ControlsListWidget.Entry implements Editor.PrimaryEntry {
    @Shadow @Final private KeyBinding binding;
    @Shadow @Final private ButtonWidget editButton;
    @Unique private ButtonWidget doublebindings$add;

    @Override
    public KeyBinding doublebindings$binding() { return binding; }

    @Inject(method = "<init>", at = @At("RETURN"))
    private void doublebindings$init(ControlsListWidget list, KeyBinding key, Text name, CallbackInfo ci) {
        doublebindings$add = ButtonWidget.builder(Text.literal("+"), button -> {
            Editor.cancel();
            Bindings.add(binding.getId());
            Editor.begin(binding.getId(), Bindings.keys(binding.getId()).size() - 1);
            Editor.rebuild(list);
        }).dimensions(0, 0, 20, 20)
          .tooltip(net.minecraft.client.gui.tooltip.Tooltip.of(Text.translatable("doublebindings.add")))
          .build();
    }

    @Inject(method = "render", at = @At("TAIL"))
    private void doublebindings$render(DrawContext context, int x, int y, boolean hovered, float delta, CallbackInfo ci) {
        doublebindings$add.setPosition(editButton.getX() - 24, editButton.getY());
        doublebindings$add.render(context, x, y, delta);
    }

    @Inject(method = "children", at = @At("RETURN"), cancellable = true)
    private void doublebindings$children(CallbackInfoReturnable<List<? extends Element>> cir) {
        List<Element> children = new ArrayList<>(cir.getReturnValue());
        children.add(doublebindings$add);
        cir.setReturnValue(children);
    }

    @Inject(method = "selectableChildren", at = @At("RETURN"), cancellable = true)
    private void doublebindings$selectable(CallbackInfoReturnable<List<? extends Selectable>> cir) {
        List<Selectable> children = new ArrayList<>(cir.getReturnValue());
        children.add(doublebindings$add);
        cir.setReturnValue(children);
    }
}
