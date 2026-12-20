package com.doublebindings;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;

/** Bounded, per-profile history for changes made in the management screen. */
final class EditHistory {
    private static final int LIMIT = 30;
    private static boolean editing;
    private static final class History {
        final Deque<Bindings.Snapshot> undo = new ArrayDeque<>();
        final Deque<Bindings.Snapshot> redo = new ArrayDeque<>();
    }
    private static final Map<String, History> HISTORIES = new HashMap<>();
    private static History current() { return HISTORIES.computeIfAbsent(Bindings.profile(), k -> new History()); }
    static void clear() { HISTORIES.clear(); }
    static void invalidateUnlessEditing() { if (!editing) forget(Bindings.profile()); }
    static void forget(String profile) { HISTORIES.remove(profile); }
    static void change(Runnable operation) {
        var before = Bindings.snapshot();
        editing = true;
        Bindings.beginBatch();
        try { operation.run(); } finally { Bindings.endBatch(); editing = false; }
        if (before.equals(Bindings.snapshot())) return;
        History h = current();
        h.undo.addLast(before);
        if (h.undo.size() > LIMIT) h.undo.removeFirst();
        h.redo.clear();
    }
    static boolean canUndo() { return !current().undo.isEmpty(); }
    static boolean canRedo() { return !current().redo.isEmpty(); }
    static void undo() {
        History h = current();
        if (h.undo.isEmpty()) return;
        h.redo.addLast(Bindings.snapshot());
        Bindings.restore(h.undo.removeLast());
    }
    static void redo() {
        History h = current();
        if (h.redo.isEmpty()) return;
        h.undo.addLast(Bindings.snapshot());
        Bindings.restore(h.redo.removeLast());
    }
    private EditHistory() {}
}
