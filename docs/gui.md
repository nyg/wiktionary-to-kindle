# GUI conventions

What the `edu.self.w2k.gui` package relies on that the code alone does not say. FXML and CSS live in `src/main/resources/edu/self/w2k/gui/`.

This is the desktop app of Windows and Linux; macOS has its own, see [`macos.md`](macos.md). `mvn javafx:run` still opens it on a Mac, for development only: it looks as on GNOME there, or as on KDE with `XDG_CURRENT_DESKTOP=KDE`.

## Classes

- `Launcher` — plain `main`; never extends `Application`
- `App` — FXML load, appender install
- `MainViewModel` — state and derivations; depends on `javafx.base` only, so it is unit-testable without a toolkit. Anything worth testing belongs here
- `MainController` — bindings
- `PipelineService` / `PipelineTask` — threading and cancellation
- `ComboBoxFilter`, `LanguageConverter`, `WordLanguageConverter` — the language pickers
- `DesktopPlatform`, `AppMenus`, `SystemTheme` — per-desktop conventions and theming
- `UiLogAppender`, `LogClipboard` — the log console
- `EntryLayoutDialog`, `EntryLayoutEditor`, `EntryPreview` — the entry layout
- `PreferencesDialog`, `AboutDialog`, `ProgressSnapshot`, `ByteSizes`

## Dumps table

Cell values are wired with explicit accessor lambdas. `PropertyValueFactory` introspects JavaBean names (`langProperty()`, then `getLang()`); `DumpFile` is a record exposing `lang()`, so the factory matches nothing and renders a blank column with no compile error and no exception. `MainFxmlLoadTest.should_render_a_value_in_every_dumps_column` locks this in.

## Language pickers

