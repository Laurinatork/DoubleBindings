package com.doublebindings;

import com.doublebindings.mixin.KeyBindingAccess;
import com.google.gson.*;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.*;

public final class Bindings {
    private static final Logger LOG = LoggerFactory.getLogger("DoubleBindings");
    private static final Gson JSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Map<String, Map<String, List<Chord>>> PROFILES = new LinkedHashMap<>();
    private static final Set<InputUtil.Key> HELD = new HashSet<>();
    private static final Set<String> ACTIVE = new HashSet<>();
    private record ActiveChord(String action, Chord chord) {}
    private static final Set<ActiveChord> DOWN_ALIASES = new HashSet<>();
    private static String profile = "Default";
    private static boolean invalidConfig;
    private static boolean saveFailed;
    private static ModSettings settings = ModSettings.DEFAULTS;
    private static final int MODIFIERS = GLFW.GLFW_MOD_SHIFT | GLFW.GLFW_MOD_CONTROL
            | GLFW.GLFW_MOD_ALT | GLFW.GLFW_MOD_SUPER;

    public record Chord(InputUtil.Key key, int modifiers) {
        public Chord {
            modifiers &= MODIFIERS;
            modifiers &= ~modifierFor(key);
        }
        public net.minecraft.text.Text display() {
            String prefix = "";
            if ((modifiers & GLFW.GLFW_MOD_CONTROL) != 0) prefix += "Ctrl + ";
            if ((modifiers & GLFW.GLFW_MOD_SHIFT) != 0) prefix += "Shift + ";
            if ((modifiers & GLFW.GLFW_MOD_ALT) != 0) prefix += "Alt + ";
            if ((modifiers & GLFW.GLFW_MOD_SUPER) != 0) prefix += "Super + ";
            return net.minecraft.text.Text.literal(prefix).append(key.getLocalizedText());
        }
    }

