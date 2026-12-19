package com.doublebindings;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.option.KeybindsScreen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;

import java.util.Locale;

public final class ConfigScreen extends Screen {
    public enum Tab { GENERAL, KEYBINDINGS, ABOUT }

    private final Screen parent;
    private final Tab tab;
    private boolean confirmReset;
    private boolean saved;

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
        int panelWidth = Math.min(320, Math.max(120, width - 16));
        int left = (width - panelWidth) / 2;
        int top = 36;
        int tabWidth = (panelWidth - 8) / 3;
        for (Tab target : Tab.values()) {
            ButtonWidget widget = button(label(target.name().toLowerCase(Locale.ROOT)),
                    left + target.ordinal() * (tabWidth + 4), top, tabWidth, b -> navigate(target));
            widget.active = target != tab;
        }
        int row = top + 28;
        ModSettings settings = Bindings.settings();
        switch (tab) {
            case GENERAL -> {
                button(toggle("enabled", settings.enabled()), left, row, panelWidth, b -> {
                    ModSettings next = Bindings.settings().withEnabled(!Bindings.settings().enabled());
                    Bindings.setSettings(next);
                    saved = false;
                    b.setMessage(toggle("enabled", next.enabled()));
                });
                button(label("reset"), left, row + 24, panelWidth, b -> {
                    if (!confirmReset) {
                        confirmReset = true;
                        b.setMessage(label("confirm_reset"));
                    } else {
                        Bindings.setSettings(ModSettings.DEFAULTS);
                        navigate(Tab.GENERAL);
                    }
                });
                button(label("save"), left, row + 48, panelWidth, b -> {
                    saved = Bindings.saveNow();
                });
            }
            case KEYBINDINGS -> {
                button(label("manage"), left, row, panelWidth, b -> {
                    if (client != null) client.setScreen(new KeybindsScreen(this, client.options));
                });
                button(label("profiles"), left, row + 24, panelWidth, b -> {
                    if (client != null) client.setScreen(new ProfileScreen(this, 0));
                });
                button(toggle("keyboard", settings.keyboard()), left, row + 48, panelWidth, b -> {
                    ModSettings next = Bindings.settings().withKeyboard(!Bindings.settings().keyboard());
                    Bindings.setSettings(next);
                    saved = false;
                    b.setMessage(toggle("keyboard", next.keyboard()));
                });
                button(toggle("mouse", settings.mouse()), left, row + 72, panelWidth, b -> {
                    ModSettings next = Bindings.settings().withMouse(!Bindings.settings().mouse());
                    Bindings.setSettings(next);
                    saved = false;
                    b.setMessage(toggle("mouse", next.mouse()));
                });
            }
            case ABOUT -> { }
        }
        button(Text.translatable("gui.done"), width / 2 - 75, height - 24, 150, b -> close());
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        super.render(context, mouseX, mouseY, delta);
        context.drawCenteredTextWithShadow(textRenderer, title, width / 2, 8, 0xffffffff);
        if (Bindings.saveFailed()) {
            context.drawCenteredTextWithShadow(textRenderer, label("save_failed"), width / 2, 20, 0xffff7777);
        } else if (Bindings.needsRecovery()) {
            context.drawCenteredTextWithShadow(textRenderer, label("recovery"), width / 2, 20, 0xffffaa55);
        } else if (saved) {
            context.drawCenteredTextWithShadow(textRenderer, label("saved"), width / 2, 20, 0xff88dd99);
        }
        if (tab == Tab.ABOUT) {
            int y = 72;
            String version = net.fabricmc.loader.api.FabricLoader.getInstance()
                    .getModContainer("doublebindings").map(c -> c.getMetadata().getVersion().getFriendlyString())
                    .orElse("3.1.1");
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
