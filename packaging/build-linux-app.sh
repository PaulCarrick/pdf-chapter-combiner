#!/bin/bash
# Builds PDF Chapter Combiner for Linux, for this computer's processor (x86_64 or aarch64), into
# target/dist. Name what to build (all of them, without names, but alpine):
#   tar     PDF-Chapter-Combiner-Linux-<arch>.tar.gz, to unpack anywhere and run on glibc Linux
#           (Debian, Ubuntu, Fedora, RHEL, Amazon Linux, openSUSE ...)
#   deb     pdf-chapter-combiner_<amd64|arm64>.deb, for Debian and Ubuntu (needs dpkg-deb, fakeroot)
#   rpm     pdf-chapter-combiner.<arch>.rpm, for Fedora, RHEL, Amazon Linux, openSUSE (needs rpmbuild)
#   alpine  PDF-Chapter-Combiner-Alpine-<arch>.tar.gz, on Alpine with a JDK built for it (musl)
# Each carries its own small Java runtime. Build with Eclipse Temurin's JDK (built to run on old and
# new Linux alike), not a distribution's own, which needs that distribution's C library; and build the
# deb on Debian and the rpm on an RPM distribution, so the libraries they ask for have the names
# those systems use. packaging/build-linux-in-container.sh does all that in a container, and GitHub
# Actions runs it for each release (.github/workflows/linux.yml).
# Needs a JDK 17 or newer (for jpackage), Maven and objcopy (binutils).
set -euo pipefail

cd "$(dirname "$0")/.."
NAME="PDF Chapter Combiner"
PACKAGE="pdf-chapter-combiner"
# Without colour codes, which some Maven versions add even in batch mode.
VERSION="$(mvn -q -B -Dstyle.color=never help:evaluate -Dexpression=project.version -DforceStdout \
  | sed 's/\x1b\[[0-9;]*m//g')"
DIST="target/dist"
WORK="target/packaging"
KINDS=("$@")
if [[ ${#KINDS[@]} -eq 0 ]]; then
  KINDS=(tar deb rpm)
fi
wants() {
  [[ " ${KINDS[*]} " == *" $1 "* ]]
}
case "$(uname -m)" in
  x86_64 | amd64) ARCHITECTURE="x86_64"; DEBIAN_ARCHITECTURE="amd64" ;;
  aarch64 | arm64) ARCHITECTURE="aarch64"; DEBIAN_ARCHITECTURE="arm64" ;;
  *) echo "Unknown processor: $(uname -m)" >&2; exit 1 ;;
esac

mvn -q -B package
rm -rf "$WORK"
mkdir -p "$WORK/input" "$DIST"
cp target/pdf-chapter-combiner.jar "$WORK/input/"
java packaging/MakeIcon.java "$WORK/AppIcon.iconset"
cp "$WORK/AppIcon.iconset/icon_256x256.png" "$WORK/$PACKAGE.png"

COMMON=(
  --name "$NAME"
  --app-version "$VERSION"
  --vendor "PDF Chapter Combiner"
  --description "Combine PDF files into one, each file a chapter with its own bookmark."
  --input "$WORK/input"
  --main-jar pdf-chapter-combiner.jar
  --main-class io.github.paulcarrick.pdfchaptercombiner.Main
  --icon "$WORK/$PACKAGE.png"
  --add-modules java.base,java.desktop,java.logging,java.prefs,jdk.unsupported
  --jlink-options "--strip-debug --no-man-pages --no-header-files"
)

# The app to unpack and run: a folder with bin/"PDF Chapter Combiner" and its own Java.
if wants tar || wants alpine; then
  jpackage --type app-image "${COMMON[@]}" --dest "$WORK/image"
  if wants alpine; then
    ARCHIVE="$DIST/PDF-Chapter-Combiner-Alpine-$ARCHITECTURE.tar.gz"
  else
    ARCHIVE="$DIST/PDF-Chapter-Combiner-Linux-$ARCHITECTURE.tar.gz"
  fi
  tar -C "$WORK/image" -czf "$ARCHIVE" "$NAME"
  echo "Made $ARCHIVE"
fi

# Packages that install into /opt/pdf-chapter-combiner with an entry in the applications menu. They
# also ask for fontconfig and a font: Java draws nothing without one, and servers may have none.
PACKAGE_OPTIONS=(
  --linux-package-name "$PACKAGE"
  --linux-shortcut
  --linux-menu-group "Office"
  --about-url "https://github.com/PaulCarrick/pdf-chapter-combiner"
  --resource-dir packaging/linux
)

if wants deb; then
  jpackage --type deb "${COMMON[@]}" "${PACKAGE_OPTIONS[@]}" \
    --linux-app-category "text" \
    --linux-package-deps "fontconfig, fonts-dejavu-core" \
    --linux-deb-maintainer "PaulCarrick@users.noreply.github.com" \
    --dest "$WORK/deb"
  mv "$WORK/deb/"*.deb "$DIST/${PACKAGE}_$DEBIAN_ARCHITECTURE.deb"
  echo "Made $DIST/${PACKAGE}_$DEBIAN_ARCHITECTURE.deb"
fi

if wants rpm; then
  jpackage --type rpm "${COMMON[@]}" "${PACKAGE_OPTIONS[@]}" \
    --linux-app-category "Office" \
    --linux-rpm-license-type "MIT" \
    --linux-package-deps "fontconfig, dejavu-sans-fonts" \
    --dest "$WORK/rpm"
  mv "$WORK/rpm/"*.rpm "$DIST/$PACKAGE.$ARCHITECTURE.rpm"
  echo "Made $DIST/$PACKAGE.$ARCHITECTURE.rpm"
fi
