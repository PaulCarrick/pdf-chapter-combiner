#!/bin/bash
# Builds "PDF Chapter Combiner.app" (and, with --dmg, a disk image to share) in target/dist.
# The app carries its own small Java runtime, so it runs on Macs without Java installed.
# Needs a JDK 17 or newer (for jpackage) and Maven.
set -euo pipefail

cd "$(dirname "$0")/.."
NAME="PDF Chapter Combiner"
VERSION="$(mvn -q -B help:evaluate -Dexpression=project.version -DforceStdout)"
DIST="target/dist"
WORK="target/packaging"

mvn -q -B package
packaging/build-vision-helper.sh
rm -rf "$WORK" "$DIST/$NAME.app"
mkdir -p "$WORK/input" "$DIST"
cp target/pdf-chapter-combiner.jar "$WORK/input/"
cp target/vision-ocr "$WORK/input/"

java packaging/MakeIcon.java "$WORK/AppIcon.iconset"
iconutil -c icns "$WORK/AppIcon.iconset" -o "$WORK/AppIcon.icns"

jpackage \
    --type app-image \
    --name "$NAME" \
    --app-version "$VERSION" \
    --vendor "PDF Chapter Combiner" \
    --description "Combine PDF files into one, each file a chapter with its own bookmark." \
    --input "$WORK/input" \
    --main-jar pdf-chapter-combiner.jar \
    --main-class io.github.paulcarrick.pdfchaptercombiner.Main \
    --icon "$WORK/AppIcon.icns" \
    --mac-package-identifier io.github.paulcarrick.pdfchaptercombiner \
    --mac-package-name "PDF Combiner" \
    --add-modules java.base,java.desktop,java.logging,java.prefs,jdk.unsupported \
    --jlink-options "--strip-debug --no-man-pages --no-header-files" \
    --java-options "-Dapple.awt.application.appearance=NSAppearanceNameAqua" \
    --dest "$DIST"
# Sign it for this Mac ("ad hoc", no Apple developer account). jpackage leaves a signature that
# does not match the bundle, and macOS then says the app "is damaged and can't be opened".
# The helper first: some jpackage versions strip its signature, and an Apple Silicon Mac kills
# code that is not signed. (--deep does not reach it, as it sits among the app's files.)
codesign --force --sign - "$DIST/$NAME.app/Contents/app/vision-ocr"
codesign --force --deep --sign - "$DIST/$NAME.app"
codesign --verify --deep --strict "$DIST/$NAME.app"
echo "Made $DIST/$NAME.app"

if [[ "${1:-}" == "--dmg" ]]; then
  # Made with hdiutil from a copy of the signed app beside a link to Applications. (jpackage's own
  # disk image changes the app after it is signed, so macOS would call the downloaded app damaged.)
  # A name without spaces or version, so a link to the latest release's disk image never changes.
  # The app is for the processor of the Java that built it: an Intel (x86_64) Java makes the
  # Intel Mac disk image.
  ARCHITECTURE="$(java -XshowSettings:properties -version 2>&1 | awk '/os.arch/ {print $3}')"
  if [[ "$ARCHITECTURE" == "x86_64" || "$ARCHITECTURE" == "amd64" ]]; then
    DMG="$DIST/PDF-Chapter-Combiner-Intel.dmg"
  else
    DMG="$DIST/PDF-Chapter-Combiner.dmg"
  fi
  rm -rf "$WORK/dmg" "$DMG"
  mkdir -p "$WORK/dmg"
  ditto "$DIST/$NAME.app" "$WORK/dmg/$NAME.app"
  ln -s /Applications "$WORK/dmg/Applications"
  hdiutil create -quiet -volname "$NAME" -srcfolder "$WORK/dmg" -format UDZO "$DMG"
  echo "Made $DMG"
fi