- **Editable, but not free text.** `ComboBoxFilter` puts a `FilteredList` behind each picker, so typing narrows the drop-down (code prefix or name substring, case-insensitively) and text matching nothing leaves an empty list. The value is only ever set from `LanguageConverter.fromString`, which resolves against the languages that picker currently offers and returns `null` for anything else; a null value disables Start through `MainViewModel.startable`. A code kaikki does not serve can therefore be *typed* but never *selected*, so it cannot reach the downloader and fail at the HTTP 404 (issue #83). Keep `fromString` returning `null` for unknown text: a fallback that builds a `Language` from the typed code is the whole hole.
- **Clearing the value rewrites the editor.** The skin calls `converter.toString(null)`, so `ComboBoxFilter` guards every text reaction re-entrantly and restores the text and caret. Without the guard, a keystroke matching nothing erases itself as it is typed.
- **`getItems()` is the filtered view**, and writing to it throws. Background refreshes go through `ComboBoxFilter.sourceOf`.
- **Focus opens the drop-down**, with the filter cleared. The arrow needs the `arrowPressed` guard in `ComboBoxFilter`: it toggles the popup on mouse *release*, so opening on the focus that the same press delivers would leave the toggle to close it again, and a click on the arrow would do nothing.
- **A drop-down scroll must not depend on what the pointer is over.** `VirtualFlow` registers its scroll handler on itself, so an event landing on the popup's own padding (AtlantaFX gives it 5px) bubbles past it and the list appears to stop scrolling part-way down (issue #85). `ComboBoxFilter.keepScrollingWhereverThePointerIs` handles `ScrollEvent.SCROLL` on the popup's `ListView` and applies anything still unconsumed to the flow. The `isConsumed` guard is what stops it double-scrolling: `VirtualFlow` consumes exactly when `scrollPixels` moved something. It hangs off `skinProperty` because the popup content does not exist until the control reaches a shown scene.
- **The word language picker is disabled until an edition is chosen.** Its languages are that edition's own, so before one is picked it could only offer the bundled fallback. `MainViewModel.wordLanguageSelectable` is the binding; `MainController.onEditionChanged` also clears the word language when the edition goes away, since the user cannot clear a disabled picker.
- **Both lists come from kaikki at runtime** through `KaikkiCatalog`, refreshed on a virtual thread and cached for 7 days under `AppPaths.cacheDir()/catalog`. `kaikki-editions.properties` and `LanguageCatalog.wordLanguages()` are the offline fallback. Every failure degrades silently at `debug`: the worst case equals the bundled lists, never a dialog or an empty drop-down.
- **The word language list is scoped to the selected edition**, because most of the ~184 ISO 639-1 codes produce an empty dictionary against any one edition, after a multi-gigabyte download.

## Entry layout

The "Entry layout" row sits on the Build page rather than in Settings, because it shapes the dictionary about to be built. It is a preference all the same: `MainController.useEntryLayout` saves it as soon as the dialog closes, so the CLI sees it. `PreferencesDialog` does not show it and has to hand it back unchanged. A test that saves preferences passes its own file to the package-private `MainController` constructor, or it would overwrite the developer's.

- **`EntryLayoutEditor`** holds the rows and the resulting `EntryLayout`, on `javafx.base` only. Its rows, `config.EntryLayoutRow`, include the parts left out, so a part switched off and on again returns to its place.
- **Rows are dragged with plain mouse events**, not JavaFX drag and drop, so they reorder live under the pointer. JavaFX delivers a whole drag to the node it started on, so `EntryLayoutDialog.rowUnder` reads the row from the event's pick result. The part's name is a `Label` beside a bare check box because a check box consumes the press, and a row could not be dragged by its name.
- **`EntryPreview`** draws `render.SampleEntry`, which the native macOS app previews too. `SampleEntry` runs the real `HtmlDefinitionRenderer` on a sample entry and breaks its HTML down into `EntryBlock`s, so the preview cannot drift from what the dictionary holds. It knows only the tags the renderer emits (`div`, `ol`, `ul`, `li`, `i`, `b`, `br`): a new one has to be added there too. The preview is black on white in every theme, as on the device.

## Themes

- **The theme is a preference**, `AppTheme.DEFAULT` (`PRIMER`) until one is chosen. `AppTheme` lives in `config`, so `Preferences` stays JavaFX-free for the CLI. It has three values, `JAVAFX`, `CUPERTINO` and `PRIMER`, persisted as `theme=javafx|cupertino|primer`. An unreadable or unknown value falls back to the default. The native macOS app shares the file and keeps the key without reading it.
- **Preferences restyles the open window with no restart.** `SystemTheme.install(scene, choice)` takes `MainController.themeChoice()`, which is `preferencesProperty().map(Preferences::theme)`. Under `CUPERTINO` or `PRIMER` it applies the light or dark variant (`SystemTheme.themeFor`) from `Platform.getPreferences().getColorScheme()` and re-applies from a listener on `colorSchemeProperty()`. Under `JAVAFX` it restores `Application.STYLESHEET_MODENA` **and removes `app-atlantafx.css` from the scene**: that sheet's rules name AtlantaFX tokens, which resolve to nothing under Modena. Any failure degrades at `debug` to the untouched default.
- **A colour token belongs to one theme.** `app.css` is written against Modena tokens and always loaded. `app-atlantafx.css` restates each rule whose tokens AtlantaFX does not define (notably `-fx-selection-bar`, without which selected log lines go unpainted) and is added only when an AtlantaFX theme is installed. A new colour goes in both sheets, each naming its own theme's token; a token from one theme is an unresolved lookup under the other. Give a rule in `app-atlantafx.css` the platform class in its selector wherever `app.css` has one, or the shared AtlantaFX rule outranks it.
- **Row metrics are restated per theme too.** A drop-down has a fixed row height, `-fx-fixed-cell-size`: 30px in `app.css` for Modena and 34px in `app-atlantafx.css`. The text and the theme's padding have to fit in it, or the bottom of every language name is cut off. The need depends on the system font as well as on the desktop's font size: under AtlantaFX, San Francisco takes 30px, Segoe UI on Windows 33px, and Noto Sans at GNOME's 11pt 34px. AtlantaFX also sizes list rows at `3em`, which makes log lines 34.5px, so `app-atlantafx.css` sets them back to 16px. That one is a minimum: a log line grows with its text, to 17px on Windows and 18px on Linux. `MainFxmlLoadTest.should_keep_list_rows_compact_and_unclipped_when_a_theme_is_applied` measures real cells for every theme on every desktop, with the fonts of the machine it runs on; it needs `Platform.setImplicitExit(false)`, since it shows a window and closing the last one would take the toolkit down for every later test.
- **`-fx-font-family` takes one family, not a list.** JavaFX looks up the first name only, and falls back to the proportional system font, without an error, when it is not installed. The log therefore names the generic `monospace`, which is the desktop's own choice on Linux, and Consolas under `.windows`, where the generic one is Courier New. `MainFxmlLoadTest.should_draw_log_lines_in_a_monospaced_font_when_a_theme_is_applied` checks the desktop it runs on.
- **Dialogs are dressed by hand.** A dialog pane inherits the user agent stylesheet but none of the app's classes. `MainController.dressDialog` copies the main scene's stylesheets and the platform style class onto every dialog it opens.

## Desktop conventions

Every per-desktop decision is read from `DesktopPlatform` (`WINDOWS`, `GNOME`, `KDE`): title bar, menu style, labels, button order. `DesktopPlatform.current()` splits everything but Windows by `XDG_CURRENT_DESKTOP`, a colon-separated list: any `KDE` entry means KDE, anything else GNOME. `MainController` takes the platform as a constructor argument, so `MainFxmlLoadTest` builds the window for all three on any host. `attachTo(stage)` applies what needs the stage and must run before the stage is shown. The root gets the platform's style class (`windows`, `gnome`, `kde`), and every per-desktop stylesheet rule hangs off it.

| | Windows | GNOME | KDE |
|---|---|---|---|
| Stage | decorated, for Snap Layouts | extended, drawn as a libadwaita header bar | decorated; KWin draws the title bar |
| Menus | in-window bar: File (Settings…, Exit), Help (About), with access keys | ☰ primary menu: Preferences, About | bar: File (Quit), Settings (Configure Wiktionary to Kindle…, Ctrl+Shift+,), Help (About) |
| Page switcher | left, tabs underlined in the accent colour | centred view switcher | left, tabs as on Windows |
| Form | left-aligned, no colons | boxed list on a grey page, no colons | centred, right-aligned labels with colons |
| Buttons | primary first | Cancel before the primary; borderless except the suggested one | primary first |
| Wording | sentence case ("Build dictionary", "Open file location") | title case | title case |
| Body text | 14px, as in WinUI | 11pt | 10pt |

- **GNOME** — JavaFX paints the round Adwaita-style window buttons itself (`WindowDecorationGnome.css` in the Linux graphics jar). The primary menu carries no Quit, so Ctrl+Q is bound on the scene. `HeaderBar` centres its centre slot between the side slots, not on the bar, so `balancingSpacer` puts a left spacer as wide as the menu button plus the window buttons.

## Window mechanics

- **Pages** are a `ToggleGroup` of two segments over a `StackPane`, not a `TabPane`. The group's listener re-selects the previous segment when the selected one is clicked, since a toggle group otherwise allows none and the window would go blank. Where the switcher leads the header (Windows, KDE) it moves to the left slot, because the centre slot keeps its child centred.
- **Header dragging**: on an extended stage only the `HeaderBar`'s own background drags the window, and a child blocks it unless it carries a `HeaderBar.dragType`. The switcher and GNOME's balancing spacer take `DRAGGABLE`, which leaves the buttons inside them clickable. JavaFX has no public hit test, so `MainFxmlLoadTest` reaches `Scene$ScenePeerListener.pickHeaderArea`, the one glass calls, through reflection.
- **The menu bar is built in code** (`AppMenus`), and hidden on GNOME, which has the primary menu instead.
- **The form is a column of `form-row` HBoxes**, not a `GridPane`, so the stylesheet alone can turn it into a right-aligned column, a left-aligned one or a boxed list.
- **The log is a disclosure**, closed at launch and opened by a failure. `resizeWindowForLog` grows or shrinks the window by its height, since the launch window is sized without it.
- **The status and progress bar** live in the footer and are hidden, not unmanaged: that box is also the spacer between the buttons.

## Logging

The GUI adds `UiLogAppender` and a file appender programmatically; `logback.xml` stays CLI-only.

- **`logging.LogFile.install`**, which the native macOS app's helper calls too, is a `RollingFileAppender` rolling daily: active file `app.log`, each day's predecessor compressed beside it as `app-{YYYY-MM-DD}.log.gz`, `maxHistory` 14 days, `totalSizeCap` 200 MB. It appends, so a crash reproduced on a second run keeps the evidence of the first. `cleanHistoryOnStart` is set because a rolling policy prunes only when it rolls, and a desktop app opened and closed within a day may go weeks without rolling. It is separate from `App` so it can be tested: `App` is in `sonar.coverage.exclusions`. A bare `LoggerContext` in a test needs `setMDCAdapter(new LogbackMDCAdapter())`, or every append fails on a null adapter.
- **`UiLogAppender`** buffers into a bounded queue the UI drains in batches. One `Platform.runLater` per event freezes the window. The drain `Timeline` parks itself after about 2 s idle, and `UiLogAppender.setWakeListener` restarts it, so an idle window is not held awake by a running animation.
- **`LogClipboard`** makes the pane's lines copyable (multiple selection, `Shortcut+C`, a Copy / Copy all context menu), because a `ListView` carries no copy behaviour of its own.
