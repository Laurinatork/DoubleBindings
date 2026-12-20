package com.doublebindings;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;

import java.util.List;

public final class ProfileScreen extends Screen {
    private final Screen parent;
    private final int page;
    private TextFieldWidget name;
    private String pendingDelete;
    private Text feedback = Text.empty();

    public ProfileScreen(Screen parent, int page) {
        super(Text.translatable("doublebindings.profiles"));
        this.parent = parent;
        this.page = page;
    }

    private void reopen(int next) {
        if (client != null) client.setScreen(new ProfileScreen(parent, next));
    }

    @Override
    protected void init() {
        int left = width / 2 - 150;
        int top = Math.max(34, height / 2 - 100);
        name = new TextFieldWidget(textRenderer, left, top, 210, 20,
                Text.translatable("doublebindings.profile_name"));
        name.setMaxLength(32);
        addDrawableChild(name);
        addDrawableChild(ButtonWidget.builder(Text.translatable("doublebindings.create"), button -> {
            if (Bindings.createProfile(name.getText())) reopen(0);
            else feedback = Text.translatable("doublebindings.invalid_name");
        }).dimensions(left + 216, top, 84, 20).build());

        addDrawableChild(ButtonWidget.builder(Text.translatable("doublebindings.v4.rename_active"), button -> {
            if (Bindings.renameProfile(Bindings.profile(), name.getText())) reopen(0);
            else feedback = Text.translatable("doublebindings.invalid_name");
        }).dimensions(left, top + 24, 148, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.translatable("doublebindings.v4.make_default"), button -> {
            Bindings.setDefaultProfile(Bindings.profile());
            reopen(page);
        }).dimensions(left + 152, top + 24, 148, 20).build());

        addDrawableChild(ButtonWidget.builder(Text.translatable("doublebindings.v4.export"), button -> {
            if (client != null) {
                client.keyboard.setClipboard(Bindings.exportProfile());
                feedback = Text.translatable("doublebindings.v4.exported");
            }
        }).dimensions(left, top + 48, 148, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.translatable("doublebindings.v4.import"), button -> {
            if (client != null) {
                if (Bindings.importProfile(client.keyboard.getClipboard())) reopen(0);
                else feedback = Text.translatable("doublebindings.v4.import_failed");
            }
        }).dimensions(left + 152, top + 48, 148, 20).build());

        List<String> profiles = Bindings.profiles();
        int pageSize = Math.max(1, Math.min(5, (height - top - 140) / 24));
        int start = Math.min(page * pageSize, Math.max(0, profiles.size() - 1));
        for (int i = start; i < Math.min(start + pageSize, profiles.size()); i++) {
            String item = profiles.get(i);
            int y = top + 76 + (i - start) * 24;
            String label = (item.equals(Bindings.profile()) ? "✓ " : "") + item + (item.equals(Bindings.defaultProfile()) ? " ★" : "");
            addDrawableChild(ButtonWidget.builder(Text.literal(label), button -> {
                Bindings.selectProfile(item);
                reopen(page);
            }).dimensions(left, y, 222, 20).build());
            ButtonWidget delete = ButtonWidget.builder(
                    Text.translatable(item.equals(pendingDelete) ? "doublebindings.confirm" : "doublebindings.delete"),
                    button -> {
                        if (item.equals(pendingDelete)) {
                            Bindings.deleteProfile(item);
                            reopen(0);
                        } else {
                            pendingDelete = item;
                            button.setMessage(Text.translatable("doublebindings.confirm"));
                        }
                    }).dimensions(left + 228, y, 72, 20).build();
            delete.active = profiles.size() > 1;
            addDrawableChild(delete);
        }
        int bottom = top + 80 + Math.min(pageSize, profiles.size() - start) * 24;
        ButtonWidget previous = ButtonWidget.builder(Text.literal("‹"), button -> reopen(page - 1))
                .dimensions(left, bottom, 28, 20).build();
        previous.active = page > 0;
        addDrawableChild(previous);
        ButtonWidget next = ButtonWidget.builder(Text.literal("›"), button -> reopen(page + 1))
                .dimensions(left + 272, bottom, 28, 20).build();
        next.active = start + pageSize < profiles.size();
        addDrawableChild(next);
        addDrawableChild(ButtonWidget.builder(Text.translatable("gui.done"), button -> close())
                .dimensions(width / 2 - 75, Math.min(height - 24, bottom + 26), 150, 20).build());
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        super.render(context, mouseX, mouseY, delta);
        context.drawCenteredTextWithShadow(textRenderer, title, width / 2, 12, 0xffffffff);
        context.drawCenteredTextWithShadow(textRenderer, feedback, width / 2, 23, 0xffffaa55);
    }

    @Override
    public void close() {
        if (client != null) client.setScreen(parent);
    }
}
