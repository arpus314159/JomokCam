set -euo pipefail

ROOT_DIR="$(pwd)"
SO_DIR="$ROOT_DIR/app/src/main/jniLibs/arm64-v8a"
SO_FILE="$SO_DIR/librust_core.so"
BACKUP_FILE="$SO_DIR/librust_core.so.bak"

test -d "$ROOT_DIR/rust_core" || { echo "rust_core missing"; exit 1; }
test -n "${ANDROID_NDK_HOME:-}" || { echo "ANDROID_NDK_HOME not set"; exit 1; }
command -v cargo >/dev/null 2>&1 || { echo "cargo not found"; exit 1; }

mkdir -p "$SO_DIR"

if [ -f "$SO_FILE" ]; then
    cp -f "$SO_FILE" "$BACKUP_FILE"
fi

restore_backup() {
    if [ -f "$BACKUP_FILE" ]; then
        mv -f "$BACKUP_FILE" "$SO_FILE"
        echo "Restored previous librust_core.so"
    fi
}

trap restore_backup ERR

pushd "$ROOT_DIR/rust_core" >/dev/null
cargo check --target aarch64-linux-android
cargo ndk -t arm64-v8a -o "$ROOT_DIR/app/src/main/jniLibs" build --release
popd >/dev/null

test -s "$SO_FILE" || { echo "Compiled librust_core.so is empty"; restore_backup; exit 1; }
rm -f "$BACKUP_FILE"
trap - ERR

"$ROOT_DIR/gradlew" assembleDebug

if command -v adb >/dev/null 2>&1 && adb get-state >/dev/null 2>&1; then
    adb install -r "$ROOT_DIR"/app/build/outputs/apk/debug/*.apk
fi
