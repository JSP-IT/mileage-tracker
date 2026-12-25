#!/usr/bin/env bash
# Builds the desktop packages of the current operating system into dist/, each with its own Java runtime:
#   Windows: a ZIP. macOS: a DMG and a ZIP. Linux: a DEB and a tar.gz.
# Then starts the application once from the package, with an empty database.
set -euo pipefail
cd "$(dirname "$0")/.."
version=$(sed -n 's/^version=//p' gradle.properties)
arch=$(uname -m)
case "$arch" in x86_64 | amd64) arch=x64 ;; arm64 | aarch64) arch=arm64 ;; esac
binaries=desktopApp/build/compose/binaries/main
app=$binaries/app
name=JSP-MileageTracker
gradle() { ./gradlew -PdesktopOnly --console=plain "$@"; }

try() {
  local data log
  data=$(mktemp -d)
  log=$(mktemp)
  MILEAGE_TRACKER_DATA=$data "$@" > "$log" 2>&1 &
  local pid=$!
  for _ in $(seq 60); do
    [ -f "$data/mileage.db" ] && break
    sleep 1
  done
  sleep 10
  cat "$log"
  test -f "$data/mileage.db" || { echo "The application did not open its database" >&2; exit 1; }
  kill -0 "$pid" || { echo "The application stopped by itself" >&2; exit 1; }
  if grep -q Exception "$log"; then exit 1; fi
  kill "$pid"
  echo "The application starts"
}

rm -rf dist && mkdir dist
case "$(uname -s)" in
  MINGW* | MSYS* | CYGWIN*)
    gradle :desktopApp:createDistributable
    (cd "$app" && powershell -NoProfile -Command "Compress-Archive -Path $name -DestinationPath $name.zip -Force")
    mv "$app/$name.zip" "dist/$name-$version-windows-$arch.zip"
    try "$app/$name/$name.exe"
    ;;
  Darwin)
    gradle :desktopApp:createDistributable :desktopApp:packageDmg
    ditto -c -k --keepParent "$app/$name.app" "dist/$name-$version-macos-$arch.zip"
    mv "$binaries"/dmg/*.dmg "dist/$name-$version-macos-$arch.dmg"
    try "$app/$name.app/Contents/MacOS/$name"
    ;;
  Linux)
    gradle :desktopApp:createDistributable :desktopApp:packageDeb
    tar -C "$app" -czf "dist/$name-$version-linux-$arch.tar.gz" "$name"
    mv "$binaries"/deb/*.deb "dist/mileage-tracker_${version}_linux-$arch.deb"
    # The virtual display has no OpenGL. Without this the application logs an exception before it draws in software.
    SKIKO_RENDER_API=SOFTWARE try xvfb-run -a "$app/$name/bin/$name"
    ;;
  *)
    echo "Unknown operating system: $(uname -s)" >&2
    exit 1
    ;;
esac
ls -l dist
