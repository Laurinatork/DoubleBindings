package com.doublebindings;

import net.minecraft.client.gui.screen.option.ControlsListWidget;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;

import java.util.ArrayList;
import java.util.List;

public final class Editor {
    private static String action;
    private static int index = -1;
    private static InputUtil.Key pendingModifier;
    private static boolean conflict;

    private Editor() {}

    public interface PrimaryEntry {
        KeyBinding doublebindings$binding();
    }

    public static boolean capturing() { return action != null; }

    public static void begin(String id, int position) {
        conflict = false;
        action = id;
        index = position;
        pendingModifier = null;
    }

    public static void finish(InputUtil.Key key, int modifiers) {
        if (action == null) return;
        if (!Bindings.set(action, index, new Bindings.Chord(key, modifiers))) {
            conflict = true;
            pendingModifier = null;
            return;
        }
        action = null;
        index = -1;
        pendingModifier = null;
    }

    public static void cancel() {
        action = null;
        index = -1;
    }

    public static void deferModifier(InputUtil.Key key) { pendingModifier = key; }

    public static void releaseModifier(InputUtil.Key key) {
        if (capturing() && key.equals(pendingModifier)) finish(key, 0);
    }

    public static boolean hasConflict() { return conflict; }

    public static boolean selected(String id, int position) {
        return id.equals(action) && position == index;
    }

    public static void rebuild(ControlsListWidget list) {
        List<ControlsListWidget.Entry> entries = new ArrayList<>();
        for (ControlsListWidget.Entry entry : list.children()) {
            if (entry instanceof AlternativeEntry) continue;
            entries.add(entry);
            if (entry instanceof PrimaryEntry primary) {
                String id = primary.doublebindings$binding().getId();
                for (int i = 0; i < Bindings.keys(id).size(); i++)
                    entries.add(new AlternativeEntry(list, id, i));
            }
        }
        list.replaceEntries(entries);
    }
}
