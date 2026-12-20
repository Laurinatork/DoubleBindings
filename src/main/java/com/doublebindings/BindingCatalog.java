package com.doublebindings;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.text.Text;
import com.doublebindings.mixin.KeyBindingAccess;

import java.util.*;

/** A snapshot for the management screen. Rebuilt on edits or search changes only. */
public final class BindingCatalog {
    public enum Filter { ALL, ENABLED, DISABLED, SHARED }
    public enum Sort { NAME, KEY, CREATED }
    public record Row(Bindings.Entry entry, String actionName, String name, String keyName, boolean shared) {}

    private final List<Row> rows;
    private final int enabled;
    private final int shared;
    private final int keys;

    public BindingCatalog() {
        List<Bindings.Entry> entries = Bindings.entries();
        Map<Bindings.Chord, Set<String>> owners = new HashMap<>();
        Set<InputUtil.Key> distinct = new HashSet<>();
        for (var entry : entries) {
            distinct.add(entry.chord().key());
            owners.computeIfAbsent(entry.chord(), ignored -> new HashSet<>()).add(entry.action());
        }
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.options != null) {
            for (KeyBinding binding : client.options.allKeys) {
                InputUtil.Key key = ((KeyBindingAccess) binding).doublebindings$boundKey();
                if (!key.equals(InputUtil.UNKNOWN_KEY))
                    owners.computeIfAbsent(new Bindings.Chord(key, 0), ignored -> new HashSet<>()).add(binding.getId());
            }
        }
        List<Row> result = new ArrayList<>();
        int activeCount = 0, sharedCount = 0;
        for (var entry : entries) {
            String action = Text.translatable(entry.action()).getString();
            String name = entry.info().name().isBlank() ? action : entry.info().name();
            String key = entry.chord().display().getString();
            boolean overlap = owners.getOrDefault(entry.chord(), Set.of()).size() > 1;
            if (entry.info().enabled()) activeCount++;
            if (overlap) sharedCount++;
            result.add(new Row(entry, action, name, key, overlap));
        }
        rows = List.copyOf(result);
        enabled = activeCount;
        shared = sharedCount;
        keys = distinct.size();
    }

    public int total() { return rows.size(); }
    public int enabled() { return enabled; }
    public int disabled() { return total() - enabled; }
    public int shared() { return shared; }
    public int keys() { return keys; }
    public int actions() { return (int) rows.stream().map(r -> r.entry().action()).distinct().count(); }

    public List<Row> query(String search, Filter filter, Sort sort) {
        String term = search.strip().toLowerCase(Locale.ROOT);
        Comparator<Row> comparator = switch (sort) {
            case NAME -> Comparator.comparing(Row::name, String.CASE_INSENSITIVE_ORDER);
            case KEY -> Comparator.comparing(Row::keyName, String.CASE_INSENSITIVE_ORDER);
            case CREATED -> Comparator.comparingLong(r -> r.entry().info().created());
        };
        return rows.stream().filter(r -> switch (filter) {
            case ALL -> true;
            case ENABLED -> r.entry().info().enabled();
            case DISABLED -> !r.entry().info().enabled();
            case SHARED -> r.shared();
        }).filter(r -> term.isEmpty() || (r.name() + " " + r.actionName() + " " + r.keyName()
                + " " + r.entry().action() + " " + Bindings.profile()).toLowerCase(Locale.ROOT).contains(term))
                .sorted(comparator.thenComparing(r -> r.entry().action()).thenComparingInt(r -> r.entry().index()))
                .toList();
    }
}
