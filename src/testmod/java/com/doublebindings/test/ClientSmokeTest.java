package com.doublebindings.test;

import com.doublebindings.*;
import com.doublebindings.mixin.KeyBindingAccess;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.option.ControlsListWidget;
import net.minecraft.client.gui.screen.option.KeybindsScreen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.input.KeyInput;
import net.minecraft.client.input.MouseInput;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

import java.nio.file.Files;

public final class ClientSmokeTest implements ClientModInitializer {
    private int ticks;

    private static void press(Screen screen, String label, boolean toggle) {
        String expected = Text.translatable("doublebindings.config." + label).getString();
        ButtonWidget button = screen.children().stream().filter(e -> e instanceof ButtonWidget b
                && (toggle ? b.getMessage().getString().startsWith(expected) : b.getMessage().getString().equals(expected)))
                .map(e -> (ButtonWidget) e).findFirst().orElseThrow();
        button.onPress(new KeyInput(257, 0, 0));
    }

    private static void click(Screen screen, String label) {
        ButtonWidget button = screen.children().stream().filter(e -> e instanceof ButtonWidget b && b.visible
                && b.active && b.getMessage().equals(DashboardScreen.label(label)))
                .map(e -> (ButtonWidget) e).findFirst().orElseThrow();
        button.onPress(new KeyInput(257, 0, 0));
    }
    private static void selectRow(Screen screen) {
        ButtonWidget button = screen.children().stream().filter(e -> e instanceof ButtonWidget b && b.visible
                && b.getMessage().getString().startsWith("□")).map(e -> (ButtonWidget) e).findFirst().orElseThrow();
        button.onPress(new KeyInput(257, 0, 0));
    }
    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    private static void bind(String id, InputUtil.Key key) {
        Bindings.add(id);
        int index = Bindings.keys(id).size() - 1;
        check(Bindings.set(id, index, new Bindings.Chord(key, 0)), "Shared binding: " + id);
    }

    private static void sharedInputs(KeyBinding jump, KeyBinding sneak, KeyBinding sprint) {
        InputUtil.Key original = ((KeyBindingAccess) jump).doublebindings$boundKey();
        InputUtil.Key shared = InputUtil.Type.KEYSYM.createFromCode(GLFW.GLFW_KEY_R);
        jump.setBoundKey(shared);
        KeyBinding.updateKeysByCode();
        try {
            // One vanilla primary and two alternatives share the same physical key.
            bind(sneak.getId(), shared);
            bind(sprint.getId(), shared);
            Bindings.add(sneak.getId());
            check(!Bindings.set(sneak.getId(), 1, new Bindings.Chord(shared, 0)), "Same-action duplicate");
            Bindings.remove(sneak.getId(), 1);
            KeyBinding.setKeyPressed(shared, true);
            KeyBinding.onKeyPressed(shared);
            check(jump.isPressed() && sneak.isPressed() && sprint.isPressed(), "Three held actions");
            check(jump.wasPressed() && sneak.wasPressed() && sprint.wasPressed(), "Three press events");
            check(!jump.wasPressed() && !sneak.wasPressed() && !sprint.wasPressed(), "Duplicate events");
            Bindings.remove(sneak.getId(), 0);
            check(jump.isPressed() && sprint.isPressed(), "Removing one action affected another");
            KeyBinding.setKeyPressed(shared, false);
            check(!jump.isPressed() && !sprint.isPressed(), "Release shared key");
            Bindings.remove(sprint.getId(), 0);
        } finally {
            KeyBinding.setKeyPressed(shared, false);
            jump.setBoundKey(original);
            KeyBinding.updateKeysByCode();
        }

        // All three actions use the same mouse alternative.
        InputUtil.Key mouse = InputUtil.Type.MOUSE.createFromCode(4);
        bind(jump.getId(), mouse);
        bind(sneak.getId(), mouse);
        bind(sprint.getId(), mouse);
        Bindings.load();
        check(Bindings.keys(jump.getId()).getFirst().key().equals(mouse)
                && Bindings.keys(sneak.getId()).getFirst().key().equals(mouse)
                && Bindings.keys(sprint.getId()).getFirst().key().equals(mouse), "Shared keys persisted");
        KeyBinding.setKeyPressed(mouse, true);
        KeyBinding.onKeyPressed(mouse);
        check(jump.isPressed() && sneak.isPressed() && sprint.isPressed(), "Shared mouse hold");
        check(jump.wasPressed() && sneak.wasPressed() && sprint.wasPressed(), "Shared mouse press");
        check(!jump.wasPressed() && !sneak.wasPressed() && !sprint.wasPressed(), "Duplicate mouse events");
        KeyBinding.setKeyPressed(mouse, false);
        check(!jump.isPressed() && !sneak.isPressed() && !sprint.isPressed(), "Shared mouse release");
        Bindings.remove(jump.getId(), 0);
        Bindings.remove(sneak.getId(), 0);
        Bindings.remove(sprint.getId(), 0);
        check(((KeyBindingAccess) jump).doublebindings$boundKey().equals(original), "Primary preserved");
    }

