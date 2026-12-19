package com.doublebindings;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.Element;
import net.minecraft.client.gui.Selectable;
import net.minecraft.client.gui.screen.option.ControlsListWidget;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.util.InputUtil;
import net.minecraft.text.Text;

import java.util.List;

public final class AlternativeEntry extends ControlsListWidget.Entry {
    private final String id;
    private final int index;
    private final ButtonWidget edit;
    private final ButtonWidget remove;

    public AlternativeEntry(ControlsListWidget list, String id, int index) {
        this.id = id;
        this.index = index;
        edit = ButtonWidget.builder(Text.empty(), button -> {
            Editor.begin(id, index);
            update();
        }).dimensions(0, 0, 75, 20).build();
        remove = ButtonWidget.builder(Text.literal("−"), button -> {
            Editor.cancel();
            Bindings.remove(id, index);
            Editor.rebuild(list);
        }).dimensions(0, 0, 50, 20).build();
        update();
    }

    @Override
    public void update() {
        List<Bindings.Chord> keys = Bindings.keys(id);
        if (index >= keys.size()) return;
        boolean primaryConflict = Bindings.isOwnPrimary(id, keys.get(index).key());
        boolean selected = Editor.selected(id, index);
        String hint = selected && Editor.hasConflict() ? "doublebindings.in_use"
                : primaryConflict ? "doublebindings.primary_conflict" : null;
        edit.setTooltip(hint == null ? null : net.minecraft.client.gui.tooltip.Tooltip.of(Text.translatable(hint)));
        edit.setMessage(selected ? Text.literal(Editor.hasConflict() ? "! ..." : "> ... <")
                : primaryConflict ? keys.get(index).display().copy().formatted(net.minecraft.util.Formatting.RED)
                : keys.get(index).display());
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, boolean hovered, float delta) {
        update();
        int right = getContentRightEnd();
        int y = getContentY() - 2;
        remove.setPosition(right - 50, y);
        edit.setPosition(right - 130, y);
        remove.render(context, mouseX, mouseY, delta);
        edit.render(context, mouseX, mouseY, delta);
        context.drawTextWithShadow(MinecraftClient.getInstance().textRenderer,
                Text.translatable("doublebindings.alternative", index + 1),
                getContentX() + 10, getContentMiddleY() - 4, 0xffaaaaaa);
    }

    @Override
    public List<? extends Element> children() { return List.of(edit, remove); }

    @Override
    public List<? extends Selectable> selectableChildren() { return List.of(edit, remove); }
}
