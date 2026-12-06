#!/bin/bash
# Builds the small vision-ocr helper that reads text with Apple's Vision framework (macOS only),
# into target/ beside the app's jar, where the app looks for it.
# Needs the Swift compiler (Xcode or its command line tools: xcode-select --install).
set -euo pipefail
cd "$(dirname "$0")/.."
mkdir -p target
swiftc -O src/main/swift/VisionOcr.swift -o target/vision-ocr
echo "Made target/vision-ocr"
