#!/bin/bash
# Builds the small vision-ocr helper that reads text with Apple's Vision framework (macOS only),
# into target/ beside the app's jar, where the app looks for it.
# It is built for both Apple Silicon and Intel Macs and joined into one universal file; the app
# starts it with "arch -arm64 -x86_64", so the half that suits the Mac runs.
# Needs the Swift compiler (Xcode or its command line tools: xcode-select --install).
set -euo pipefail
cd "$(dirname "$0")/.."
mkdir -p target
for architecture in arm64 x86_64; do
  swiftc -O -target "$architecture-apple-macos11" src/main/swift/VisionOcr.swift \
    -o "target/vision-ocr-$architecture"
done
lipo -create target/vision-ocr-arm64 target/vision-ocr-x86_64 -output target/vision-ocr
rm target/vision-ocr-arm64 target/vision-ocr-x86_64
echo "Made target/vision-ocr (Apple Silicon and Intel)"
