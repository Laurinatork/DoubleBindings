package com.doublebindings;

import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.client.input.KeyInput;
import net.minecraft.client.util.InputUtil;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

/** Edits an alternative without changing the vanilla primary key. */
public final class BindingDetailScreen extends Screen {
    private final Screen parent;
    private final Bindings.Entry entry;
    private final boolean duplicate;
    private Bindings.Chord chord;
    private boolean enabled, capturing, confirming;
    private String message = "";
    private TextFieldWidget name;
    private ButtonWidget keyButton;

    public BindingDetailScreen(Screen parent, Bindings.Entry entry) { this(parent, entry, false); }
    private BindingDetailScreen(Screen parent, Bindings.Entry entry, boolean duplicate) {
        super(DashboardScreen.label(duplicate ? "duplicate" : "edit"));
        this.parent = parent;
        this.entry = entry;
        this.duplicate = duplicate;
        chord = entry.chord();
        enabled = entry.info().enabled();
    }

    private ButtonWidget button(Text label, int x, int y, int w, ButtonWidget.PressAction action) {
        return addDrawableChild(ButtonWidget.builder(label, action).dimensions(x, y, w, 20).build());
    }
    private Text state() { return DashboardScreen.label(enabled ? "enabled" : "disabled"); }
    @Override protected void init() {
        int w = Math.min(320, Math.max(120, width - 16));
        int x = (width - w) / 2;
        name = new TextFieldWidget(textRenderer, x, 52, w, 20, DashboardScreen.label("name"));
        name.setMaxLength(64);
        name.setPlaceholder(DashboardScreen.label("name"));
        name.setText(entry.info().name());
        addDrawableChild(name);
        keyButton = button(chord.display(), x, 78, w, b -> {
            capturing = true;
            b.setMessage(DashboardScreen.label("press_key"));
        });
        button(state(), x, 104, w, b -> { enabled = !enabled; b.setMessage(state()); });
        button(DashboardScreen.label("save"), x, 136, w, b -> save());
        int half = (w - 4) / 2;
        if (!duplicate) {
            button(DashboardScreen.label("duplicate"), x, 162, half, b -> {
                if (client != null) client.setScreen(new BindingDetailScreen(parent, entry, true));
            });
            button(DashboardScreen.label("delete"), x + half + 4, 162, half, b -> {
                if (!confirming) { confirming = true; b.setMessage(DashboardScreen.label("confirm_delete")); }
                else { EditHistory.change(() -> Bindings.remove(entry.action(), entry.index())); close(); }
            });
        }
        button(Text.translatable("gui.cancel"), x, Math.min(height - 24, 192), w, b -> close());
    }
    private void save() {
        boolean[] saved = {false};
        EditHistory.change(() -> {
            int index = entry.index();
            if (duplicate) {
                Bindings.add(entry.action());
                index = Bindings.keys(entry.action()).size() - 1;
            }
            if (!Bindings.set(entry.action(), index, chord)) {
                if (duplicate) Bindings.remove(entry.action(), index);
                return;
            }
            Bindings.setInfo(entry.action(), chord, name.getText(), enabled);
            saved[0] = true;
        });
        if (saved[0]) close();
        else message = DashboardScreen.label("invalid_key").getString();
    }
    private void captured(InputUtil.Key key, int modifiers) {
        chord = new Bindings.Chord(key, modifiers);
        capturing = false;
        keyButton.setMessage(chord.display());
        message = "";
    }
    @Override public boolean keyPressed(KeyInput input) {
        if (!capturing) return super.keyPressed(input);
        if (input.key() == GLFW.GLFW_KEY_ESCAPE) {
            capturing = false; keyButton.setMessage(chord.display());
        } else captured(InputUtil.fromKeyCode(input), input.modifiers());
        return true;
    }
    @Override public boolean mouseClicked(Click click, boolean doubled) {
        if (!capturing) return super.mouseClicked(click, doubled);
        captured(InputUtil.Type.MOUSE.createFromCode(click.button()), click.modifiers());
        return true;
    }
    @Override public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        super.render(context, mouseX, mouseY, delta);
        context.drawCenteredTextWithShadow(textRenderer, title, width / 2, 12, 0xffeef3ff);
        context.drawCenteredTextWithShadow(textRenderer,
                Text.translatable(entry.action()), width / 2, 29, 0xffaab9cf);
        context.drawCenteredTextWithShadow(textRenderer, Text.literal(message), width / 2, 40, 0xffffaa55);
    }
    @Override public void close() { if (client != null) client.setScreen(parent); }
}
