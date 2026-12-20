package com.doublebindings;

import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.client.input.KeyInput;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

import java.util.*;

/** Creates alternatives for selected Minecraft actions without rebinding their primary keys. */
public final class CreateBindingScreen extends Screen {
    private final Screen parent;
    private final Set<String> selected = new LinkedHashSet<>();
    private List<KeyBinding> actions = List.of();
    private List<KeyBinding> filtered = List.of();
    private final List<ButtonWidget> rows = new ArrayList<>();
    private String search = "", name = "", message = "";
    private Bindings.Chord chord;
    private boolean capturing;
    private int page, capacity, left, panelWidth;
    private ButtonWidget previous, next, keyButton, create;

    public CreateBindingScreen(Screen parent) {
        super(DashboardScreen.label("create_binding"));
        this.parent = parent;
    }
    private ButtonWidget button(Text label, int x, int y, int w, ButtonWidget.PressAction action) {
        return addDrawableChild(ButtonWidget.builder(label, action).dimensions(x, y, w, 20).build());
    }
    private void update() {
        String term = search.strip().toLowerCase(Locale.ROOT);
        filtered = actions.stream().filter(a -> (Text.translatable(a.getId()).getString() + " " + a.getId())
                .toLowerCase(Locale.ROOT).contains(term)).toList();
        page = Math.min(page, Math.max(0, (filtered.size() - 1) / capacity));
        for (int i = 0; i < rows.size(); i++) {
            int index = page * capacity + i;
            ButtonWidget b = rows.get(i);
            b.visible = index < filtered.size();
            if (b.visible) {
                String id = filtered.get(index).getId();
                String title = (selected.contains(id) ? "✓ " : "□ ") + Text.translatable(id).getString();
                b.setMessage(Text.literal(textRenderer.trimToWidth(title, panelWidth - 12)));
            }
        }
        if (previous != null) previous.active = page > 0;
        if (next != null) next.active = (page + 1) * capacity < filtered.size();
        if (create != null) create.active = chord != null && !selected.isEmpty();
    }
    @Override protected void init() {
        rows.clear(); previous = next = create = null;
        panelWidth = Math.min(380, Math.max(120, width - 16));
        left = (width - panelWidth) / 2;
        capacity = Math.max(1, Math.min(7, (height - 160) / 22));
        if (client != null) {
            Map<String, KeyBinding> unique = new TreeMap<>();
            for (var key : client.options.allKeys) unique.putIfAbsent(key.getId(), key);
            actions = List.copyOf(unique.values());
        }
        TextFieldWidget nameField = new TextFieldWidget(textRenderer, left, 36, panelWidth, 20, DashboardScreen.label("name"));
        nameField.setPlaceholder(DashboardScreen.label("name")); nameField.setMaxLength(64); nameField.setText(name);
        nameField.setChangedListener(v -> name = v); addDrawableChild(nameField);
        keyButton = button(chord == null ? DashboardScreen.label("choose_key") : chord.display(), left, 60, panelWidth, b -> {
            capturing = true; b.setMessage(DashboardScreen.label("press_key"));
        });
        TextFieldWidget searchField = new TextFieldWidget(textRenderer, left, 86, panelWidth, 20, DashboardScreen.label("search_actions"));
        searchField.setPlaceholder(DashboardScreen.label("search_actions")); searchField.setText(search);
        searchField.setChangedListener(v -> { search = v; page = 0; update(); }); addDrawableChild(searchField);
        for (int i = 0; i < capacity; i++) {
            final int slot = i;
            rows.add(button(Text.empty(), left, 110 + i * 22, panelWidth, b -> {
                int index = page * capacity + slot;
                if (index >= filtered.size()) return;
                String id = filtered.get(index).getId();
                if (!selected.remove(id)) selected.add(id);
                update();
            }));
        }
        int nav = 112 + capacity * 22;
        previous = button(Text.literal("‹"), left, nav, 28, b -> { page--; update(); });
        next = button(Text.literal("›"), left + panelWidth - 28, nav, 28, b -> { page++; update(); });
        int half = (panelWidth - 4) / 2;
        create = button(DashboardScreen.label("create_binding"), left, height - 24, half, b -> create());
        button(Text.translatable("gui.cancel"), left + half + 4, height - 24, half, b -> close());
        update();
    }
    private void create() {
        if (chord == null || selected.isEmpty()) return;
        for (String id : selected) {
            if (Bindings.isOwnPrimary(id, chord.key()) || Bindings.keys(id).contains(chord)) {
                message = DashboardScreen.label("invalid_key").getString(); return;
            }
        }
        EditHistory.change(() -> {
            for (String id : selected) {
                Bindings.add(id);
                int index = Bindings.keys(id).size() - 1;
                if (Bindings.set(id, index, chord)) Bindings.setInfo(id, chord, name, true);
                else Bindings.remove(id, index);
            }
        });
        close();
    }
    private void capture(InputUtil.Key key, int modifiers) {
        chord = new Bindings.Chord(key, modifiers); capturing = false;
        keyButton.setMessage(chord.display()); message = ""; update();
    }
    @Override public boolean keyPressed(KeyInput input) {
        if (!capturing) return super.keyPressed(input);
        if (input.key() == GLFW.GLFW_KEY_ESCAPE) {
            capturing = false;
            keyButton.setMessage(chord == null ? DashboardScreen.label("choose_key") : chord.display());
        } else capture(InputUtil.fromKeyCode(input), input.modifiers());
        return true;
    }
    @Override public boolean mouseClicked(Click click, boolean doubled) {
        if (!capturing) return super.mouseClicked(click, doubled);
        capture(InputUtil.Type.MOUSE.createFromCode(click.button()), click.modifiers()); return true;
    }
    @Override public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        context.drawCenteredTextWithShadow(textRenderer, title, width / 2, 8, 0xffeef3ff);
        context.drawCenteredTextWithShadow(textRenderer, Text.literal(message), width / 2, 20, 0xffffaa55);
        int nav = 120 + capacity * 22;
        context.drawCenteredTextWithShadow(textRenderer, Text.literal((page + 1) + " / "
                + Math.max(1, (filtered.size() + capacity - 1) / capacity) + "   ·   " + selected.size()),
                width / 2, nav, 0xffaab9cf);
        super.render(context, mouseX, mouseY, delta);
    }
    @Override public void close() { if (client != null) client.setScreen(parent); }
}
