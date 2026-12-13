# QuickAdd for Android

A tiny Android app for capturing ideas and tasks into your [Obsidian](https://obsidian.md) vault using the **Choices** you already set up in the QuickAdd plugin.

> **Unofficial companion app.** QuickAdd for Android is built to work with the [QuickAdd plugin](https://github.com/chhoumann/quickadd) for Obsidian, but it is **not affiliated with, endorsed by, or maintained by** the plugin's author or by Obsidian. Please don't report issues with this app to the QuickAdd plugin's repository.

<p>
  <img src="docs/screenshots/capture.png" width="260" alt="Capture sheet, app colours">
  <img src="docs/screenshots/capture-dark.png" width="260" alt="Capture sheet, dark mode with Android theme colours">
  <img src="docs/screenshots/settings.png" width="260" alt="Settings, Android theme colours">
</p>

*The pictures above are mockups drawn from the app's layout and colours (see `docs/screenshots/render-mockups.py`), not captures from a device.*

## What it does

- Opens a small capture sheet over whatever you're doing, with the keyboard already up.
- Reads your choices from `<vault>/.obsidian/plugins/quickadd/data.json` and shows them as chips.
- **Capture** choices are written straight into the target note on your phone, the same way QuickAdd places them: top or bottom of the file, under a heading (`insertAfter`, including "insert at end of section" and "create heading if missing"), as a task (`- [ ]`), one entry per line, `{{VALUE}}`, `{{DATE}}`, `{{DATE:format}}`, `{{DATE+1}}`, `{{TIME}}`, `{{TITLE}}`, `{{LINEBREAK}}`. Placement was checked against QuickAdd's own code on 7,260 cases.
- Any choice it can't run on its own (Template, Macro, Multi, `{{VALUE:name}}` prompts, Templater, active file, canvas…) is handed to QuickAdd in Obsidian through `obsidian://quickadd?vault=…&choice=…&value-value=…`.
- Works well with a vault synced to the phone by Syncthing, or any folder Android's file picker can open.

## Sending modes

| Mode | What happens |
| --- | --- |
| ⚡ **Fastest** (default) | Capture choices write straight to the file and show a toast. Other choices open Obsidian so QuickAdd runs them. |
| ⊘ **Never open Obsidian** | Everything that can be written directly is written, with a toast, and Obsidian never opens. A missing target note (for example today's daily note) is created from the choice's template file, filling `{{date}}`, `{{date:format}}`, `{{title}}` and `{{time}}`. Templater code (`<% … %>`) in the template is left as it is. Choices that only QuickAdd can run show as ⊘ and aren't sent; your text stays in the box. |
| ↗ **Always open Obsidian** | Every choice runs through QuickAdd inside Obsidian, exactly like on desktop. |

## Ways to open it

- Tap the **QuickAdd** icon.
- Long-press the icon for your recent choices; **Pin** any choice in Settings to get its own home-screen icon.
- Add the **QuickAdd** tile to Quick Settings.
- Share text from any app, or select text and pick **Add to Obsidian**.
- Hardware keyboard: `Ctrl+Enter` send, `Ctrl+Shift+Enter` send and keep open, `Ctrl+1…9` pick a choice, `Esc` close. Long-press **Send** to keep the box open for the next idea.

## Language and colours

- The app is in **English** by default, with **Tiếng Việt** as an option (Settings › Language and look).
- Day and month names in `{{DATE:…}}` follow a separate setting (English or Vietnamese), so they match your Obsidian language.
- On Android 12 and later the app follows your **Android theme colours** (Material You, from your wallpaper). Turn that off to use the QuickAdd purple. Light and dark mode both follow the system. The launcher icon supports Android 13 themed icons.

## Install

1. Download `QuickAdd.apk` from the [latest release](https://github.com/tecix/quickadd-obsidian-android/releases/latest) (or build it, below) and open it on your phone. Allow installs from your browser or file manager if Android asks.
2. Open **QuickAdd**, tap the gear, then **Pick vault folder** and choose the vault's root folder (the one that holds `.obsidian`).
3. Check the vault name matches the name Obsidian shows, so links open the right vault.
4. Your choices load automatically. Tap one to make it the default.

Requires Android 8.0 (API 26) or later. The app has no internet permission and no analytics; it only reads and writes inside the folder you pick.

## Build

The project builds without Gradle, using the Android command-line tools directly:

```sh
# Ubuntu / Debian
sudo apt install aapt zipalign apksigner dalvik-exchange openjdk-17-jdk-headless
# Any API 34 android.jar works, e.g. $ANDROID_HOME/platforms/android-34/android.jar
ANDROID_JAR=/path/to/android.jar bash build.sh
# → build/QuickAdd.apk (signed with a local debug key, created on first build)
```

Source layout:

```
src/AndroidManifest.xml
src/res/                      icons, styles, strings (en, vi)
src/java/vn/ct/quickcapture/
  CaptureActivity.java        the capture sheet
  SettingsActivity.java       settings
  DirectCapture.java          QuickAdd capture logic, ported to Java
  MomentFormat.java           moment.js date tokens (en, vi)
  Vault.java                  reading and writing the vault through Android's file picker
  Sync.java, Prefs.java, Choice.java, Ui.java, L.java, CaptureTileService.java
tests/                        checks against QuickAdd's TypeScript and moment.js
```

## Credits

QuickAdd is created by [chhoumann](https://github.com/chhoumann) and contributors. This app only reads the plugin's settings file and calls its `obsidian://quickadd` link; it contains no code from the plugin.
