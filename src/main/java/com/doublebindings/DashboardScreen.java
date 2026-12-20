package com.doublebindings;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.tooltip.Tooltip;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;

import java.util.*;

/** Paginated management view. Catalog and filtering are updated outside rendering. */
public final class DashboardScreen extends Screen {
    private final Screen parent;
    private BindingCatalog catalog;
    private BindingCatalog.Filter filter = BindingCatalog.Filter.ALL;
    private BindingCatalog.Sort sort = BindingCatalog.Sort.NAME;
    private List<BindingCatalog.Row> results = List.of();
    private final List<ButtonWidget> editButtons = new ArrayList<>(), selectButtons = new ArrayList<>();
    private final Set<Bindings.Entry> selected = new LinkedHashSet<>();
    private String query = "";
    private int page, capacity, left, panelWidth, firstRow;
    private boolean confirmBulk;
    private ButtonWidget previous, next, undo, redo, deleteSelected, disableSelected;

    public DashboardScreen(Screen parent) {
        super(Text.literal("DoubleBindings"));
        this.parent = parent;
    }

    private ButtonWidget button(Text label, int x, int y, int w, ButtonWidget.PressAction action) {
        return addDrawableChild(ButtonWidget.builder(label, action).dimensions(x, y, w, 20).build());
    }
    public static Text label(String key) { return Text.translatable("doublebindings.v4." + key); }
    private void refresh() {
        catalog = new BindingCatalog();
        queryResults();
    }
    private void queryResults() {
        results = catalog.query(query, filter, sort);
        page = Math.min(page, Math.max(0, (results.size() - 1) / capacity));
        for (int i = 0; i < editButtons.size(); i++) {
            int index = page * capacity + i;
            boolean visible = index < results.size();
            editButtons.get(i).visible = selectButtons.get(i).visible = visible;
            editButtons.get(i).active = selectButtons.get(i).active = visible;
            if (visible) selectButtons.get(i).setMessage(Text.literal(selected.contains(results.get(index).entry()) ? "✓" : "□"));
        }
        if (previous != null) previous.active = page > 0;
        if (next != null) next.active = (page + 1) * capacity < results.size();
        if (undo != null) undo.active = EditHistory.canUndo();
        if (redo != null) redo.active = EditHistory.canRedo();
        if (deleteSelected != null) {
            deleteSelected.active = disableSelected.active = !selected.isEmpty();
            deleteSelected.setMessage(label(confirmBulk ? "confirm_delete" : "delete_selected"));
        }
    }
    private Text filterLabel() { return label("filter_" + filter.name().toLowerCase(Locale.ROOT)); }
    private Text sortLabel() { return label("sort_" + sort.name().toLowerCase(Locale.ROOT)); }