    private Bindings() {}
    private static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("doublebindings.json");
    }

    public static void load() {
        releaseAliases();
        invalidConfig = false;
        saveFailed = false;
        PROFILES.clear();
        settings = ModSettings.DEFAULTS;
        profile = "Default";
        Path path = file();
        if (Files.exists(path)) {
            try {
                JsonObject root = JSON.fromJson(Files.readString(path), JsonObject.class);
                if (root == null || (root.has("profiles") && !root.get("profiles").isJsonObject()))
                    throw new JsonParseException("Invalid configuration structure");
                if (root != null && root.has("settings") && root.get("settings").isJsonObject())
                    settings = ModSettings.read(root.getAsJsonObject("settings"));
                if (root != null && root.has("profiles") && root.get("profiles").isJsonObject()) {
                    for (var entry : root.getAsJsonObject("profiles").entrySet()) {
                        if (entry.getValue().isJsonObject())
                            PROFILES.put(entry.getKey(), readBindings(entry.getValue().getAsJsonObject()));
                    }
                    if (root.has("active") && PROFILES.containsKey(root.get("active").getAsString()))
                        profile = root.get("active").getAsString();
                } else if (root != null) {
                    PROFILES.put(profile, readBindings(root));
                }
            } catch (IOException | RuntimeException ex) {
                invalidConfig = true;
                LOG.warn("Could not read {}", path, ex);
            }
        }
        PROFILES.computeIfAbsent(profile, ignored -> new LinkedHashMap<>());
    }

    private static Map<String, List<Chord>> readBindings(JsonObject object) {
        Map<String, List<Chord>> result = new LinkedHashMap<>();
        for (var entry : object.entrySet()) {
            if (!entry.getValue().isJsonArray()) continue;
            List<Chord> chords = new ArrayList<>();
            for (JsonElement value : entry.getValue().getAsJsonArray()) {
                try {
                    Chord chord;
                    if (value.isJsonPrimitive()) chord = new Chord(decode(value.getAsString()), 0);
                    else {
                        JsonObject item = value.getAsJsonObject();
                        chord = new Chord(decode(item.get("key").getAsString()), item.get("modifiers").getAsInt());
                    }
                    if (!chord.key.equals(InputUtil.UNKNOWN_KEY) && !chords.contains(chord)) chords.add(chord);
                } catch (RuntimeException ex) {
                    LOG.warn("Ignoring invalid key for {}", entry.getKey());
                }
            }
            if (!chords.isEmpty()) result.put(entry.getKey(), chords);
        }
        return result;
    }

    private static InputUtil.Key decode(String value) {
        if (value.startsWith("KEYSYM:") || value.startsWith("MOUSE:")) {
            String[] parts = value.split(":", 2);
            return InputUtil.Type.valueOf(parts[0]).createFromCode(Integer.parseInt(parts[1]));
        }
        return InputUtil.fromTranslationKey(value);
    }

    public static ModSettings settings() { return settings; }
    public static void setSettings(ModSettings value) {
        releaseAliases();
        settings = Objects.requireNonNull(value);
        save();
    }
    public static String profile() { return profile; }
    public static List<String> profiles() { return List.copyOf(PROFILES.keySet()); }
    public static boolean createProfile(String name) {
        name = name.trim();
        if (name.isEmpty() || name.length() > 32 || PROFILES.containsKey(name)) return false;
        Map<String, List<Chord>> copy = new LinkedHashMap<>();
        current().forEach((id, chords) -> copy.put(id, new ArrayList<>(chords)));
        PROFILES.put(name, copy);
        selectProfile(name);
        return true;
    }
    public static void selectProfile(String name) {
        if (!PROFILES.containsKey(name) || name.equals(profile)) return;
        releaseAliases();
        profile = name;
        save();
    }
    public static void deleteProfile(String name) {
        if (PROFILES.size() <= 1 || !PROFILES.containsKey(name)) return;
        if (name.equals(profile)) {
            releaseAliases();
            PROFILES.remove(name);
            profile = PROFILES.keySet().iterator().next();
        } else PROFILES.remove(name);
        save();
    }
    private static Map<String, List<Chord>> current() {
        return PROFILES.computeIfAbsent(profile, ignored -> new LinkedHashMap<>());
    }
    public static List<Chord> keys(String id) { return List.copyOf(current().getOrDefault(id, List.of())); }
    public static void add(String id) {
        current().computeIfAbsent(id, ignored -> new ArrayList<>()).add(new Chord(InputUtil.UNKNOWN_KEY, 0));
        save();
    }
    public static boolean set(String id, int index, Chord chord) {
        List<Chord> keys = current().get(id);
        if (keys == null || index < 0 || index >= keys.size() || chord.key().equals(InputUtil.UNKNOWN_KEY))
            return false;
        for (int i = 0; i < keys.size(); i++) {
            if (i != index && keys.get(i).equals(chord)) return false;
        }
        if (isOwnPrimary(id, chord.key())) return false;
        releaseAction(id);
        keys.set(index, chord);
        save();
        return true;
    }
    public static boolean isOwnPrimary(String id, InputUtil.Key key) {
        KeyBinding target = KeyBinding.byId(id);
        return target != null && ((KeyBindingAccess) target).doublebindings$boundKey().equals(key);
    }
    public static void remove(String id, int index) {
        List<Chord> keys = current().get(id);
        if (keys == null || index < 0 || index >= keys.size()) return;
        releaseAction(id);
        keys.remove(index);
        if (keys.isEmpty()) current().remove(id);
        save();
    }
    public static boolean saveNow() { return save(); }
    public static boolean saveFailed() { return saveFailed; }
    public static boolean needsRecovery() { return invalidConfig; }
    private static boolean save() {
        JsonObject root = new JsonObject();
        root.addProperty("schemaVersion", 3);
        root.add("settings", settings.write());
        root.addProperty("active", profile);
        JsonObject profiles = new JsonObject();
        PROFILES.forEach((name, bindings) -> {
            JsonObject actions = new JsonObject();
            bindings.forEach((id, chords) -> {
                JsonArray array = new JsonArray();
                for (Chord chord : chords) {
                    if (chord.key.equals(InputUtil.UNKNOWN_KEY)) continue;
                    JsonObject item = new JsonObject();
                    item.addProperty("key", chord.key.getTranslationKey());
                    item.addProperty("modifiers", chord.modifiers);
                    array.add(item);
                }
                if (!array.isEmpty()) actions.add(id, array);
            });
            profiles.add(name, actions);
        });
        root.add("profiles", profiles);
        Path path = file();
        try {
            Files.createDirectories(path.getParent());
            if (invalidConfig && Files.exists(path)) {
                Path backup = path.resolveSibling(path.getFileName() + ".invalid-" + System.currentTimeMillis());
                Files.copy(path, backup);
                invalidConfig = false;
            }
            Path temporary = path.resolveSibling(path.getFileName() + ".tmp");
            Files.writeString(temporary, JSON.toJson(root), StandardCharsets.UTF_8);
            try {
                Files.move(temporary, path, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (java.nio.file.AtomicMoveNotSupportedException ex) {
                Files.move(temporary, path, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException ex) {
            saveFailed = true;
            LOG.warn("Could not save {}", path, ex);
            return false;
        }
        saveFailed = false;
        return true;
    }

    public static int modifierFor(InputUtil.Key key) {
        if (key.getCategory() != InputUtil.Type.KEYSYM) return 0;
        return switch (key.getCode()) {
            case GLFW.GLFW_KEY_LEFT_SHIFT, GLFW.GLFW_KEY_RIGHT_SHIFT -> GLFW.GLFW_MOD_SHIFT;
            case GLFW.GLFW_KEY_LEFT_CONTROL, GLFW.GLFW_KEY_RIGHT_CONTROL -> GLFW.GLFW_MOD_CONTROL;
            case GLFW.GLFW_KEY_LEFT_ALT, GLFW.GLFW_KEY_RIGHT_ALT -> GLFW.GLFW_MOD_ALT;
            case GLFW.GLFW_KEY_LEFT_SUPER, GLFW.GLFW_KEY_RIGHT_SUPER -> GLFW.GLFW_MOD_SUPER;
            default -> 0;
        };
    }
    private static int heldModifiers() {
        int result = 0;
        for (InputUtil.Key key : HELD) result |= modifierFor(key);
        return result;
    }
    private static boolean matches(Chord chord, int modifiers) {
        return settings.enabled() && (chord.key.getCategory() == InputUtil.Type.MOUSE ? settings.mouse() : settings.keyboard())
                && HELD.contains(chord.key) && (modifiers & ~modifierFor(chord.key)) == chord.modifiers;
    }
    public static void onPress(InputUtil.Key key) {
        if (!settings.enabled()) return;
        current().forEach((id, chords) -> {
            KeyBinding target = KeyBinding.byId(id);
            if (target == null || ((KeyBindingAccess) target).doublebindings$boundKey().equals(key)) return;
            if (chords.stream().anyMatch(c -> c.key.equals(key) && DOWN_ALIASES.contains(new ActiveChord(id, c)))) {
                KeyBindingAccess access = (KeyBindingAccess) target;
                access.doublebindings$setTimesPressed(access.doublebindings$getTimesPressed() + 1);
            }
        });
    }
    public static void onState(InputUtil.Key key, boolean pressed) {
        if (!settings.enabled()) return;
        if (pressed) HELD.add(key);
        else HELD.remove(key);
        int modifiers = heldModifiers();
        current().forEach((id, chords) -> {
            KeyBinding target = KeyBinding.byId(id);
            if (target == null) return;
            InputUtil.Key primary = ((KeyBindingAccess) target).doublebindings$boundKey();
            for (Chord chord : chords) {
                ActiveChord state = new ActiveChord(id, chord);
                if (chord.key.equals(primary) || !matches(chord, modifiers)) DOWN_ALIASES.remove(state);
                else if (pressed && chord.key.equals(key)) DOWN_ALIASES.add(state);
            }
            boolean active = chords.stream().anyMatch(c -> DOWN_ALIASES.contains(new ActiveChord(id, c)));
            boolean previous = ACTIVE.contains(id);
            if (active == previous) {
                if (!pressed && primary.equals(key) && active) target.setPressed(true);
                return;
            }
            if (active) ACTIVE.add(id);
            else ACTIVE.remove(id);
            if (!HELD.contains(primary)) target.setPressed(active);
        });
    }
    private static void releaseAction(String id) {
        if (ACTIVE.remove(id)) {
            KeyBinding target = KeyBinding.byId(id);
            if (target != null && !HELD.contains(((KeyBindingAccess) target).doublebindings$boundKey()))
                target.setPressed(false);
        }
        DOWN_ALIASES.removeIf(state -> state.action().equals(id));
    }

    private static void releaseAliases() {
        for (String id : ACTIVE) {
            KeyBinding target = KeyBinding.byId(id);
            if (target != null) target.setPressed(false);
        }
        ACTIVE.clear();
        DOWN_ALIASES.clear();
        HELD.clear();
    }
    public static void clearHeld() { ACTIVE.clear(); DOWN_ALIASES.clear(); HELD.clear(); }
}
