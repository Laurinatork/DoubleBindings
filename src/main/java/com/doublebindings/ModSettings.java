package com.doublebindings;

import com.google.gson.JsonObject;

/** Preferences affect DoubleBindings alternatives only. Minecraft's primary bindings remain unchanged. */
public record ModSettings(boolean enabled, boolean keyboard, boolean mouse) {
    public static final ModSettings DEFAULTS = new ModSettings(true, true, true);

    static ModSettings read(JsonObject object) {
        if (object == null) return DEFAULTS;
        return new ModSettings(flag(object, "enabled"), flag(object, "keyboard"), flag(object, "mouse"));
    }

    private static boolean flag(JsonObject object, String name) {
        try {
            return !object.has(name) || object.get(name).getAsBoolean();
        } catch (RuntimeException ex) {
            return true;
        }
    }

    JsonObject write() {
        JsonObject object = new JsonObject();
        object.addProperty("enabled", enabled);
        object.addProperty("keyboard", keyboard);
        object.addProperty("mouse", mouse);
        return object;
    }

    public ModSettings withEnabled(boolean value) { return new ModSettings(value, keyboard, mouse); }
    public ModSettings withKeyboard(boolean value) { return new ModSettings(enabled, value, mouse); }
    public ModSettings withMouse(boolean value) { return new ModSettings(enabled, keyboard, value); }
}
