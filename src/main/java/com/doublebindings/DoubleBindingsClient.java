package com.doublebindings;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents;
import net.minecraft.client.util.InputUtil;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.client.gui.screen.option.KeybindsScreen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;

public final class DoubleBindingsClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        Bindings.load();
        net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents.CLIENT_STOPPING
                .register(client -> Bindings.finishWrites());
        ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
            if (!(screen instanceof KeybindsScreen)) return;
            Screens.getButtons(screen).add(ButtonWidget.builder(Text.translatable("doublebindings.profiles"),
                    button -> client.setScreen(new ProfileScreen(screen, 0)))
                    .dimensions(8, 5, 76, 20).build());
            ScreenEvents.remove(screen).register(removed -> Editor.cancel());
            ScreenKeyboardEvents.allowKeyRelease(screen).register((current, input) -> {
                if (!Editor.capturing()) return true;
                Editor.releaseModifier(InputUtil.fromKeyCode(input));
                return false;
            });
        });
    }
}
