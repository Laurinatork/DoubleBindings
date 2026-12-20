DoubleBindings 4.0.0
Minecraft 1.21.11 | Fabric | Java 21

Install Fabric Loader and Fabric API. Place the remapped
DoubleBindings-1.21.11-4.0.0.jar in your mods folder. Mod Menu is optional.

Management
Open DoubleBindings in Mod Menu for the dashboard. Search by binding name,
action or key, filter by status or shared keys, and sort by name, key or
creation date. Shared keys are informational and remain assignable.
Select New binding, choose a key or mouse button, and select one or more
Minecraft actions. Each action keeps its original primary binding.
Use Edit to rename, enable, change the key, duplicate with a different key,
or delete an alternative. Select rows for bulk disable or deletion. Undo and
redo cover dashboard edits within the current session. Changes made in the
standard controls screen invalidate that profile's dashboard history.
Statistics show counts for the active profile.

Standard controls
Options > Controls > Key Binds still supports adding and removing alternatives.
Hold Ctrl, Shift, Alt or Super for a combination. Escape cancels capture.
Identical alternatives for the same action and its primary key are rejected.
Different actions may share the same key.

Profiles
Profiles contain alternatives and DoubleBindings preferences. Minecraft's
primary bindings are shared across profiles. Creating a profile copies the
current one. Rename the active profile using the name field, or set it as
the startup default. Export copies the active profile as JSON to the clipboard.
Import creates a separate profile without overwriting existing profiles.

Configuration
Configuration is stored in config/doublebindings.json. Changes are queued
for an atomic file replacement where supported. Pending writes are flushed
when the client stops. Invalid configuration is backed up before replacement.
Older key and profile formats are read on startup.

Build and verification
  Windows: .\gradlew.bat build
  Other systems: ./gradlew build
The remapped JAR and sources are in build/libs.
  Windows: .\gradlew.bat verifyClientSmoke
  Other systems: ./gradlew verifyClientSmoke

The graphical smoke test launches an isolated development client. It checks
shared keyboard and mouse bindings, release behavior, migration, settings,
dashboard editing, multi-action creation, bulk editing, undo/redo, profile
import/export and a 1,500-entry configuration. The test mod is excluded from
the release JAR.

Scope and compatibility
This build includes ordinary keybinding management. Tick scheduling, per-binding
delays, toggle/repeat automation, conditional activation, custom UI scaling and
animations are not implemented. The smoke test does not verify Sodium,
OneClient or other third-party client mods. Mods that replace controls or
change key dispatch may conflict.
