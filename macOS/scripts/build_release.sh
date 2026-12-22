#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "$0")/.." && pwd)"
PROJECT_DIR="$(cd "$ROOT_DIR/.." && pwd)"
BUILD_DIR="$ROOT_DIR/build"
RELEASE_DIR="$ROOT_DIR/release"
APP_NAME="轻水印"
APP_BUNDLE="$RELEASE_DIR/${APP_NAME}.app"
DMG_PATH="$RELEASE_DIR/LiteMark-v1.0.0-macOS-arm64.dmg"
SDK_PATH="$(xcrun --show-sdk-path)"

rm -rf "$BUILD_DIR" "$RELEASE_DIR"
mkdir -p "$BUILD_DIR" "$RELEASE_DIR"

echo "1) Compiling and running native macOS Core tests..."
swiftc -O -target arm64-apple-macosx14.0 -sdk "$SDK_PATH" \
  "$ROOT_DIR"/Sources/Core/*.swift \
  "$ROOT_DIR/Tests/main.swift" \
  -o "$BUILD_DIR/run_tests"
"$BUILD_DIR/run_tests" "$PROJECT_DIR/docs/samples"

echo "2) Generating native macOS .icns app icon..."
swiftc -O -target arm64-apple-macosx14.0 -sdk "$SDK_PATH" \
  "$ROOT_DIR/scripts/generate_icon.swift" \
  -o "$BUILD_DIR/generate_icon"
"$BUILD_DIR/generate_icon" "$BUILD_DIR/icon_1024.png"

ICONSET="$BUILD_DIR/AppIcon.iconset"
mkdir -p "$ICONSET"
for s in 16 32 128 256 512; do
  sips -z "$s" "$s" "$BUILD_DIR/icon_1024.png" --out "$ICONSET/icon_${s}x${s}.png" >/dev/null
  s2=$((s * 2))
  sips -z "$s2" "$s2" "$BUILD_DIR/icon_1024.png" --out "$ICONSET/icon_${s}x${s}@2x.png" >/dev/null
done
iconutil -c icns "$ICONSET" -o "$BUILD_DIR/AppIcon.icns"

echo "3) Compiling optimized arm64 SwiftUI app binary..."
swiftc -O -target arm64-apple-macosx14.0 -sdk "$SDK_PATH" \
  -parse-as-library \
  "$ROOT_DIR"/Sources/Core/*.swift \
  "$ROOT_DIR"/Sources/App/*.swift \
  -o "$BUILD_DIR/LiteMark"

echo "4) Assembling ${APP_NAME}.app bundle..."
mkdir -p "$APP_BUNDLE/Contents/MacOS" "$APP_BUNDLE/Contents/Resources"
cp "$BUILD_DIR/LiteMark" "$APP_BUNDLE/Contents/MacOS/LiteMark"
chmod +x "$APP_BUNDLE/Contents/MacOS/LiteMark"
cp "$BUILD_DIR/AppIcon.icns" "$APP_BUNDLE/Contents/Resources/AppIcon.icns"
printf "APPL????" > "$APP_BUNDLE/Contents/PkgInfo"

cat > "$APP_BUNDLE/Contents/Info.plist" <<'PLIST'
<?xml version="1.0" encoding="UTF-8"?>
<!DOCTYPE plist PUBLIC "-//Apple//DTD PLIST 1.0//EN" "http://www.apple.com/DTDs/PropertyList-1.0.dtd">
<plist version="1.0">
<dict>
    <key>CFBundleName</key>
    <string>轻水印</string>
    <key>CFBundleDisplayName</key>
    <string>轻水印</string>
    <key>CFBundleIdentifier</key>
    <string>com.litemark.macos</string>
    <key>CFBundleVersion</key>
    <string>1</string>
    <key>CFBundleShortVersionString</key>
    <string>1.0.0</string>
    <key>CFBundleExecutable</key>
    <string>LiteMark</string>
    <key>CFBundleIconFile</key>
    <string>AppIcon</string>
    <key>CFBundlePackageType</key>
    <string>APPL</string>
    <key>LSMinimumSystemVersion</key>
    <string>14.0</string>
    <key>NSHighResolutionCapable</key>
    <true/>
    <key>NSSupportsAutomaticGraphicsSwitching</key>
    <true/>
    <key>CFBundleDevelopmentRegion</key>
    <string>zh_CN</string>
    <key>CFBundleLocalizations</key>
    <array>
        <string>zh_CN</string>
        <string>en</string>
    </array>
</dict>
</plist>
PLIST

echo "5) Ad-hoc signing (zero network entitlements)..."
codesign --force --deep --sign - "$APP_BUNDLE"
codesign --verify --deep --strict "$APP_BUNDLE"

echo "6) Creating DMG installer..."
DMG_STAGE="$BUILD_DIR/dmg_stage"
mkdir -p "$DMG_STAGE"
cp -R "$APP_BUNDLE" "$DMG_STAGE/"
ln -s /Applications "$DMG_STAGE/Applications"
hdiutil create -volname "轻水印 LiteMark" -srcfolder "$DMG_STAGE" -ov -format UDZO "$DMG_PATH" >/dev/null

echo "7) Auditing binary, architecture, and linked libraries..."
file "$APP_BUNDLE/Contents/MacOS/LiteMark"
du -sh "$APP_BUNDLE"
ls -lh "$DMG_PATH"
otool -L "$APP_BUNDLE/Contents/MacOS/LiteMark"
echo "=== DONE ==="
