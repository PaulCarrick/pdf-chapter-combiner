#!/bin/sh
# Installs a Linux build of PDF Chapter Combiner on this system (run it as root in a fresh
# container of the distribution to test), starts the app on a virtual screen (Xvfb) and checks
# that it is still running after 20 seconds with no error. Used by .github/workflows/linux.yml.
#   test-linux-package.sh pdf-chapter-combiner_amd64.deb
#   test-linux-package.sh pdf-chapter-combiner.x86_64.rpm
#   test-linux-package.sh PDF-Chapter-Combiner-Linux-x86_64.tar.gz   (or the Alpine one)
set -eu
FILE="$1"
LAUNCHER="/opt/pdf-chapter-combiner/bin/PDF Chapter Combiner"

case "$FILE" in
  *.deb)
    export DEBIAN_FRONTEND=noninteractive
    apt-get update -qq
    apt-get install -y -qq "$(realpath "$FILE")" xvfb > /dev/null
    ;;
  *.rpm)
    dnf install -y -q "$(realpath "$FILE")" xorg-x11-server-Xvfb > /dev/null
    ;;
  *Alpine*.tar.gz)
    # The libraries Java's windows need on Alpine (the README lists them for users).
    apk add -q xvfb fontconfig ttf-dejavu libx11 libxext libxi libxrender libxtst alsa-lib freetype \
      giflib libjpeg-turbo lcms2 libpng > /dev/null
    mkdir -p /opt/pdf-chapter-combiner
    tar -xzf "$FILE" -C /opt/pdf-chapter-combiner --strip-components=1
    ;;
  *.tar.gz)
    if command -v apt-get > /dev/null; then
      export DEBIAN_FRONTEND=noninteractive
      apt-get update -qq
      apt-get install -y -qq xvfb libfreetype6 fontconfig libx11-6 libxext6 libxrender1 libxtst6 libxi6 > /dev/null
    elif command -v dnf > /dev/null; then
      dnf install -y -q xorg-x11-server-Xvfb freetype fontconfig libX11 libXext libXrender libXtst libXi > /dev/null
    else
      zypper --non-interactive install xorg-x11-server-Xvfb libfreetype6 fontconfig dejavu-fonts libX11-6 \
        libXext6 libXrender1 libXtst6 libXi6 gzip tar > /dev/null
    fi
    mkdir -p /opt/pdf-chapter-combiner
    tar -xzf "$FILE" -C /opt/pdf-chapter-combiner --strip-components=1
    ;;
  *) echo "Unknown kind of file: $FILE" >&2; exit 1 ;;
esac

test -x "$LAUNCHER"
/opt/pdf-chapter-combiner/lib/runtime/bin/java -version 2>&1 | head -1
if ls /usr/share/applications/*pdf-chapter-combiner*.desktop > /dev/null 2>&1; then
  echo "Menu entry: $(ls /usr/share/applications/*pdf-chapter-combiner*.desktop)"
fi

Xvfb :99 -screen 0 1280x800x24 > /dev/null 2>&1 &
sleep 3
set +e
DISPLAY=:99 timeout 20 "$LAUNCHER" > /tmp/app.log 2>&1
STATUS=$?
set -e
# timeout stops it after 20 seconds: 124 from GNU timeout, 143 (stopped) from BusyBox's on Alpine.
if [ "$STATUS" -ne 124 ] && [ "$STATUS" -ne 143 ]; then
  cat /tmp/app.log
  echo "The app closed by itself (exit $STATUS)." >&2
  exit 1
fi
if grep -E "Exception|Error" /tmp/app.log; then
  echo "The app reported an error." >&2
  exit 1
fi
echo "The app was still running after 20 seconds, with no error."
