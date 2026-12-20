package com.doublebindings;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;

import java.util.List;

public final class StatisticsScreen extends Screen {
    private final Screen parent;
    private BindingCatalog catalog;

    public StatisticsScreen(Screen parent) {
        super(DashboardScreen.label("statistics"));
        this.parent = parent;
    }
    @Override protected void init() {
        catalog = new BindingCatalog();
        addDrawableChild(ButtonWidget.builder(Text.translatable("gui.done"), b -> close())
                .dimensions(width / 2 - 75, height - 24, 150, 20).build());
    }
    @Override public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        context.drawCenteredTextWithShadow(textRenderer, title, width / 2, 12, 0xffeef3ff);
        context.drawCenteredTextWithShadow(textRenderer, Text.literal(Bindings.profile()), width / 2, 26, 0xffaab9cf);
        List<Text> lines = List.of(
                line("total", catalog.total()), line("enabled", catalog.enabled()),
                line("disabled", catalog.disabled()), line("keys", catalog.keys()),
                line("shared", catalog.shared()), line("actions", catalog.actions()));
        int w = Math.min(300, width - 16), x = (width - w) / 2;
        int step = Math.max(12, Math.min(24, (height - 72) / lines.size()));
        for (int i = 0; i < lines.size(); i++) {
            int y = 44 + i * step;
            context.fill(x, y, x + w, y + step - 2, 0xd01d2635);
            context.drawTextWithShadow(textRenderer, lines.get(i), x + 8, y + 2, 0xffeeeeff);
        }
        super.render(context, mouseX, mouseY, delta);
    }
    private Text line(String label, int value) {
        return DashboardScreen.label(label).copy().append("  ·  " + value);
    }
    @Override public void close() { if (client != null) client.setScreen(parent); }
}
