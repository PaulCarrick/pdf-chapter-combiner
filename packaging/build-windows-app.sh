#!/bin/bash
# Builds the Windows app (a folder with "PDF Chapter Combiner.exe" and its own small Java runtime)
# and zips it as target/dist/PDF-Chapter-Combiner-Windows.zip. Run it on Windows, in Git Bash,
# with a JDK 17 or newer (for jpackage) and Maven; GitHub Actions runs it for each release
# (.github/workflows/windows.yml). jpackage cannot build a Windows app on another system.
set -euo pipefail

cd "$(dirname "$0")/.."
NAME="PDF Chapter Combiner"
VERSION="$(mvn -q -B help:evaluate -Dexpression=project.version -DforceStdout)"
DIST="target/dist"
WORK="target/packaging"

mvn -q -B package
rm -rf "$WORK" "$DIST/$NAME" "$DIST/PDF-Chapter-Combiner-Windows.zip"
mkdir -p "$WORK/input" "$DIST"
cp target/pdf-chapter-combiner.jar "$WORK/input/"

java packaging/MakeIcon.java "$WORK/AppIcon.iconset"
java packaging/MakeWindowsIcon.java "$WORK/AppIcon.iconset" "$WORK/AppIcon.ico"

jpackage \
    --type app-image \
    --name "$NAME" \
    --app-version "$VERSION" \
    --vendor "PDF Chapter Combiner" \
    --description "Combine PDF files into one, each file a chapter with its own bookmark." \
    --input "$WORK/input" \
    --main-jar pdf-chapter-combiner.jar \
    --main-class io.github.paulcarrick.pdfchaptercombiner.Main \
    --icon "$WORK/AppIcon.ico" \
    --add-modules java.base,java.desktop,java.logging,java.prefs,jdk.unsupported \
    --jlink-options "--strip-debug --no-man-pages --no-header-files" \
    --dest "$DIST"
echo "Made $DIST/$NAME"

# PowerShell 7 (pwsh) where there is one: Windows PowerShell 5 writes the paths in the zip with
# backslashes, which other unzip tools do not take as folders.
POWERSHELL="$(command -v pwsh || command -v powershell)"
(cd "$DIST" && "$POWERSHELL" -NoProfile -Command "Compress-Archive -Path '$NAME' -DestinationPath 'PDF-Chapter-Combiner-Windows.zip'")
echo "Made $DIST/PDF-Chapter-Combiner-Windows.zip"
