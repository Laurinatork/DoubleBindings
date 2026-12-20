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
    private static final Map<String, Map<String, BindingInfo>> INFO = new LinkedHashMap<>();
    public record BindingInfo(String name, boolean enabled, long created) {
        public static final BindingInfo DEFAULT = new BindingInfo("", true, 0);
    }
    private static String infoKey(String action, Chord chord) {
        return action + "|" + chord.key().getTranslationKey() + "|" + chord.modifiers();
    }
    public static BindingInfo info(String action, Chord chord) {
        return INFO.getOrDefault(profile, Map.of()).getOrDefault(infoKey(action, chord), BindingInfo.DEFAULT);
    }
    private static Map<String, BindingInfo> currentInfo() {
        return INFO.computeIfAbsent(profile, ignored -> new LinkedHashMap<>());
    }
    public static void setInfo(String action, Chord chord, String name, boolean enabled) {
        EditHistory.invalidateUnlessEditing();
        if (!keys(action).contains(chord)) return;
        releaseAction(action);
        BindingInfo old = info(action, chord);
        String clean = name == null ? "" : name.strip();
        if (clean.length() > 64) clean = clean.substring(0, 64);
        currentInfo().put(infoKey(action, chord), new BindingInfo(clean, enabled,
                old.created() == 0 ? System.currentTimeMillis() : old.created()));
        save();
    }
    private static int batchDepth;
    private static boolean indexDirty, saveDirty;
    static void beginBatch() { batchDepth++; }
    static void endBatch() {
        if (--batchDepth != 0) return;
        if (indexDirty) { indexDirty = false; reindex(); }
        if (saveDirty) { saveDirty = false; save(); }
    }
    private static final Map<InputUtil.Key, Set<String>> ACTIONS_BY_KEY = new HashMap<>();
    private static void reindex() {
        if (batchDepth > 0) { indexDirty = true; return; }
        ACTIONS_BY_KEY.clear();
        current().forEach((id, chords) -> {
            for (Chord chord : chords)
                if (!chord.key().equals(InputUtil.UNKNOWN_KEY))
                    ACTIONS_BY_KEY.computeIfAbsent(chord.key(), ignored -> new HashSet<>()).add(id);
        });
    }
    private static final Set<InputUtil.Key> HELD = new HashSet<>();
    private static final Set<String> ACTIVE = new HashSet<>();
    private record ActiveChord(String action, Chord chord) {}
    private static final Set<ActiveChord> DOWN_ALIASES = new HashSet<>();
    private static String profile = "Default";
    private static String defaultProfile = "";
    private static final Map<String, ModSettings> PROFILE_SETTINGS = new LinkedHashMap<>();
    private static volatile boolean invalidConfig;
    private static volatile boolean saveFailed;
    private static final java.util.concurrent.ExecutorService WRITER =
            java.util.concurrent.Executors.newSingleThreadExecutor(task -> {
                Thread thread = new Thread(task, "DoubleBindings config writer");
                thread.setDaemon(true);
                return thread;
            });
    private static java.util.concurrent.CompletableFuture<Boolean> pending =
            java.util.concurrent.CompletableFuture.completedFuture(true);
    /** Waits for queued writes at shutdown or before reloading configuration. */
    public static boolean finishWrites() { return pending.join(); }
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
        finishWrites();
        EditHistory.clear();
        releaseAliases();
        invalidConfig = false;
        saveFailed = false;
        PROFILES.clear();
        INFO.clear();
        PROFILE_SETTINGS.clear();
        defaultProfile = "";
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
                    if (root.has("profileSettings") && root.get("profileSettings").isJsonObject()) {
                        for (var entry : root.getAsJsonObject("profileSettings").entrySet()) {
                            if (entry.getValue().isJsonObject() && PROFILES.containsKey(entry.getKey()))
                                PROFILE_SETTINGS.put(entry.getKey(), ModSettings.read(entry.getValue().getAsJsonObject()));
                        }
                    }
                    if (root.has("defaultProfile") && root.get("defaultProfile").isJsonPrimitive())
                        defaultProfile = root.get("defaultProfile").getAsString();
                    if (root.has("bindingInfo") && root.get("bindingInfo").isJsonObject()) {
                        for (var entry : root.getAsJsonObject("bindingInfo").entrySet()) {
                            if (!entry.getValue().isJsonObject() || !PROFILES.containsKey(entry.getKey())) continue;
                            Map<String, BindingInfo> values = new LinkedHashMap<>();
                            for (var item : entry.getValue().getAsJsonObject().entrySet()) {
                                try {
                                    JsonObject value = item.getValue().getAsJsonObject();
                                    String name = value.has("name") ? value.get("name").getAsString() : "";
                                    boolean enabled = !value.has("enabled") || value.get("enabled").getAsBoolean();
                                    long created = value.has("created") ? value.get("created").getAsLong() : 0;
                                    values.put(item.getKey(), new BindingInfo(name, enabled, created));
                                } catch (RuntimeException ex) { LOG.warn("Ignoring invalid binding metadata"); }
                            }
                            INFO.put(entry.getKey(), values);
                        }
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
        if (PROFILES.containsKey(defaultProfile)) profile = defaultProfile;
        settings = PROFILE_SETTINGS.getOrDefault(profile, settings);
        reindex();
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
        EditHistory.invalidateUnlessEditing();
        releaseAliases();
        settings = Objects.requireNonNull(value);
        PROFILE_SETTINGS.put(profile, settings);
        save();
    }
    public static String profile() { return profile; }
    public static String defaultProfile() { return defaultProfile; }
    public static void setDefaultProfile(String name) {
        if (PROFILES.containsKey(name)) { defaultProfile = name; save(); }
    }
    public static boolean renameProfile(String oldName, String newName) {
        newName = newName.strip();
        if (!PROFILES.containsKey(oldName) || newName.isEmpty() || newName.length() > 32 || PROFILES.containsKey(newName))
            return false;
        EditHistory.forget(oldName);
        PROFILES.put(newName, PROFILES.remove(oldName));
        if (INFO.containsKey(oldName)) INFO.put(newName, INFO.remove(oldName));
        if (PROFILE_SETTINGS.containsKey(oldName)) PROFILE_SETTINGS.put(newName, PROFILE_SETTINGS.remove(oldName));
        if (profile.equals(oldName)) profile = newName;
        if (defaultProfile.equals(oldName)) defaultProfile = newName;
        save();
        return true;
    }
    public static List<String> profiles() { return List.copyOf(PROFILES.keySet()); }
    /** Portable JSON for one profile, suitable for copying to the clipboard. */
    public static String exportProfile() {
        JsonObject root = new JsonObject();
        root.addProperty("format", "doublebindings-profile");
        root.addProperty("schemaVersion", 4);
        root.addProperty("name", profile);
        root.add("settings", settings.write());
        root.add("bindingInfo", JSON.toJsonTree(currentInfo()));
        JsonObject actions = new JsonObject();
        current().forEach((id, chords) -> {
            JsonArray array = new JsonArray();
            for (Chord chord : chords) {
                if (chord.key().equals(InputUtil.UNKNOWN_KEY)) continue;
                JsonObject item = new JsonObject();
                item.addProperty("key", chord.key().getTranslationKey());
                item.addProperty("modifiers", chord.modifiers());
                array.add(item);
            }
            if (!array.isEmpty()) actions.add(id, array);
        });
        root.add("bindings", actions);
        return JSON.toJson(root);
    }

    /** Imports into a new profile and never replaces an existing one. */
    public static boolean importProfile(String json) {
        if (json == null || json.length() > 1_000_000) return false;
        try {
            JsonObject root = JSON.fromJson(json, JsonObject.class);
            if (root == null || !root.has("format")
                    || !"doublebindings-profile".equals(root.get("format").getAsString())
                    || !root.has("bindings") || !root.get("bindings").isJsonObject()) return false;
            String base = root.has("name") ? root.get("name").getAsString().strip() : "Imported";
            if (base.isEmpty()) base = "Imported";
            if (base.length() > 24) base = base.substring(0, 24);
            String name = base;
            for (int i = 2; PROFILES.containsKey(name); i++) name = base + " (" + i + ")";
            Map<String, List<Chord>> bindings = readBindings(root.getAsJsonObject("bindings"));
            ModSettings importedSettings = root.has("settings") && root.get("settings").isJsonObject()
                    ? ModSettings.read(root.getAsJsonObject("settings")) : ModSettings.DEFAULTS;
            Map<String, BindingInfo> metadata = new LinkedHashMap<>();
            if (root.has("bindingInfo") && root.get("bindingInfo").isJsonObject()) {
                for (var item : root.getAsJsonObject("bindingInfo").entrySet()) {
                    try {
                        JsonObject value = item.getValue().getAsJsonObject();
                        metadata.put(item.getKey(), new BindingInfo(
                                value.has("name") ? value.get("name").getAsString() : "",
                                !value.has("enabled") || value.get("enabled").getAsBoolean(),
                                value.has("created") ? value.get("created").getAsLong() : 0));
                    } catch (RuntimeException ex) { LOG.warn("Ignoring invalid imported binding metadata"); }
                }
            }
            PROFILES.put(name, bindings);
            INFO.put(name, metadata);
            PROFILE_SETTINGS.put(name, importedSettings);
            selectProfile(name);
            return true;
        } catch (RuntimeException ex) {
            LOG.warn("Invalid profile import", ex);
            return false;
        }
    }

    public static boolean createProfile(String name) {
        name = name.trim();
        if (name.isEmpty() || name.length() > 32 || PROFILES.containsKey(name)) return false;
        Map<String, List<Chord>> copy = new LinkedHashMap<>();
        current().forEach((id, chords) -> copy.put(id, new ArrayList<>(chords)));
        PROFILES.put(name, copy);
        INFO.put(name, new LinkedHashMap<>(currentInfo()));
        PROFILE_SETTINGS.put(name, settings);
        selectProfile(name);
        return true;
    }
    public static void selectProfile(String name) {
        if (!PROFILES.containsKey(name) || name.equals(profile)) return;
        releaseAliases();
        PROFILE_SETTINGS.put(profile, settings);
        profile = name;
        settings = PROFILE_SETTINGS.getOrDefault(name, ModSettings.DEFAULTS);
        reindex();
        save();
    }
    public static void deleteProfile(String name) {
        if (PROFILES.size() <= 1 || !PROFILES.containsKey(name)) return;
        EditHistory.forget(name);
        INFO.remove(name);
        PROFILE_SETTINGS.remove(name);
        if (defaultProfile.equals(name)) defaultProfile = "";
        if (name.equals(profile)) {
            releaseAliases();
            PROFILES.remove(name);
            profile = PROFILES.keySet().iterator().next();
            settings = PROFILE_SETTINGS.getOrDefault(profile, ModSettings.DEFAULTS);
        } else PROFILES.remove(name);
        reindex();
        save();
    }
    private static Map<String, List<Chord>> current() {
        return PROFILES.computeIfAbsent(profile, ignored -> new LinkedHashMap<>());
    }
    public record Snapshot(String profile, Map<String, List<Chord>> bindings,
                           Map<String, BindingInfo> info, ModSettings settings) {}
    static Snapshot snapshot() {
        Map<String, List<Chord>> copy = new LinkedHashMap<>();
        current().forEach((id, chords) -> copy.put(id, List.copyOf(chords)));
        return new Snapshot(profile, Map.copyOf(copy), Map.copyOf(currentInfo()), settings);
    }
    static void restore(Snapshot state) {
        if (!profile.equals(state.profile())) return;
        releaseAliases();
        Map<String, List<Chord>> copy = new LinkedHashMap<>();
        state.bindings().forEach((id, chords) -> copy.put(id, new ArrayList<>(chords)));
        PROFILES.put(profile, copy);
        INFO.put(profile, new LinkedHashMap<>(state.info()));
        settings = state.settings();
        PROFILE_SETTINGS.put(profile, settings);
        reindex();
        save();
    }
    public record Entry(String action, int index, Chord chord, BindingInfo info) {}
    public static List<Entry> entries() {
        List<Entry> result = new ArrayList<>();
        current().forEach((action, chords) -> {
            for (int i = 0; i < chords.size(); i++) {
                Chord chord = chords.get(i);
                if (!chord.key().equals(InputUtil.UNKNOWN_KEY))
                    result.add(new Entry(action, i, chord, info(action, chord)));
            }
        });
        return result;
    }
    public static List<Chord> keys(String id) { return List.copyOf(current().getOrDefault(id, List.of())); }
    public static void add(String id) {
        EditHistory.invalidateUnlessEditing();
        current().computeIfAbsent(id, ignored -> new ArrayList<>()).add(new Chord(InputUtil.UNKNOWN_KEY, 0));
        save();
    }
    public static boolean set(String id, int index, Chord chord) {
        EditHistory.invalidateUnlessEditing();
        List<Chord> keys = current().get(id);
        if (keys == null || index < 0 || index >= keys.size() || chord.key().equals(InputUtil.UNKNOWN_KEY))
            return false;
        for (int i = 0; i < keys.size(); i++) {
            if (i != index && keys.get(i).equals(chord)) return false;
        }
        if (isOwnPrimary(id, chord.key())) return false;
        releaseAction(id);
        Chord previous = keys.get(index);
        BindingInfo oldInfo = currentInfo().remove(infoKey(id, previous));
        keys.set(index, chord);
        currentInfo().put(infoKey(id, chord), oldInfo == null
                ? new BindingInfo("", true, System.currentTimeMillis()) : oldInfo);
        reindex();
        save();
        return true;
    }
    public static boolean isOwnPrimary(String id, InputUtil.Key key) {
        KeyBinding target = KeyBinding.byId(id);
        return target != null && ((KeyBindingAccess) target).doublebindings$boundKey().equals(key);
    }
    public static void remove(String id, int index) {
        EditHistory.invalidateUnlessEditing();
        List<Chord> keys = current().get(id);
        if (keys == null || index < 0 || index >= keys.size()) return;
        releaseAction(id);
        Chord removed = keys.remove(index);
        currentInfo().remove(infoKey(id, removed));
        if (keys.isEmpty()) current().remove(id);
        reindex();
        save();
    }
    public static boolean saveNow() { save(); return finishWrites(); }
    public static boolean saveFailed() { return saveFailed; }
    public static boolean needsRecovery() { return invalidConfig; }
    private static boolean save() {
        if (batchDepth > 0) { saveDirty = true; return true; }
        JsonObject root = new JsonObject();
        root.addProperty("schemaVersion", 4);
        root.add("settings", settings.write());
        root.addProperty("active", profile);
        root.addProperty("defaultProfile", defaultProfile);
        JsonObject profileSettings = new JsonObject();
        PROFILE_SETTINGS.forEach((name, value) -> profileSettings.add(name, value.write()));
        profileSettings.add(profile, settings.write());
        root.add("profileSettings", profileSettings);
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
        root.add("bindingInfo", JSON.toJsonTree(INFO));
        Path path = file();
        String contents = JSON.toJson(root);
        pending = java.util.concurrent.CompletableFuture.supplyAsync(() -> writeFile(path, contents), WRITER);
        return true;
    }
    private static boolean writeFile(Path path, String contents) {
        try {
            Files.createDirectories(path.getParent());
            if (invalidConfig && Files.exists(path)) {
                Path backup = path.resolveSibling(path.getFileName() + ".invalid-" + System.currentTimeMillis());
                Files.copy(path, backup);
                invalidConfig = false;
            }
            Path temporary = path.resolveSibling(path.getFileName() + ".tmp");
            Files.writeString(temporary, contents, StandardCharsets.UTF_8);
            try {
                Files.move(temporary, path, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (java.nio.file.AtomicMoveNotSupportedException ex) {
                Files.move(temporary, path, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException | RuntimeException ex) {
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
        for (String id : ACTIONS_BY_KEY.getOrDefault(key, Set.of())) {
            KeyBinding target = KeyBinding.byId(id);
            if (target == null || ((KeyBindingAccess) target).doublebindings$boundKey().equals(key)) continue;
            for (Chord chord : current().getOrDefault(id, List.of())) {
                if (chord.key().equals(key) && DOWN_ALIASES.contains(new ActiveChord(id, chord))) {
                    KeyBindingAccess access = (KeyBindingAccess) target;
                    access.doublebindings$setTimesPressed(access.doublebindings$getTimesPressed() + 1);
                    break;
                }
            }
        }
    }
    public static void onState(InputUtil.Key key, boolean pressed) {
        if (!settings.enabled()) return;
        if (pressed) HELD.add(key);
        else HELD.remove(key);
        int modifiers = heldModifiers();
        Set<String> candidates;
        if (modifierFor(key) != 0) candidates = current().keySet();
        else if (!pressed && !ACTIVE.isEmpty()) {
            candidates = new HashSet<>(ACTIONS_BY_KEY.getOrDefault(key, Set.of()));
            candidates.addAll(ACTIVE);
        } else candidates = ACTIONS_BY_KEY.getOrDefault(key, Set.of());
        for (String id : candidates) {
            List<Chord> chords = current().get(id);
            if (chords == null) continue;
            KeyBinding target = KeyBinding.byId(id);
            if (target == null) continue;
            InputUtil.Key primary = ((KeyBindingAccess) target).doublebindings$boundKey();
            for (Chord chord : chords) {
                ActiveChord state = new ActiveChord(id, chord);
                if (!info(id, chord).enabled() || chord.key.equals(primary) || !matches(chord, modifiers))
                    DOWN_ALIASES.remove(state);
                else if (pressed && chord.key.equals(key)) DOWN_ALIASES.add(state);
            }
            boolean active = chords.stream().anyMatch(c -> DOWN_ALIASES.contains(new ActiveChord(id, c)));
            boolean previous = ACTIVE.contains(id);
            if (active == previous) {
                if (!pressed && primary.equals(key) && active) target.setPressed(true);
                continue;
            }
            if (active) ACTIVE.add(id);
            else ACTIVE.remove(id);
            if (!HELD.contains(primary)) target.setPressed(active);
        }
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
