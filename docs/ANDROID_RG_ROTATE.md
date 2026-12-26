# Android build (Anbernic RG Rotate)

Native `arm64-v8a` build of Wipeout Pure: Recompiled for Android 12 handhelds with Vulkan 1.1 (Unisoc Tiger T618 / Mali-G52 MP2). The square 720×720 panel is handled with PortableKit’s Android pre-rotation path and the profile’s aspect hook (E2).

You must supply your own legally dumped **USA Greatest Hits** disc image `UCUS-98612` (v2.00). Nothing from the game is committed to this repository.

## Requirements

| Tool | Notes |
| --- | --- |
| Android SDK | API 35 build-tools; platform `android-35` |
| Android NDK | r27+ (`arm64-v8a`, `android-29` minimum for bundled FFmpeg) |
| JDK 17+ | Gradle 8.11 |
| CMake 3.22+, Ninja | Host configure |
| `glslangValidator` | Host SPIR-V compile (`glslang-tools` or Vulkan SDK) |
| Python 3 | Shader embed script |

Environment variables:

```bash
export ANDROID_HOME=/path/to/Android/sdk
export ANDROID_NDK_HOME=$ANDROID_HOME/ndk/27.2.12479018
export SDL3_ROOT=$PWD/_deps/SDL3-3.4.18   # optional; the script downloads 3.4.18
```

## One-step build (macOS / Linux)

From the repository root, with your ISO path:

```bash
tools/setup_game.sh /path/to/UCUS-98612.iso   # prepares game/ and disc metadata (host)
export PURE_ISO=/path/to/UCUS-98612.iso
tools/build_android.sh codegen                # psp_recomp → generated/
tools/build_android.sh release                # signed release APK
```

Debug APK:

```bash
tools/build_android.sh apk
```

Outputs land under `android/app/build/outputs/apk/{debug,release}/`.

## Corpus-only configure (no ISO)

Without `generated/`, PortableKit links `generated_stub.cpp` so the native library and APK still build (the app exits until you install and codegen).

```bash
tools/build_android.sh configure
tools/build_android.sh apk
```

## Installing on the RG Rotate

1. Copy the APK to the device (adb or SD card).
2. Install the APK.
3. Place `UCUS-98612` v2.00 as `*.iso` under `/sdcard/PSP/ISO/` (or pick it in the first-run Storage Access Framework flow).
4. Launch **Wipeout Pure**. First run copies the image into app-private storage and prepares `EBOOT.ELF`.
5. Logs: `adb shell run-as com.purerecomp.wipeout cat files/PureNative.log`

```bash
adb install -r android/app/build/outputs/apk/release/app-release-unsigned.apk
```

Use a release build signed with your own key for updates that keep saves.

## Recommended in-game defaults (RG Rotate)

| Setting | Value |
| --- | --- |
| Renderer | Vulkan (default) |
| Aspect | Fill (square panel) |
| Display rate | Display |
| Internal scale | Auto |
| Performance overlay | Off on 2.5 GB RAM |

Thread affinity pins the game thread to every CPU that shares the highest `cpuinfo_max_freq` (on the RG Rotate’s T618, the two A75 cores). Set `NO_BIG_CORE_AFFINITY=1` to disable.

## Mali-G52 / Vulkan notes

PortableKit already gates optional device features (`dualSrcBlend`, `samplerAnisotropy`, `depthClamp`, `shaderClipDistance`, `robustBufferAccess`) on `VkPhysicalDeviceFeatures`. Line width stays 1.0 (no `wideLines`). Android adds rotate shaders for swapchain pre-rotation. No geometry shaders are used.

## Project layout

| Path | Role |
| --- | --- |
| `android/` | Gradle app, manifest, `GameActivity`, assets (font) |
| `android/app/src/main/cpp/CMakeLists.txt` | NDK entry; includes root `CMakeLists.txt` with `PORTABLEKIT_ANDROID_APP` |
| `tools/build_android.sh` | Vendor setup, SDL3 fetch, codegen hook, Gradle assemble |
| `patches/0039-android-sdl-vulkan-discovery.patch` | SDL/Vulkan discovery for NDK Gradle builds |
| `patches/0040-android-thread-affinity-sched.patch` | JNI library packaging + big-core affinity |

## macOS example (Konrad’s MBP)

```bash
brew install cmake ninja glslang
# Install Android Studio or cmdline-tools; set ANDROID_HOME / ANDROID_NDK_HOME

git clone https://github.com/buberlo/pure-recomp.git
cd pure-recomp
tools/vendor_setup.sh
tools/setup_game.sh ~/ISO/UCUS-98612.iso
export PURE_ISO=~/ISO/UCUS-98612.iso
tools/build_android.sh codegen
tools/build_android.sh release
adb install -r android/app/build/outputs/apk/release/*.apk
```