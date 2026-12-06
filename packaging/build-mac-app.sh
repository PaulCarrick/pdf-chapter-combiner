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
codesign --force --deep --sign - "$DIST/$NAME.app"
codesign --verify --deep --strict "$DIST/$NAME.app"
echo "Made $DIST/$NAME.app"

if [[ "${1:-}" == "--dmg" ]]; then
  # Made from the finished app, in a folder of its own: jpackage clears the folder it writes a
  # disk image to, which would delete the app.
  rm -rf "$WORK/dmg" "$DIST/$NAME-$VERSION.dmg"
  jpackage --type dmg --name "$NAME" --app-version "$VERSION" \
    --app-image "$DIST/$NAME.app" --dest "$WORK/dmg"
  mv "$WORK/dmg/$NAME-$VERSION.dmg" "$DIST/"
  echo "Made $DIST/$NAME-$VERSION.dmg"
fi
