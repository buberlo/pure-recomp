#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")/.." && . tools/android_env.sh

usage() {
  sed -n '2,25p' "$0"
  exit 2
}

MODE="${1:-apk}"
ISO="${PURE_ISO:-}"
BUILD_TYPE="${PURE_ANDROID_BUILD_TYPE:-RelWithDebInfo}"
GRADLE_TASK="assembleDebug"
case "$MODE" in
  apk|debug) GRADLE_TASK="assembleDebug" ;;
  release) GRADLE_TASK="assembleRelease"; BUILD_TYPE=Release ;;
  codegen)
    [ -n "$ISO" ] || { echo "set PURE_ISO=/path/to/UCUS-98612.iso for codegen"; exit 1; }
    ;;
  configure|native) ;;
  *) usage ;;
esac

need() {
  command -v "$1" >/dev/null 2>&1 || { echo "missing $1 on PATH"; exit 1; }
}

ensure_vendor() {
  bash tools/vendor_setup.sh
}

ensure_sdl3_sources() {
  mkdir -p "$(dirname "$SDL3_ROOT")"
  if [ ! -f "$SDL3_ROOT/CMakeLists.txt" ]; then
    need curl
    need tar
    archive="$PURE_ROOT/_deps/downloads/SDL3-$SDL3_VERSION.tar.gz"
    mkdir -p "$(dirname "$archive")"
    if [ ! -f "$archive" ]; then
      echo "downloading SDL3 $SDL3_VERSION"
      curl -fsSL "https://github.com/libsdl-org/SDL/releases/download/release-$SDL3_VERSION/SDL3-$SDL3_VERSION.tar.gz" -o "$archive"
    fi
    rm -rf "$SDL3_ROOT"
    tar -xf "$archive" -C "$(dirname "$SDL3_ROOT")"
    extracted="$(dirname "$SDL3_ROOT")/SDL3-$SDL3_VERSION"
    if [ "$extracted" != "$SDL3_ROOT" ] && [ -d "$extracted" ]; then
      mv "$extracted" "$SDL3_ROOT"
    fi
  fi
}

ensure_android_sdk() {
  [ -n "${ANDROID_HOME:-}" ] || { echo "set ANDROID_HOME to the Android SDK"; exit 1; }
  [ -n "${ANDROID_NDK_HOME:-}" ] || { echo "set ANDROID_NDK_HOME to the Android NDK (r27+)"; exit 1; }
  export PATH="$ANDROID_HOME/cmdline-tools/latest/bin:$ANDROID_HOME/platform-tools:$PATH"
}

ensure_font_assets() {
  mkdir -p "$PURE_ANDROID_FONT_DIR"
  . vendor/portablekit/packaging/sources.sh
  fetch() {
    local name=$1 url=$2 sha=$3
    local path="$PURE_ANDROID_FONT_DIR/$name"
    if [ -f "$path" ]; then
      local got
      got=$(sha256sum "$path" | awk '{print $1}')
      [ "$got" = "$sha" ] && return 0
    fi
    echo "fetching $name"
    curl -fsSL "$url" -o "$path.part"
    got=$(sha256sum "$path.part" | awk '{print $1}')
    [ "$got" = "$sha" ] || { echo "SHA-256 mismatch for $name"; exit 1; }
    mv "$path.part" "$path"
  }
  fetch NotoSansCJKjp-Regular.otf "$NOTO_CJK_URL" "$NOTO_CJK_SHA256"
  fetch NotoSansCJK-LICENSE.txt "$NOTO_CJK_LICENSE_URL" "$NOTO_CJK_LICENSE_SHA256"
  mkdir -p android/app/src/main/assets/fonts android/app/src/main/assets/licenses
  cp "$PURE_ANDROID_FONT_DIR/NotoSansCJKjp-Regular.otf" android/app/src/main/assets/fonts/
  cp "$PURE_ANDROID_FONT_DIR/NotoSansCJK-LICENSE.txt" android/app/src/main/assets/licenses/NotoSansCJK-OFL.txt
  cp packaging/THIRD_PARTY_NOTICES.md android/app/src/main/assets/licenses/THIRD_PARTY_NOTICES.md 2>/dev/null || true
}

