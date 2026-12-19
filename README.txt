DoubleBindings 3.0.0
Minecraft 1.21.11 | Fabric | Java 21

Install Fabric Loader and Fabric API, then place
DoubleBindings-3.0.0-1.21.11.jar in your mods folder. Mod Menu 17 is optional.

Settings
Open DoubleBindings in Mod Menu to access General, Keybindings and About.
General enables or disables alternatives and resets preferences after
confirmation. Resetting preferences preserves bindings and profiles.
Keybindings opens the standard controls screen or the profile manager.
Keyboard and mouse switches affect alternatives only. Minecraft's primary
bindings remain available and are shared across profiles.

Controls
Open Options > Controls > Key Binds. Use + next to an action to add an
alternative, then select its row and press a key or mouse button. Hold Ctrl,
Shift, Alt or Super for a combination. Press and release a modifier alone to
bind it. Escape cancels capture. Use minus to remove an alternative.

An alternative cannot use a key already assigned as a primary binding.
Identical alternatives are rejected. If a primary is changed later to use
an alternative's key, the alternative is marked in red and suspended until
the conflict is resolved. Modifier combinations require the specified
modifiers. Primary bindings are still handled by Minecraft.

Profiles
Creating a profile copies the current alternatives. Switching profiles
changes alternatives immediately. Deleting a profile requires confirmation
and at least one profile must remain.

Configuration
Settings and profiles are saved in config/doublebindings.json. Version 1
key strings and version 2 profiles are read on startup. The next save writes
the version 3 format. Back up the file before editing it manually.

Build and test
  Windows: .\gradlew.bat build
  Other systems: ./gradlew build

The remapped JAR is in build/libs. A graphical development-client test is
available with .\gradlew.bat verifyClientSmoke or ./gradlew verifyClientSmoke.
It uses run/smoke, where it writes test configuration. It checks migration,
settings, Mod Menu's screen factory, control rows, conflicts, keyboard and
mouse dispatch, and profile persistence. The test mod is excluded from
the release JAR.

Compatibility
OneClient has not been tested directly. Mods that replace the controls
screen or change key dispatch may conflict. Check the rules of the servers
you play on. DoubleBindings does not automate or schedule player inputs.
