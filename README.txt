DoubleBindings 2.0
Minecraft 1.21.11 | Fabric | Java 21

Install Fabric Loader and Fabric API, then place the remapped DoubleBindings
JAR in your mods folder. Mod Menu 17 is optional.

Open Options > Controls > Key Binds. Each action has a + button for adding
an alternative. Select the new row and press a keyboard key or mouse button.
Hold Ctrl, Shift, Alt or Super while choosing a key to create a combination.
A modifier alone can be bound by pressing and releasing it. Escape cancels
capture. Use the minus button to remove an alternative.

Profiles opens the profile manager. Creating a profile copies the current
alternative bindings. Switching profiles changes alternatives immediately.
Vanilla primary bindings remain managed by Minecraft and are shared across
profiles. Duplicate inputs can trigger multiple actions, including vanilla
bindings. Review your assignments before playing.

Settings are stored in config/doublebindings.json. Version 1 key strings are
read on startup and migrated when settings are next saved. Back up the file
before editing it manually.

Build
  Windows: .\gradlew.bat build
  Other systems: ./gradlew build

The remapped JAR is in build/libs. The sources JAR is for development.
A graphical development-client smoke test is available with
  .\gradlew.bat verifyClientSmoke
It exercises the controls list, keyboard combinations, mouse input and
profile persistence in a separate run/smoke directory.

Compatibility
The mod uses standard Fabric and Minecraft controls. OneClient has not
been tested directly. Other mods that replace the controls screen or
modify key dispatch may conflict. Server rules may restrict extra bindings.
