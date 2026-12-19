package com.doublebindings;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.option.KeybindsScreen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;

public final class ConfigScreen extends Screen {
    public enum Tab { GENERAL, KEYBINDINGS, ABOUT }

    private final Screen parent;
    private final Tab tab;
    private boolean confirmReset;
    private ButtonWidget reset;

    public ConfigScreen(Screen parent) { this(parent, Tab.GENERAL); }

    private ConfigScreen(Screen parent, Tab tab) {
        super(Text.translatable("doublebindings.config.title"));
        this.parent = parent;
        this.tab = tab;
    }

    private static Text label(String key) { return Text.translatable("doublebindings.config." + key); }

    private static Text toggle(String key, boolean value) {
        return Text.translatable("doublebindings.config.toggle", label(key),
                Text.translatable(value ? "options.on" : "options.off"));
    }

    private void navigate(Tab next) {
        if (client != null) client.setScreen(new ConfigScreen(parent, next));
    }

    private ButtonWidget button(Text text, int x, int y, int width, ButtonWidget.PressAction action) {
        return addDrawableChild(ButtonWidget.builder(text, action).dimensions(x, y, width, 20).build());
    }

    @Override
    protected void init() {
        int left = width / 2 - 150;
        int top = Math.max(42, height / 2 - 92);
        Tab[] tabs = Tab.values();
        for (int i = 0; i < tabs.length; i++) {
            Tab target = tabs[i];
            ButtonWidget widget = button(label(target.name().toLowerCase(java.util.Locale.ROOT)),
                    left + i * 102, top, 96, b -> navigate(target));
            widget.active = target != tab;
        }
        int row = top + 36;
        ModSettings settings = Bindings.settings();
        switch (tab) {
            case GENERAL -> {
                button(toggle("enabled", settings.enabled()), left, row, 300, b -> {
                    ModSettings next = Bindings.settings().withEnabled(!Bindings.settings().enabled());
                    Bindings.setSettings(next);
                    b.setMessage(toggle("enabled", next.enabled()));
                });
                reset = button(label("reset"), left, row + 26, 300, b -> {
                    if (!confirmReset) {
                        confirmReset = true;
                        b.setMessage(label("confirm_reset"));
                    } else {
                        Bindings.setSettings(ModSettings.DEFAULTS);
                        confirmReset = false;
                        // Recreate the screen to refresh all toggle labels.
                        navigate(Tab.GENERAL);
                    }
                });
            }
            case KEYBINDINGS -> {
                button(label("manage"), left, row, 300, b -> {
                    if (client != null) client.setScreen(new KeybindsScreen(this, client.options));
                });
                button(label("profiles"), left, row + 26, 300, b -> {
                    if (client != null) client.setScreen(new ProfileScreen(this, 0));
                });
                button(toggle("keyboard", settings.keyboard()), left, row + 52, 300, b -> {
                    ModSettings next = Bindings.settings().withKeyboard(!Bindings.settings().keyboard());
                    Bindings.setSettings(next);
                    b.setMessage(toggle("keyboard", next.keyboard()));
                });
                button(toggle("mouse", settings.mouse()), left, row + 78, 300, b -> {
                    ModSettings next = Bindings.settings().withMouse(!Bindings.settings().mouse());
                    Bindings.setSettings(next);
                    b.setMessage(toggle("mouse", next.mouse()));
                });
            }
            case ABOUT -> { }
        }
        button(Text.translatable("gui.done"), width / 2 - 75,
                Math.min(height - 24, row + 112), 150, b -> close());
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        super.render(context, mouseX, mouseY, delta);
        context.drawCenteredTextWithShadow(textRenderer, title, width / 2, 12, 0xffffffff);
        if (tab == Tab.ABOUT) {
            int y = Math.max(42, height / 2 - 92) + 40;
            String version = net.fabricmc.loader.api.FabricLoader.getInstance()
                    .getModContainer("doublebindings").map(c -> c.getMetadata().getVersion().getFriendlyString())
                    .orElse("3.1.0");
            context.drawCenteredTextWithShadow(textRenderer, label("version").copy().append(" " + version),
                    width / 2, y, 0xffffffff);
            context.drawCenteredTextWithShadow(textRenderer, label("minecraft").copy().append(" 1.21.11"),
                    width / 2, y + 20, 0xffcccccc);
            context.drawCenteredTextWithShadow(textRenderer, label("author").copy().append(" Laurinatork"),
                    width / 2, y + 40, 0xffcccccc);
            context.drawCenteredTextWithShadow(textRenderer, label("description"), width / 2, y + 60, 0xffcccccc);
        }
    }

    @Override
    public void close() {
        if (client != null) client.setScreen(parent);
    }
}
