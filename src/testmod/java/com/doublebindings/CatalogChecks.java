package com.doublebindings;

import net.minecraft.client.util.InputUtil;
import org.lwjgl.glfw.GLFW;

/** Exercises large configurations without sending synthetic input. */
public final class CatalogChecks {
    public static void run() {
        String original = Bindings.profile();
        if (!Bindings.createProfile("Catalog stress")) throw new AssertionError("Stress profile");
        var chord = new Bindings.Chord(InputUtil.Type.KEYSYM.createFromCode(GLFW.GLFW_KEY_F9), 0);
        Bindings.beginBatch();
        try {
            for (int i = 0; i < 1500; i++) {
                String action = "test.action." + i;
                Bindings.add(action);
                if (!Bindings.set(action, 0, chord)) throw new AssertionError("Stress binding " + i);
            }
        } finally { Bindings.endBatch(); }
        var catalog = new BindingCatalog();
        if (catalog.total() < 1500 || catalog.query("test.action.", BindingCatalog.Filter.ALL,
                BindingCatalog.Sort.NAME).size() != 1500) throw new AssertionError("Large catalog");
        Bindings.load();
        if (new BindingCatalog().total() < 1500) throw new AssertionError("Large config reload");
        Bindings.deleteProfile("Catalog stress");
        Bindings.selectProfile(original);
    }
    private CatalogChecks() {}
}
