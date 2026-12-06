#!/bin/sh
# Runs packaging/build-linux-app.sh inside a fresh container of the right system and copies what it
# makes to /out. The source is read from /source. It uses Eclipse Temurin's JDK, built to run on old
# and new Linux alike; on Alpine, Alpine's own OpenJDK, as Temurin's Alpine builds have no windows
# (they are "headless").
#   docker run --rm -v "$PWD:/source:ro" -v "$PWD/target/dist:/out" debian:12 \
#     sh /source/packaging/build-linux-in-container.sh tar deb
#   ... almalinux:9 ... rpm        ... alpine:3.20 ... alpine
set -eu
if command -v apt-get > /dev/null; then
  export DEBIAN_FRONTEND=noninteractive
  apt-get update -qq
  apt-get install -y -qq bash curl maven fakeroot binutils tesseract-ocr fontconfig fonts-dejavu-core > /dev/null
  SYSTEM=linux
elif command -v dnf > /dev/null; then
  dnf install -y -q bash tar gzip rpm-build binutils fontconfig dejavu-sans-fonts > /dev/null
  dnf install -y -q maven-openjdk17 > /dev/null 2>&1 || dnf install -y -q maven > /dev/null
  SYSTEM=linux
else
  apk add -q bash curl maven binutils tar fontconfig ttf-dejavu tesseract-ocr tesseract-ocr-data-eng \
    openjdk21-jdk openjdk21-jmods > /dev/null
  SYSTEM=alpine
fi
case "$(uname -m)" in
  x86_64) PROCESSOR=x64 ;;
  aarch64) PROCESSOR=aarch64 ;;
esac
if [ "$SYSTEM" = alpine ]; then
  export JAVA_HOME=/usr/lib/jvm/java-21-openjdk
else
  mkdir -p /opt/temurin
  curl -sSfL "https://api.adoptium.net/v3/binary/latest/21/ga/$SYSTEM/$PROCESSOR/jdk/hotspot/normal/eclipse" \
    | tar -xz -C /opt/temurin --strip-components=1
  export JAVA_HOME=/opt/temurin
fi
export PATH="$JAVA_HOME/bin:$PATH"
java -version 2>&1 | head -1

rm -rf /work
cp -r /source /work
rm -rf /work/target
cd /work
bash packaging/build-linux-app.sh "$@"
mkdir -p /out
cp target/dist/* /out/