    private void bulk(boolean delete) {
        if (selected.isEmpty()) return;
        if (delete && !confirmBulk) { confirmBulk = true; queryResults(); return; }
        List<Bindings.Entry> entries = new ArrayList<>(selected);
        entries.sort(Comparator.comparing(Bindings.Entry::action).thenComparing(
                Comparator.comparingInt(Bindings.Entry::index).reversed()));
        EditHistory.change(() -> {
            for (var entry : entries) {
                if (delete) Bindings.remove(entry.action(), entry.index());
                else Bindings.setInfo(entry.action(), entry.chord(), entry.info().name(), false);
            }
        });
        selected.clear(); confirmBulk = false; refresh();
    }
    @Override protected void init() {
        editButtons.clear(); selectButtons.clear(); selected.clear(); confirmBulk = false;
        previous = next = undo = redo = deleteSelected = disableSelected = null;
        panelWidth = Math.min(520, Math.max(120, width - 16));
        left = (width - panelWidth) / 2;
        capacity = Math.max(1, Math.min(7, (height - 178) / 34));
        firstRow = 86;
        int half = (panelWidth - 4) / 2;
        TextFieldWidget search = new TextFieldWidget(textRenderer, left, 52, half, 20, label("search"));
        search.setPlaceholder(label("search")); search.setMaxLength(100); search.setText(query);
        search.setChangedListener(value -> { query = value; page = 0; queryResults(); });
        addDrawableChild(search);
        button(filterLabel(), left + half + 4, 52, (half - 4) / 2, b -> {
            var values = BindingCatalog.Filter.values();
            filter = values[(filter.ordinal() + 1) % values.length];
            b.setMessage(filterLabel()); page = 0; queryResults();
        }).setTooltip(Tooltip.of(label("filter_tip")));
        button(sortLabel(), left + half + 8 + (half - 4) / 2, 52, (half - 4) / 2, b -> {
            var values = BindingCatalog.Sort.values();
            sort = values[(sort.ordinal() + 1) % values.length];
            b.setMessage(sortLabel()); page = 0; queryResults();
        }).setTooltip(Tooltip.of(label("sort_tip")));
        for (int i = 0; i < capacity; i++) {
            final int slot = i;
            int y = firstRow + i * 34 + 5;
            selectButtons.add(button(Text.literal("□"), left + 4, y, 22, b -> {
                int index = page * capacity + slot;
                if (index >= results.size()) return;
                var entry = results.get(index).entry();
                if (!selected.remove(entry)) selected.add(entry);
                confirmBulk = false; queryResults();
            }));
            editButtons.add(button(label("edit"), left + panelWidth - 62, y, 58, b -> {
                int index = page * capacity + slot;
                if (index < results.size() && client != null)
                    client.setScreen(new BindingDetailScreen(this, results.get(index).entry()));
            }));
        }
        int nav = firstRow + capacity * 34 + 2;
        previous = button(Text.literal("‹"), left, nav, 26, b -> { page--; queryResults(); });
        undo = button(label("undo"), left + 30, nav, 42, b -> { EditHistory.undo(); selected.clear(); refresh(); });
        redo = button(label("redo"), left + 76, nav, 42, b -> { EditHistory.redo(); selected.clear(); refresh(); });
        next = button(Text.literal("›"), left + panelWidth - 26, nav, 26, b -> { page++; queryResults(); });
        int third = (panelWidth - 8) / 3;
        disableSelected = button(label("disable_selected"), left, height - 48, third, b -> bulk(false));
        deleteSelected = button(label("delete_selected"), left + third + 4, height - 48, third, b -> bulk(true));
        button(label("statistics"), left + 2 * (third + 4), height - 48, third, b -> {
            if (client != null) client.setScreen(new StatisticsScreen(this));
        });
        button(label("create_binding"), left, height - 24, third, b -> {
            if (client != null) client.setScreen(new CreateBindingScreen(this));
        });
        button(label("profiles"), left + third + 4, height - 24, third, b -> {
            if (client != null) client.setScreen(new ProfileScreen(this, 0));
        });
        button(label("settings"), left + 2 * (third + 4), height - 24, third, b -> {
            if (client != null) client.setScreen(new ConfigScreen(this));
        });
        refresh();
    }

    private static void card(DrawContext context, int x, int y, int w, int h, int color) {
        context.fill(x + 2, y, x + w - 2, y + h, color);
        context.fill(x + 1, y + 1, x + 2, y + h - 1, color);
        context.fill(x + w - 2, y + 1, x + w - 1, y + h - 1, color);
        context.fill(x, y + 2, x + 1, y + h - 2, color);
        context.fill(x + w - 1, y + 2, x + w, y + h - 2, color);
    }
    @Override public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        context.drawCenteredTextWithShadow(textRenderer, title, width / 2, 8, 0xffeef3ff);
        context.drawCenteredTextWithShadow(textRenderer, label("subtitle"), width / 2, 20, 0xffaab9cf);
        String stats = Text.translatable("doublebindings.v4.summary", catalog.enabled(), catalog.disabled(), catalog.shared()).getString();
        context.drawCenteredTextWithShadow(textRenderer, textRenderer.trimToWidth(stats, panelWidth), width / 2, 34, 0xffbdd4f2);
        for (int i = 0; i < capacity; i++) {
            int index = page * capacity + i;
            if (index >= results.size()) break;
            var row = results.get(index);
            int y = firstRow + i * 34;
            boolean hover = mouseX >= left && mouseX < left + panelWidth && mouseY >= y && mouseY < y + 32;
            card(context, left, y, panelWidth, 32, hover ? 0xe0293548 : 0xd01d2635);
            context.fill(left, y, left + 2, y + 32, row.entry().info().enabled() ? 0xff6faaff : 0xff707988);
            int available = panelWidth - 96;
            String name = row.name() + "  ·  " + row.keyName();
            context.drawTextWithShadow(textRenderer, textRenderer.trimToWidth(name, available), left + 30, y + 4, 0xffeeeeff);
            String detail = row.actionName() + (row.shared() ? "  ·  " + label("shared").getString() : "");
            context.drawTextWithShadow(textRenderer, textRenderer.trimToWidth(detail, available), left + 30, y + 17, 0xffaab9cf);
        }
        if (results.isEmpty())
            context.drawCenteredTextWithShadow(textRenderer, label("empty"), width / 2, firstRow + 8, 0xffaab9cf);
        int nav = firstRow + capacity * 34 + 8;
        context.drawTextWithShadow(textRenderer, Text.literal((page + 1) + " / " + Math.max(1, (results.size() + capacity - 1) / capacity)),
                left + 124, nav, 0xffaab9cf);
        super.render(context, mouseX, mouseY, delta);
    }
    @Override public void close() { if (client != null) client.setScreen(parent); }
}
