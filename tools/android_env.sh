#!/bin/bash
PURE_ROOT="${PURE_ROOT:-$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)}"
export PURE_ROOT
export SDL3_VERSION="${SDL3_VERSION:-3.4.18}"
export SDL3_ROOT="${SDL3_ROOT:-$PURE_ROOT/_deps/SDL3-$SDL3_VERSION}"
export ANDROID_PLATFORM="${ANDROID_PLATFORM:-android-29}"
export ANDROID_ABI="${ANDROID_ABI:-arm64-v8a}"
if [ -z "${ANDROID_NDK_HOME:-}" ] && [ -n "${ANDROID_NDK_ROOT:-}" ]; then
  export ANDROID_NDK_HOME="$ANDROID_NDK_ROOT"
fi
if [ -z "${ANDROID_HOME:-}" ] && [ -n "${ANDROID_SDK_ROOT:-}" ]; then
  export ANDROID_HOME="$ANDROID_SDK_ROOT"
fi
if [ -z "${PORTABLEKIT_GLSLANG:-}" ]; then
  if command -v glslangValidator >/dev/null 2>&1; then
    export PORTABLEKIT_GLSLANG="$(command -v glslangValidator)"
  elif [ -n "${VULKAN_SDK:-}" ] && [ -x "$VULKAN_SDK/bin/glslangValidator" ]; then
    export PORTABLEKIT_GLSLANG="$VULKAN_SDK/bin/glslangValidator"
  fi
fi
export PURE_ANDROID_DEPS="$PURE_ROOT/_deps/android-build"
export PURE_ANDROID_FONT_DIR="${PURE_ANDROID_FONT_DIR:-$PURE_ANDROID_DEPS/fonts}"