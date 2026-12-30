#!/usr/bin/env bash
#
# Builds the native macOS app, a SwiftUI front-end that drives the Java pipeline through a bundled
# helper, and the DMG a release ships it in.
#
# Usage:
#   scripts/package-macos.sh
#
# Run `mvn package` first. The app is for the processor the script runs on, which `uname -m` tells and
# the JDK has to match. SWIFTFLAGS is passed on to swiftc.
set -euo pipefail

readonly PROJECT_ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$PROJECT_ROOT"

readonly APP_NAME="Wiktionary to Kindle"
readonly MIN_MACOS="15.0"
readonly MIN_SDK=26
readonly BUILD_DIR="target/macos"
readonly APP="$BUILD_DIR/$APP_NAME.app"
readonly RESOURCES="$APP/Contents/Resources"
readonly RUNTIME="$RESOURCES/runtime"

# The set of scripts/package.sh, which explains it, without JavaFX.
readonly JDK_MODULES="java.base,java.desktop,java.naming,java.net.http,java.scripting,java.sql,java.logging,jdk.crypto.ec,jdk.localedata,jdk.unsupported"

log() { printf '\033[1;34m==>\033[0m %s\n' "$*"; }
die() { printf '\033[1;31merror:\033[0m %s\n' "$*" >&2; exit 1; }

find_app_jar() {
  local jar
  jar=$(find target -maxdepth 1 -name 'wiktionary-to-kindle-*.jar' ! -name '*sources*' -print | head -1)
  [[ -n "$jar" ]] || die "no shaded JAR in target/ — run 'mvn package' first"
  echo "$jar"
}

# SwiftUI's macros ship with Xcode only, so the command line tools cannot build the app.
select_xcode() {
  if [[ -z "${DEVELOPER_DIR:-}" && "$(xcode-select -p)" == *CommandLineTools* ]]; then
    export DEVELOPER_DIR="/Applications/Xcode.app/Contents/Developer"
  fi
  [[ -z "${DEVELOPER_DIR:-}" || -d "$DEVELOPER_DIR" ]] || die "Xcode not found at $DEVELOPER_DIR"

  # macOS draws the controls of the SDK an app was built with, so an older one builds without an error
  # and ships the previous look.
  local sdk
  sdk="$(xcrun --sdk macosx --show-sdk-version)"
  [[ "${sdk%%.*}" -ge "$MIN_SDK" ]] || die "the macOS $MIN_SDK SDK or later is needed, found $sdk"
}

asset_arch() {
  case "$(uname -m)" in
    arm64) echo "arm64" ;;
    x86_64) echo "x64" ;;
    *) die "unsupported processor: $(uname -m)" ;;
  esac
}

compile_app() {
  log "swiftc: compiling the app"
  # shellcheck disable=SC2086
  xcrun --sdk macosx swiftc -O -parse-as-library -swift-version 6 \
    -target "$(uname -m)-apple-macosx$MIN_MACOS" \
    -module-cache-path "$BUILD_DIR/module-cache" \
    -module-name WiktionaryToKindle \
    ${SWIFTFLAGS:-} \
    -o "$APP/Contents/MacOS/$APP_NAME" \
    macos/Sources/*.swift
}

build_runtime() {
  local java_home="$1"
  log "jlink: building the helper's runtime image"
  "$java_home/bin/jlink" \
    --add-modules "$JDK_MODULES" \
    --strip-debug \
    --no-header-files \
    --no-man-pages \
    --compress zip-6 \
    --output "$RUNTIME"
  # jlink writes the licences read-only, and an app that is not notarized has to have its quarantine
  # attribute removed by hand, which fails on read-only files.
  chmod -R u+w "$RUNTIME"
}

# The check scripts/package.sh runs on its own image: a missing TLS provider or missing locale data
# would only show once the app is installed.
verify_runtime() {
  local java_home="$1"
  local classes="$BUILD_DIR/probe-classes"
  log "verifying runtime image"
  rm -rf "$classes"
  mkdir -p "$classes"
  "$java_home/bin/javac" -nowarn -d "$classes" scripts/RuntimeProbe.java
  "$RUNTIME/bin/java" -cp "$classes:$RESOURCES/helper.jar" RuntimeProbe \
    javax.imageio.ImageIO \
    edu.self.w2k.helper.HelperMain || die "runtime image is incomplete — see the failure above"
}

build_dmg() {
  local dmg="$1"
  local contents="$BUILD_DIR/dmg" attempt
  log "hdiutil: building $(basename "$dmg")"
  rm -rf "$contents" "$BUILD_DIR"/wiktionary-to-kindle-*.dmg
  mkdir -p "$contents"
  ditto "$APP" "$contents/$APP_NAME.app"
  ln -s /Applications "$contents/Applications"
  # Now and then a CI runner answers "Resource busy", and the next attempt works.
  for attempt in 1 2 3; do
    hdiutil create -volname "$APP_NAME" -srcfolder "$contents" -format ULMO -ov "$dmg" && break
    [[ "$attempt" -lt 3 ]] || die "hdiutil could not build the DMG"
    sleep 5
  done
  rm -rf "$contents"
}

main() {
  local java_home jar version dmg
  java_home="${JAVA_HOME:-$(/usr/libexec/java_home)}"
  jar="$(find_app_jar)"
  version="$(basename "$jar" .jar)"
  version="${version#wiktionary-to-kindle-}"
  version="${version%-SNAPSHOT}"
  dmg="$BUILD_DIR/wiktionary-to-kindle-$version-macos-$(asset_arch).dmg"

  select_xcode
  rm -rf "$APP"
  mkdir -p "$APP/Contents/MacOS" "$RESOURCES"

  compile_app &
  local compiler=$!
  build_runtime "$java_home"
  cp "$jar" "$RESOURCES/helper.jar"
  verify_runtime "$java_home"
  wait "$compiler"

  cp assets/icon.icns "$RESOURCES/icon.icns"
  sed "s/VERSION/$version/" macos/Info.plist > "$APP/Contents/Info.plist"

  log "codesign: ad-hoc signature"
  codesign --force --sign - "$APP"
  codesign --verify --deep --strict "$APP"

  build_dmg "$dmg"

  log "done:"
  du -sh "$APP" "$dmg"
}

main "$@"
