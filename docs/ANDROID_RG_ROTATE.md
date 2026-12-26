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
| Internal scale | 2× (seeded on first run) |
| Frame rate | 60 fps, auto throttle off |
| 30 fps modes | 60 fps |
| Texture detail | Original |
| Performance overlay | Off on 2.5 GB RAM |

The game pthread calls `sched_setaffinity` on the highest-`cpuinfo_max_freq` CPUs at `run_game` startup (T618: Cortex-A75 cores 6–7). Set `NO_BIG_CORE_AFFINITY=1` to disable.

`VkPipelineCache` is on (`files/pipeline_cache.bin` under internal storage). Depth GPU→CPU readback is off by default (`PURE_NO_DEPTH_READBACK=1` from the Android entry).

## Mali-G52 / Vulkan notes

On Android, `dualSrcBlend` and `robustBufferAccess` stay off (Mali-G52 crashes in `cmpbe_v2_compile_multiple_shaders` when dual-source fragment outputs or some robustness lowerings are used). The GE fragment shader is compiled twice at build time on desktop and once on Android (`PORTABLEKIT_NO_DUAL_SOURCE_OUTPUT`, no `location 0 index 1` output). Other features still gate on `VkPhysicalDeviceFeatures` (`samplerAnisotropy`, `depthClamp`, `shaderClipDistance`). GE SPIR-V on Android uses `glslangValidator --target-env vulkan1.1 -Os`. Line width stays 1.0. Rotate shaders handle swapchain pre-rotation. No geometry shaders.

## Project layout

| Path | Role |
| --- | --- |
| `android/` | Gradle app, manifest, `GameActivity`, assets (font) |
| `android/app/src/main/cpp/CMakeLists.txt` | NDK entry; includes root `CMakeLists.txt` with `PORTABLEKIT_ANDROID_APP` |
| `tools/build_android.sh` | Vendor setup, SDL3 fetch, codegen hook, Gradle assemble |
| `patches/0039-android-sdl-vulkan-discovery.patch` | SDL/Vulkan discovery for NDK Gradle builds |
| `patches/0040-android-thread-affinity-sched.patch` | JNI library packaging + big-core affinity |
| `patches/0041-android-mali-vulkan-shaders.patch` | Mali-safe GE shaders and Vulkan feature gating |
| `patches/0042-android-mali-bifrost-fixes.patch` | Bifrost shaders, pipeline cache, no IDVS raw path |
| `patches/0043-android-gamepad-hat-dpad.patch` | Hat/stick D-pad → PSP menu bits in `sdl_pad.cpp` |
| `patches/0044-android-gamepad-input.patch` | Gamepad input path, depth readback off, affinity, settings seed hook |
| `src/host/android_seed.cpp` | Fresh `settings.ini` defaults; ISO discovery on first install |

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