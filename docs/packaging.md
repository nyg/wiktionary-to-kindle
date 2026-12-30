# Packaging, CI and release

## Packaging

`scripts/package.sh` runs jlink then jpackage. One bash script covers Windows and Linux, since Windows runners provide bash. `scripts/package-macos.sh` builds the macOS app and its DMG, see [`macos.md`](macos.md).

- **The JDK module list** was computed with `jdeps --print-module-deps`, plus four modules static analysis cannot see: `jdk.crypto.ec` (without it every HTTPS request fails at handshake), `jdk.localedata` (without it language names degrade to bare uppercase codes), `java.logging` and `jdk.unsupported`. The first two fail *silently*, which is why both scripts run `scripts/RuntimeProbe.java` inside the image they have just linked. Its arguments are the classes the app has to find there.
- **JavaFX is excluded from the shaded JAR** (`artifactSet` exclude in the shade config). JavaFX resolves to platform-classified native artifacts, so bundling it would tie the CLI JAR to whichever OS built it.
- **The shade config filters `module-info.class`.** atlantafx-base is an explicit module, and its descriptor at the root of the fat JAR would make the JAR claim to be `atlantafx.base`.
- **Only classified JavaFX jars are real modules.** The unclassified ones are ~300-byte stubs that shadow them on the module path, so the script selects by presence of `module-info.class`.
- **Use `$PATH_SEPARATOR`** in module paths and classpaths; Windows uses `;`.
- **The script takes one or more types** (`scripts/package.sh app-image exe`, `scripts/package.sh deb rpm`), defaulting to `detect_default_type` for the host. Collecting the JavaFX modules, linking the runtime image and running the probe happen once; only `jpackage` runs per type. `rm -rf "$OUTPUT_DIR"` therefore lives in `main`, **before** the loop: inside `build_package` it deletes the previous type's output, and a two-type run publishes one file.
- **`platform_arguments` takes the type**, because installer flags are type-specific: `--win-menu --win-dir-chooser --win-per-user-install --win-shortcut` apply to `msi` and `exe` but not to `app-image`, and `--linux-rpm-license-type` only to `rpm`. The Windows `exe` is deliberately per-user (no admin rights, no UAC prompt, as with Scoop) and unsigned, so SmartScreen prompts on first run. Both are documented rather than solved.
- **`--linux-package-name` is pinned to the slug.** jpackage derives it from `--name`, which is `Wiktionary to Kindle`, and deb and rpm names admit neither spaces nor capitals. The pinned value is also the name the uninstall instructions document.
- **jpackage cannot produce a portable single-file `.exe`.** The `exe` type is a WiX-built installer; the app-image is always a directory of launcher, `runtime/` and `app/`, which is what the Scoop ZIP carries. The two Windows assets are alternatives, not duplicates. jpackage 24 and later accept WiX v3, v4 and v5 and pick the newest installed; the runner image ships v3.14 off the `PATH`, so `release.yml` adds it by globbing `C:\Program Files (x86)\WiX Toolset v*\bin`.
- **The script derives the version** by stripping the `wiktionary-to-kindle-` prefix off the built JAR's filename, so that literal must keep matching the pom's artifactId.

## CI

- **`java-ci.yaml`** — `ci` calls the Maven CI workflow of `nyg/workflows`, which runs `mvn verify` under `xvfb-run` on Ubuntu. `package` builds the macOS DMG on Apple Silicon and on Intel, and the Windows `app-image`. The DMGs are kept for a week as artifacts of the run, to try a PR's app on a Mac. `exe`, `deb` and `rpm` are release-only: a WiX, `fakeroot` or `rpmbuild` breakage surfaces when a release is cut, not in a PR.
- **The macOS runners are pinned to `macos-26` and `macos-26-intel`**, in `release.yml` too, because their Xcode decides how the app looks. Moving to a newer image changes the controls, so look at the app after it.
- **Every workflow that sets up Java reads the JDK from `.tool-versions`**, which Renovate bumps. `release.yml` must keep reading it: jlink builds the shipped runtime from the build JDK, so a floating `25` would ship a runtime the `package` job never probed.
- **`screenshots.yml`** — captures the real main window on macOS for the README's `assets/screenshots/macos.png`. It runs `ScreenshotLauncher`, a test-sources `main` that opens the window through `App.showMainWindow` with English and Greek already picked and prints `SCREENSHOT READY` once kaikki's language list has arrived, then grabs that one window with `screencapture -l`, which keeps the shadow macOS draws around it. The workflow runs by hand and on PRs that touch it or the launcher. Nothing commits its output: after a UI change, run it and copy the `screenshots` artifact into `assets/screenshots/`.

## Release

`release.yml` is a `workflow_dispatch` with a bump choice. It bumps through `maven-release-plugin` (hence the `-SNAPSHOT` version and the `<scm>` block), builds the two DMGs, the Windows installer and Scoop ZIP, the deb, the rpm and the portable JAR, publishes, then dispatches to `nyg/homebrew-tap` and pushes a manifest to `nyg/scoop-bucket`. `RELEASE_TOKEN` needs write access to all three repos.

- **The `linux` matrix leg** produces the deb, the rpm **and** the cross-platform JAR, which just needs some runner. It `apt-get install`s `fakeroot` and `rpm` rather than trusting the image inventory.
- **Asset names** are `wiktionary-to-kindle-<version>-<os>-<arch>.<ext>`: `…-macos-arm64.dmg`, `…-macos-x64.dmg`, `…-windows-x64.exe`, `…-windows-x64-scoop.zip`, `…-linux-x64.deb`, `…-linux-x64.rpm`, and the plain `wiktionary-to-kindle-<version>.jar`. jpackage's own names differ on every platform (`wiktionary-to-kindle_X.Y.Z_amd64.deb`, `Wiktionary to Kindle-X.Y.Z.exe`), so those build steps rename by extension glob. `scripts/package-macos.sh` gives the DMG its final name.
- **Every reference interpolates `VERSION`** from a step-level `env`: the rename steps, the JAR copy, the 7z output, `gh release create`, both `sha256sum` inputs and the Scoop manifest url. Only the DMGs and the Scoop ZIP are hashed; nothing downstream consumes the others.
- **The dispatch to `nyg/homebrew-tap` carries both DMG checksums**: `dmg_sha256` for Apple Silicon, which kept its name from when it was the only one, and `dmg_x64_sha256` for Intel.
- **Renaming an asset** means updating the Homebrew cask in `nyg/homebrew-tap` too, and only **after** a release has published under the new name. The Scoop bucket regenerates itself.
- **The release notes are generated, then appended to.** `git-cliff` writes the changelog, and the `Append install guidance` step adds the Installing section as a heredoc. Filenames in it are written with a literal `VERSION` and rewritten by one `sed` on `wiktionary-to-kindle-VERSION`; a filename that does not start that way needs its own substitution.