    @Override
    public void onInitializeClient() {
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (++ticks != 100) return;
            String result = "FAIL";
            try {
                var config = FabricLoader.getInstance().getConfigDir().resolve("doublebindings.json");
                Files.createDirectories(config.getParent());
                Files.writeString(config, "{broken");
                Bindings.load();
                Bindings.setSettings(ModSettings.DEFAULTS);
                try (var backups = Files.list(config.getParent())) {
                    check(backups.anyMatch(p -> p.getFileName().toString().startsWith("doublebindings.json.invalid-")), "Invalid config backup");
                }
                Bindings.saveNow();
                Files.writeString(config, "{\"key.jump\":[\"KEYSYM:82\",\"MOUSE:3\"]}");
                Bindings.load();
                String jump = client.options.jumpKey.getId();
                check(Bindings.keys(jump).size() == 2, "V1 migration");
                Files.writeString(config, "{\"active\":\"Default\",\"profiles\":{\"Default\":{\"key.jump\":[{\"key\":\"key.keyboard.r\",\"modifiers\":2}]}}}");
                Bindings.load();
                check(Bindings.keys(jump).size() == 1 && Bindings.settings().enabled(), "V2 migration");
                Files.writeString(config, "{\"active\":\"Default\",\"profiles\":{\"Default\":{}}}");
                Bindings.load();
                sharedInputs(client.options.jumpKey, client.options.sneakKey, client.options.sprintKey);

                check(FabricLoader.getInstance().isModLoaded("modmenu"), "Mod Menu missing");
                Screen configScreen = new ModMenuIntegration().getModConfigScreenFactory().create(client.currentScreen);
                check(configScreen instanceof DashboardScreen, "Mod Menu dashboard factory");
                client.setScreen(configScreen);
                InputUtil.Key shared = InputUtil.Type.KEYSYM.createFromCode(GLFW.GLFW_KEY_R);
                bind(client.options.jumpKey.getId(), shared);
                bind(client.options.sneakKey.getId(), shared);
                var jumpChord = new Bindings.Chord(shared, 0);
                Bindings.setInfo(client.options.jumpKey.getId(), jumpChord, "Test jump", false);
                Bindings.load();
                check(!Bindings.info(client.options.jumpKey.getId(), jumpChord).enabled(), "Disabled persisted");
                var catalog = new BindingCatalog();
                check(catalog.total() == 2 && catalog.enabled() == 1 && catalog.disabled() == 1, "Catalog counts");
                check(catalog.query("Test jump", BindingCatalog.Filter.DISABLED, BindingCatalog.Sort.NAME).size() == 1,
                        "Search and filter");
                KeyBinding.setKeyPressed(shared, true);
                KeyBinding.onKeyPressed(shared);
                check(!client.options.jumpKey.isPressed() && !client.options.jumpKey.wasPressed(), "Disabled alternative");
                check(client.options.sneakKey.isPressed() && client.options.sneakKey.wasPressed(), "Other action unaffected");
                KeyBinding.setKeyPressed(shared, false);
                client.setScreen(new DashboardScreen(null));
                var search = client.currentScreen.children().stream()
                        .filter(e -> e instanceof net.minecraft.client.gui.widget.TextFieldWidget)
                        .map(e -> (net.minecraft.client.gui.widget.TextFieldWidget) e).findFirst().orElseThrow();
                search.setText("Test jump");
                var edit = client.currentScreen.children().stream().filter(e -> e instanceof ButtonWidget b
                        && b.getMessage().equals(DashboardScreen.label("edit")) && b.visible)
                        .map(e -> (ButtonWidget) e).findFirst().orElseThrow();
                edit.onPress(new KeyInput(257, 0, 0));
                check(client.currentScreen instanceof BindingDetailScreen, "Open binding editor");
                var detailButtons = client.currentScreen.children().stream().filter(e -> e instanceof ButtonWidget)
                        .map(e -> (ButtonWidget) e).toList();
                detailButtons.stream().filter(b -> b.getMessage().equals(DashboardScreen.label("disabled")))
                        .findFirst().orElseThrow().onPress(new KeyInput(257, 0, 0));
                detailButtons.stream().filter(b -> b.getMessage().equals(DashboardScreen.label("save")))
                        .findFirst().orElseThrow().onPress(new KeyInput(257, 0, 0));
                check(Bindings.info(client.options.jumpKey.getId(), jumpChord).enabled(), "Editor save");
                // Clear the search to select both rows.
                var allSearch = client.currentScreen.children().stream()
                        .filter(e -> e instanceof net.minecraft.client.gui.widget.TextFieldWidget)
                        .map(e -> (net.minecraft.client.gui.widget.TextFieldWidget) e).findFirst().orElseThrow();
                allSearch.setText("");
                selectRow(client.currentScreen);
                if (client.currentScreen.children().stream().noneMatch(e -> e instanceof ButtonWidget b && b.visible
                        && b.getMessage().getString().equals("□"))) {
                    client.currentScreen.children().stream().filter(e -> e instanceof ButtonWidget b && b.active
                            && b.getMessage().getString().equals("›")).map(e -> (ButtonWidget) e)
                            .findFirst().orElseThrow().onPress(new KeyInput(257, 0, 0));
                }
                selectRow(client.currentScreen);
                click(client.currentScreen, "disable_selected");
                check(!Bindings.info(client.options.jumpKey.getId(), jumpChord).enabled()
                        && !Bindings.info(client.options.sneakKey.getId(), jumpChord).enabled(), "Bulk disable");
                click(client.currentScreen, "undo");
                check(Bindings.info(client.options.jumpKey.getId(), jumpChord).enabled(), "Undo");
                click(client.currentScreen, "redo");
                check(!Bindings.info(client.options.jumpKey.getId(), jumpChord).enabled(), "Redo");
                click(client.currentScreen, "undo");
                selectRow(client.currentScreen);
                click(client.currentScreen, "delete_selected");
                click(client.currentScreen, "confirm_delete");
                click(client.currentScreen, "undo");
                check(Bindings.keys(client.options.jumpKey.getId()).contains(jumpChord)
                        && Bindings.keys(client.options.sneakKey.getId()).contains(jumpChord), "Delete and undo");
                click(client.currentScreen, "statistics");
                check(client.currentScreen instanceof StatisticsScreen, "Statistics screen");
                client.currentScreen.close();
                client.setScreen(new CreateBindingScreen(client.currentScreen));
                client.currentScreen.children().stream().filter(e -> e instanceof ButtonWidget b
                        && b.getMessage().equals(DashboardScreen.label("choose_key")))
                        .map(e -> (ButtonWidget) e).findFirst().orElseThrow().onPress(new KeyInput(257, 0, 0));
                client.currentScreen.keyPressed(new KeyInput(GLFW.GLFW_KEY_F8, 0, 0));
                var actionSearch = client.currentScreen.children().stream()
                        .filter(e -> e instanceof net.minecraft.client.gui.widget.TextFieldWidget)
                        .map(e -> (net.minecraft.client.gui.widget.TextFieldWidget) e).toList().getLast();
                actionSearch.setText(client.options.jumpKey.getId());
                selectRow(client.currentScreen);
                actionSearch.setText(client.options.sneakKey.getId());
                selectRow(client.currentScreen);
                click(client.currentScreen, "create_binding");
                var f8 = new Bindings.Chord(InputUtil.Type.KEYSYM.createFromCode(GLFW.GLFW_KEY_F8), 0);
                check(Bindings.keys(client.options.jumpKey.getId()).contains(f8)
                        && Bindings.keys(client.options.sneakKey.getId()).contains(f8), "Multi-action creation");
                Bindings.remove(client.options.jumpKey.getId(), 1);
                Bindings.remove(client.options.sneakKey.getId(), 1);
                check(Bindings.createProfile("Settings test"), "Profile copy");
                Bindings.setSettings(ModSettings.DEFAULTS.withMouse(false));
                check(Bindings.renameProfile("Settings test", "Renamed"), "Profile rename");
                Bindings.selectProfile("Default");
                check(Bindings.settings().mouse(), "Profile settings isolation");
                Bindings.setDefaultProfile("Renamed");
                Bindings.load();
                check(Bindings.profile().equals("Renamed") && !Bindings.settings().mouse(), "Default profile persistence");
                Bindings.deleteProfile("Renamed");
                Bindings.remove(client.options.jumpKey.getId(), 0);
                Bindings.remove(client.options.sneakKey.getId(), 0);
                client.setScreen(new ConfigScreen(null));
                press(client.currentScreen, "enabled", true);
                check(!Bindings.settings().enabled(), "Enable toggle");
                Bindings.load();
                check(!Bindings.settings().enabled(), "Settings persistence");
                press(client.currentScreen, "reset", false);
                press(client.currentScreen, "confirm_reset", false);
                check(Bindings.settings().equals(ModSettings.DEFAULTS), "Reset");
                press(client.currentScreen, "save", false);
                check(!Bindings.saveFailed() && !Bindings.needsRecovery(), "Manual save");
                var backup = config.resolveSibling("smoke-backup.json");
                Files.move(config, backup, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                try {
                    Files.createDirectory(config);
                    Files.writeString(config.resolve("occupied"), "test");
                    press(client.currentScreen, "save", false);
                    check(Bindings.saveFailed(), "Save failure feedback");
                } finally {
                    Files.deleteIfExists(config.resolve("occupied"));
                    Files.deleteIfExists(config);
                    Files.move(backup, config, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                }
                press(client.currentScreen, "save", false);
                check(!Bindings.saveFailed(), "Save retry");
                press(client.currentScreen, "keybindings", false);
                press(client.currentScreen, "keyboard", true);
                check(!Bindings.settings().keyboard(), "Keyboard toggle");
                press(client.currentScreen, "keyboard", true);
                press(client.currentScreen, "mouse", true);
                check(!Bindings.settings().mouse(), "Mouse toggle");
                press(client.currentScreen, "mouse", true);
                press(client.currentScreen, "about", false);

                client.setScreen(new KeybindsScreen(client.currentScreen, client.options));
                var field = KeybindsScreen.class.getDeclaredField("controlsList");
                field.setAccessible(true);
                ControlsListWidget list = (ControlsListWidget) field.get(client.currentScreen);
                var entry = list.children().stream().filter(e -> e instanceof Editor.PrimaryEntry p
                    && p.doublebindings$binding() == client.options.jumpKey).findFirst().orElseThrow();
                ((ButtonWidget) entry.children().getLast()).onPress(new KeyInput(257, 0, 0));
                client.currentScreen.keyPressed(new KeyInput(GLFW.GLFW_KEY_SPACE, 0, 0));
                check(Editor.capturing() && Editor.hasConflict(), "Primary conflict");
                client.currentScreen.keyPressed(new KeyInput(GLFW.GLFW_KEY_R, 0, GLFW.GLFW_MOD_CONTROL));
                check(!Editor.capturing() && list.children().stream().anyMatch(e -> e instanceof AlternativeEntry), "Capture");
                InputUtil.Key key = InputUtil.Type.KEYSYM.createFromCode(GLFW.GLFW_KEY_R);
                InputUtil.Key ctrl = InputUtil.Type.KEYSYM.createFromCode(GLFW.GLFW_KEY_LEFT_CONTROL);
                Bindings.add("key.sneak");
                int last = Bindings.keys("key.sneak").size() - 1;
                check(Bindings.set("key.sneak", last, new Bindings.Chord(key, GLFW.GLFW_MOD_CONTROL)), "Shared chord");
                Bindings.add("key.sneak");
                check(!Bindings.set("key.sneak", last + 1, new Bindings.Chord(key, GLFW.GLFW_MOD_CONTROL)), "Same-action duplicate");
                Bindings.remove("key.sneak", last + 1);
                Bindings.remove("key.sneak", last);

                Bindings.setSettings(ModSettings.DEFAULTS.withKeyboard(false));
                KeyBinding.setKeyPressed(ctrl, true);
                KeyBinding.setKeyPressed(key, true);
                KeyBinding.onKeyPressed(key);
                check(!client.options.jumpKey.isPressed() && !client.options.jumpKey.wasPressed(), "Keyboard disabled");
                KeyBinding.setKeyPressed(key, false);
                KeyBinding.setKeyPressed(ctrl, false);
                Bindings.setSettings(ModSettings.DEFAULTS);
                KeyBinding.setKeyPressed(key, true);
                KeyBinding.onKeyPressed(key);
                check(!client.options.jumpKey.isPressed() && !client.options.jumpKey.wasPressed(), "Missing modifier");
                KeyBinding.setKeyPressed(key, false);
                KeyBinding.setKeyPressed(ctrl, true);
                KeyBinding.setKeyPressed(key, true);
                KeyBinding.onKeyPressed(key);
                check(client.options.jumpKey.isPressed() && client.options.jumpKey.wasPressed(), "Chord dispatch");
                KeyBinding.setKeyPressed(ctrl, false);
                check(!client.options.jumpKey.isPressed(), "Modifier release");
                KeyBinding.setKeyPressed(key, false);

                check(Bindings.createProfile("Smoke"), "Profile creation");
                Bindings.remove(jump, 0);
                InputUtil.Key mouse = InputUtil.Type.MOUSE.createFromCode(3);
                Bindings.add(jump);
                Editor.begin(jump, 0);
                client.currentScreen.mouseClicked(new Click(0, 0, new MouseInput(3, 0)), false);
                Bindings.setSettings(ModSettings.DEFAULTS.withMouse(false));
                KeyBinding.setKeyPressed(mouse, true);
                KeyBinding.onKeyPressed(mouse);
                check(!client.options.jumpKey.isPressed() && !client.options.jumpKey.wasPressed(), "Mouse disabled");
                KeyBinding.setKeyPressed(mouse, false);
                Bindings.setSettings(ModSettings.DEFAULTS);
                KeyBinding.setKeyPressed(mouse, true);
                KeyBinding.onKeyPressed(mouse);
                check(client.options.jumpKey.isPressed() && client.options.jumpKey.wasPressed(), "Mouse dispatch");
                KeyBinding.setKeyPressed(mouse, false);
                Bindings.load();
                check(Bindings.profile().equals("Smoke") && Bindings.keys(jump).getFirst().key().equals(mouse), "Profile persistence");
                Bindings.selectProfile("Default");
                check(!Bindings.keys(jump).isEmpty(), "Profile copy isolation");
                Bindings.remove(jump, 0);
                Bindings.deleteProfile("Smoke");
                client.setScreen(new ProfileScreen(client.currentScreen, 0));
                String exported = Bindings.exportProfile();
                String beforeImport = Bindings.profile();
                check(!Bindings.importProfile("{broken"), "Invalid import rejected");
                check(Bindings.importProfile(exported), "Profile import");
                check(!Bindings.profile().equals(beforeImport), "Import does not overwrite");
                Bindings.deleteProfile(Bindings.profile());
                Bindings.selectProfile(beforeImport);
                com.doublebindings.CatalogChecks.run();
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