run_codegen() {
  [ -f "$ISO" ] || { echo "ISO not found: $ISO"; exit 1; }
  ensure_vendor
  HOST_BUILD="${PURE_HOST_BUILD:-build/host-tools}"
  if [ ! -x "$HOST_BUILD/portablekit/psp_recomp" ]; then
    cmake -S . -B "$HOST_BUILD" -G Ninja -DCMAKE_BUILD_TYPE=Release
    cmake --build "$HOST_BUILD" --target psp_analyze psp_recomp -j"$(nproc)"
  fi
  mkdir -p out/analysis
  ELF=game/EBOOT.ELF
  if [ ! -f "$ELF" ]; then
  echo "prepare game/ from ISO with tools/setup_game.sh first"
    exit 1
  fi
  rm -rf generated
  "$HOST_BUILD/portablekit/psp_recomp" "$ELF" --auto generated 0x08804000
  echo "generated $(ls generated/*.cpp 2>/dev/null | wc -l) units"
}

ensure_gradle_wrapper() {
  if [ -x android/gradlew ]; then return 0; fi
  need gradle
  (cd android && gradle wrapper --gradle-version 8.11.1)
}

build_apk() {
  need java
  need ninja
  need cmake
  [ -n "${PORTABLEKIT_GLSLANG:-}" ] || { echo "install glslangValidator (apt install glslang-tools or Vulkan SDK)"; exit 1; }
  ensure_vendor
  ensure_sdl3_sources
  ensure_android_sdk
  ensure_font_assets
  ensure_gradle_wrapper
  version_name=$(git describe --tags --always --dirty 2>/dev/null || echo 0.3.0)
  version_code=$(git rev-list --count HEAD 2>/dev/null || echo 1)
  (
    cd android
    SDL3_ROOT="$SDL3_ROOT" PORTABLEKIT_GLSLANG="$PORTABLEKIT_GLSLANG" \
      ./gradlew "$GRADLE_TASK" \
      -PPURE_ANDROID_BUILD_TYPE="$BUILD_TYPE" \
      -PPURE_VERSION_NAME="$version_name" \
      -PPURE_VERSION_CODE="$version_code"
  )
  out_dir="android/app/build/outputs/apk"
  if [ "$GRADLE_TASK" = assembleRelease ]; then
    find "$out_dir/release" -name '*.apk' -print
  else
    find "$out_dir/debug" -name '*.apk' -print
  fi
}

case "$MODE" in
  codegen) run_codegen ;;
  configure)
    ensure_vendor
    ensure_sdl3_sources
    ensure_android_sdk
    ensure_gradle_wrapper
    echo "ready; run: PURE_ISO=/path/to.iso $0 codegen && $0 apk"
    ;;
  native)
    ensure_vendor
    ensure_sdl3_sources
    ensure_android_sdk
    ensure_font_assets
    toolchain="$ANDROID_NDK_HOME/build/cmake/android.toolchain.cmake"
  cmake -S android/app/src/main/cpp -B build/android-native \
      -G Ninja \
      -DCMAKE_TOOLCHAIN_FILE="$toolchain" \
      -DANDROID_ABI="$ANDROID_ABI" \
      -DANDROID_PLATFORM="$ANDROID_PLATFORM" \
      -DCMAKE_BUILD_TYPE="$BUILD_TYPE" \
      -DPURE_ROOT="$PURE_ROOT" \
      -DSDL3_ROOT="$SDL3_ROOT" \
      -DPORTABLEKIT_ANDROID_APP=ON \
      -DPORTABLEKIT_RELEASE=ON \
      -DPURE_MODELS=OFF \
      -DPORTABLEKIT_GLSLANG="$PORTABLEKIT_GLSLANG" \
      -DPSPRECOMP_GENERATED_JOBS=2
    cmake --build build/android-native --target PureNative -j"$(nproc)"
    ls -la build/android-native/bin/libmain.so 2>/dev/null || ls -la build/android-native/**/libmain.so
    ;;
  apk|debug|release) build_apk ;;
  *) usage ;;
esac