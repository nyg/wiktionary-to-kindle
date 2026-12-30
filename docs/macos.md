# Native macOS app

A SwiftUI front-end in `macos/Sources`, with the Java service layer behind it as a separate process. It covers the Build page only so far; the released macOS app is still the JavaFX one.

## Two processes

`HelperProcess` starts `HelperMain` from the runtime image bundled in `Contents/Resources` and keeps it for the life of the app. They talk in JSON, one object per line: a `Request` on the helper's standard input, an `Event` on its standard output. `Request.java` and `Event.java` are the reference; `HelperMessages.swift` mirrors them, and `HelperServerTest` pins the exact JSON.

| Request | Events |
|---|---|
| `editions` | `languages` |
| `wordLanguages` | `languages`, each with the title its dictionary would get |
| `build` | `progress` any number of times, then one of `finished`, `failed`, `cancelled` |
| `cancel` | none of its own: the running build answers `cancelled` |

`log` events carry no `id` and arrive at any time.

- **Every request carries an `id`, and the app keeps only the latest one of each kind.** An answer to an older request is dropped, so changing the edition twice cannot fill the picker with the first one's languages.
- **The end of standard input is the shutdown signal.** It reaches the helper however the app ends, a crash included; the helper then cancels the running build, destroys `kindling-cli` and exits.
- **Standard output belongs to the protocol.** `HelperMain` points `System.out` at standard error before anything logs, because the console appender in `logback.xml` writes to `System.out`.
- **The app splits on the newline byte alone.** `AsyncBytes.lines` also breaks on U+2028 and U+0085, which JSON strings may hold unescaped.
- **A build reads the preferences when it starts**, so a change made in the JavaFX app or by hand applies to the next build.
- **The helper runs with `java.awt.headless=true`.** The cover is drawn with AWT, which would otherwise give the helper its own Dock icon.

## Building

`scripts/package-macos.sh` calls `swiftc` directly; there is no Xcode project or Swift package.

- **It needs Xcode, not only the command line tools.** SwiftUI's `@State` is a macro whose plugin ships with Xcode. The script falls back to `/Applications/Xcode.app` when `xcode-select` points at the command line tools.
- **The SDK decides the look.** macOS reads the SDK version stamped in the launcher binary, so only a build against the macOS 26 SDK or later gets the current controls.
- **The bundle identifier ends in `.prototype`** so that the app can sit beside the released one.
- **The module list repeats `scripts/package.sh`** without JavaFX. A module added to one belongs in the other.

## Conventions

- `BuildModel` holds the state and talks to the helper; views only read it and call it.
- `LogConsole` owns its `NSTextView` and appends to it. A SwiftUI `Text` holding the whole log would be laid out again on every batch.
- `LanguagePicker` stands in for the system pop-up button because an edition offers up to several hundred languages.
