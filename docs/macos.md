# Native macOS app

A SwiftUI front-end in `macos/Sources`, with the Java service layer behind it as a separate process. It is the macOS app CI builds and a release ships, for macOS 15 and later, on Apple Silicon and Intel. Windows and Linux get the JavaFX one.

## Two processes

`HelperProcess` starts `HelperMain` from the runtime image bundled in `Contents/Resources` and keeps it for the life of the app. They talk in JSON, one object per line: a `Request` on the helper's standard input, an `Event` on its standard output. `Request.java` and `Event.java` are the reference; `HelperMessages.swift` mirrors them, and `HelperServerTest` pins the exact JSON.

| Request | Events |
|---|---|
| `editions` | `languages` |
| `wordLanguages` | `languages`, each with the title its dictionary would get |
| `build` | `progress` any number of times, then one of `finished`, `failed`, `cancelled` |
| `cancel` | none of its own: the running build answers `cancelled` |
| `dumps`, `deleteDumps` | `dumps`: what the dumps folder holds, and whether it is there and can be read |
| `preferences`, `savePreferences` | `preferences`, as saved |
| `entryLayout` | `entryLayout`: the rows an editor shows for a layout, and a preview of it |

Any of them can answer `failed` instead.

`log` events carry no `id` and arrive at any time.

- **Every request but `cancel` carries an `id`, and the app keeps only the latest one on each topic** (`HelperRequest.topic`). An answer to an older request is dropped, so changing the edition twice cannot fill the picker with the first one's languages, and a slow `preferences` cannot undo a change made since.
- **`savePreferences` names only the settings that change.** The helper applies them to the file as it is at that moment, so the theme, which this app does not know about, and anything the JavaFX app saved meanwhile are kept.
- **Requests that only touch local files are answered on the thread that reads them**, in the order sent. Those that reach the network, and builds, run in the background.
- **`deleteDumps` deletes only files the dumps folder lists as dumps**, whatever paths it is given.
- **The end of standard input is the shutdown signal.** It reaches the helper however the app ends, a crash included; the helper then cancels the running build, destroys `kindling-cli` and exits.
- **Standard output belongs to the protocol.** `HelperMain` points `System.out` at standard error before anything logs, because the console appender in `logback.xml` writes to `System.out`.
- **The app splits on the newline byte alone.** `AsyncBytes.lines` also breaks on U+2028 and U+0085, which JSON strings may hold unescaped.
- **A build reads the preferences when it starts**, so a change made in the JavaFX app or by hand applies to the next build.
- **The helper runs with `java.awt.headless=true`.** The cover is drawn with AWT, which would otherwise give the helper its own Dock icon.

## Settings and entry layout

- **A change in Settings is saved at once**, as macOS settings are; there is no OK button. `SettingsModel.save` shows the change before the helper confirms it, or a check box would flick back until the answer arrives. The kindling version is the exception: it is saved when its field loses focus.
- **The entry layout is edited in Settings.** The Build page sums it up, and its Customize… button opens Settings on that tab.
- **What an entry layout means stays in Java.** The rows, their labels, which of them can be left out, the summary and the preview all come from the helper; `EntryLayoutModel` only reorders and toggles rows. It keeps the parts left out, which a saved layout does not name, so it reloads its rows only when the saved layout is not the one it shows.
- **The preview is `SampleEntry`, the one the JavaFX app shows**, sent as `EntryBlock`s: lines of text, and list items with blocks of their own.
- **Not shown on purpose**: the theme, since the app follows the system appearance, and the maximum heap, which the first line of the log states.

## Building

`scripts/package-macos.sh` calls `swiftc` directly; there is no Xcode project or Swift package. It builds the app and its DMG, `target/macos/wiktionary-to-kindle-<version>-macos-<arm64|x64>.dmg`.

- **It needs Xcode, not only the command line tools.** SwiftUI's `@State` is a macro whose plugin ships with Xcode. The script falls back to `/Applications/Xcode.app` when `xcode-select` points at the command line tools.
- **The SDK decides the look.** macOS reads the SDK version stamped in the launcher binary, so only a build against the macOS 26 SDK or later gets the current controls. An older SDK compiles without an error, so the script refuses it.
- **It builds for the processor it runs on**, app and Java runtime alike. On Apple Silicon, `JAVA_HOME=<Intel JDK> arch -x86_64 /bin/bash scripts/package-macos.sh` builds the Intel app under Rosetta.
- **The bundle identifier is the one the JavaFX app had**, and so is the app's name, so an upgrade replaces the old app.
- **The module list repeats `scripts/package.sh`** without JavaFX. A module added to one belongs in the other. Both scripts run `RuntimeProbe.java` inside the image they have linked, see [`packaging.md`](packaging.md).
- **The DMG comes from `hdiutil create`, not `makehybrid`.** The latter works in a sandbox, but gives every file a `com.apple.FinderInfo` attribute, which makes the app's signature invalid. CI checks the signature of a copy taken from the DMG.
- **The runtime image is made writable.** jlink writes its licences read-only, and `xattr -dr com.apple.quarantine`, which the README asks for, fails on read-only files.

## Conventions

- `AppModel` holds one model per page or window (`BuildModel`, `DumpsModel`, `SettingsModel`, `EntryLayoutModel`). Models hold the state and talk to the helper through the `HelperClient` they share; views only read them and call them.
- `HelperClient` starts the helper with the first request, and again with the next one if it has died. Whatever was waiting for an answer gets `failed`.
- The settings, and the dumps when they are on screen, are read again each time the app becomes active, which stands in for a Refresh button.
- The dumps are first listed when their page opens, not at launch: listing them is what makes macOS ask for access to Documents.
- `LogConsole` owns its `NSTextView` and appends to it. A SwiftUI `Text` holding the whole log would be laid out again on every batch.
- `LanguagePicker` stands in for the system pop-up button because an edition offers up to several hundred languages.
