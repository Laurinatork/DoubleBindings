package com.doublebindings.test;

import com.doublebindings.*;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.gui.screen.option.KeybindsScreen;
import net.minecraft.client.gui.screen.option.ControlsListWidget;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.input.KeyInput;
import net.minecraft.client.input.MouseInput;
import net.minecraft.client.gui.Click;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import org.lwjgl.glfw.GLFW;

import java.nio.file.Files;

public final class ClientSmokeTest implements ClientModInitializer {
    private int ticks;

    @Override
    public void onInitializeClient() {
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (++ticks != 100) return;
            String result = "FAIL";
            try {
                client.setScreen(new KeybindsScreen(client.currentScreen, client.options));
                var field = KeybindsScreen.class.getDeclaredField("controlsList");
                field.setAccessible(true);
                ControlsListWidget list = (ControlsListWidget) field.get(client.currentScreen);
                var entry = list.children().stream().filter(e -> e instanceof Editor.PrimaryEntry p
                    && p.doublebindings$binding() == client.options.jumpKey).findFirst().orElseThrow();
                ((ButtonWidget) entry.children().getLast()).onPress(new KeyInput(257, 0, 0));
                if (!Editor.capturing()) throw new AssertionError("Capture did not start");
                InputUtil.Key key = InputUtil.Type.KEYSYM.createFromCode(82);
                InputUtil.Key ctrl = InputUtil.Type.KEYSYM.createFromCode(GLFW.GLFW_KEY_LEFT_CONTROL);
                client.currentScreen.keyPressed(new KeyInput(82, 0, GLFW.GLFW_MOD_CONTROL));
                if (list.children().stream().noneMatch(e -> e instanceof AlternativeEntry))
                    throw new AssertionError("No alternative row");
                KeyBinding.setKeyPressed(key, true);
                KeyBinding.onKeyPressed(key);
                if (client.options.jumpKey.isPressed() || client.options.jumpKey.wasPressed())
                    throw new AssertionError("Missing modifier was accepted");
                KeyBinding.setKeyPressed(key, false);
                KeyBinding.setKeyPressed(ctrl, true);
                KeyBinding.setKeyPressed(key, true);
                KeyBinding.onKeyPressed(key);
                if (!client.options.jumpKey.isPressed() || !client.options.jumpKey.wasPressed())
                    throw new AssertionError("Chord did not dispatch");
                KeyBinding.setKeyPressed(ctrl, false);
                if (client.options.jumpKey.isPressed()) throw new AssertionError("Modifier release failed");
                KeyBinding.setKeyPressed(key, false);
                if (!Bindings.createProfile("Smoke")) throw new AssertionError("Profile creation failed");
                Bindings.remove(client.options.jumpKey.getId(), 0);
                InputUtil.Key mouse = InputUtil.Type.MOUSE.createFromCode(3);
                Bindings.add(client.options.jumpKey.getId());
                Editor.begin(client.options.jumpKey.getId(), 0);
                client.currentScreen.mouseClicked(new Click(0, 0, new MouseInput(3, 0)), false);
                KeyBinding.setKeyPressed(mouse, true);
                KeyBinding.onKeyPressed(mouse);
                if (!client.options.jumpKey.isPressed() || !client.options.jumpKey.wasPressed())
                    throw new AssertionError("Mouse did not dispatch");
                KeyBinding.setKeyPressed(mouse, false);
                Bindings.load();
                if (!Bindings.profile().equals("Smoke") ||
                    !Bindings.keys(client.options.jumpKey.getId()).getFirst().key().equals(mouse))
                    throw new AssertionError("Profile persistence failed");
                Bindings.selectProfile("Default");
                if (Bindings.keys(client.options.jumpKey.getId()).isEmpty()) throw new AssertionError("Copy isolation failed");
                Bindings.remove(client.options.jumpKey.getId(), 0);
                Bindings.deleteProfile("Smoke");
                client.setScreen(new ProfileScreen(client.currentScreen, 0));
                result = "PASS";
                System.out.println("DOUBLEBINDINGS_SMOKE_PASS");
            } catch (Throwable ex) {
                ex.printStackTrace();
            } finally {
                try { Files.writeString(client.runDirectory.toPath().resolve("smoke-result.txt"), result); }
                catch (Exception ex) { ex.printStackTrace(); }
                client.scheduleStop();
            }
        });
    }
}
