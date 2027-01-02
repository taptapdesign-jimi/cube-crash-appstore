# Stack to Six on Android

The Android port follows the iOS App Store source checkpoint
`stack-to-six-v1` (`9d78cf42914e8de52d11a96f0882832037054d3d`).
The current APK opens the release Home carousel from original artwork,
then Journey Hub and the Forest, Area 55, and Beach maps. The maps are
projected in the APK by the shared Swift `NativeWorldLayouts` through JNI.
The Forest 01 interim card opens the first tutorial board. Android uses the
shared Swift engine from the opening objective through the Wee Bee reward,
the Backpack and combo lessons, and the final board result. Debug Developer
tools include a Wild & Special Drag board populated from the shared registry.
The [parity checklist](PARITY.md) tracks remaining release presentation,
Journey progression, Continue and Arcade.

## Build and install

Use JDK 17, Android SDK Platform 35, Build Tools 35.0.0, Platform Tools,
Swift 6.3.3 with its matching Android SDK, Android NDK r28c, Python 3 and
the bundled Gradle 8.11.1 wrapper. The Swift SDK supplies the Android
ARM64 target. In a fresh checkout, run `node scripts/prepare-native-artwork.mjs`
from the repository root to prepare the original artwork bundle used by Gradle.
Configure the installed Swift Android SDK using its included
`scripts/setup-android-sdk.sh` with `ANDROID_NDK_HOME` set.

Set `JAVA_HOME`, `ANDROID_HOME`, `ANDROID_NDK_HOME`,
`SWIFT_ANDROID_TOOLCHAIN` (the matching Swift toolchain's `usr/bin`),
and `SWIFT_ANDROID_SDK` (the installed artifact's `swift-android` directory).
Add `$ANDROID_HOME/platform-tools` to PATH. From this directory:

```sh
./gradlew assembleDebug lintDebug
adb devices -l
adb -s SERIAL install -r app/build/outputs/apk/debug/app-debug.apk
adb -s SERIAL shell am start -W -n com.taptapdesign.stacktosix/.MainActivity
python3 scripts/check-release-home.py SERIAL
```

The debug build supports ARM64 devices on Android 9 and later.
`install -r` replaces the APK while retaining its app data.

On the review Mac, use the Transformer environment for build outputs, Gradle
state and the evaluation APK. Run Gradle from this shared source directory so
the Swift packages and approved iOS artwork resolve through their existing
relative paths.

```sh
source '/Volumes/Transformer/Stack To Six Android/android-env.sh'
export STACK_ANDROID_BUILD_ROOT="$STACK_ANDROID_TOOLS/build/native"
./gradlew --project-cache-dir "$STACK_ANDROID_TOOLS/project-cache/native" assembleDebug lintDebug
adb -s SERIAL install -r "$STACK_ANDROID_BUILD_ROOT/app/outputs/apk/debug/app-debug.apk"
```

Set the same Swift and NDK variables described above. Swift intermediates
follow the app output directory. For an in-place install, build with the same
debug-signing identity as the installed app. The earlier Transformer layout prototype
has a separate package name and build and serves as a historical reference.

## Wood artwork

Android ships the iOS-rendered Wood atlas, including its lower stack faces.
To refresh it after a change to the iOS artwork renderer, run
`python3 scripts/export-release-wood.py SIMULATOR_UDID` with that iOS
Simulator already booted. The exporter runs the UIKit paint methods
without installing or launching a review app.

## Engine verification

`engine-probe` builds directly against the release's `gameplay-core` and
`gameplay-state` packages. It compares a rejected self-drop, an accepted
merge, the seeded Stage 1 opening, Forest geometry, and the canonical save
round trip. The probe also drives the Android Stage bridge through a seeded
Forest 01 clear on both board widths and a merge for every registered Wild
identity. The probe requires a fresh dedicated save directory on each run.
For Android shell execution, stage the probe, the packaged
`StackToSixNativeState_StackToSixNativeState.resources` directory and the
shared libraries from `app/build/generated/native-libs/arm64-v8a` together
in an isolated ADB directory. Set `LD_LIBRARY_PATH=.` when launching it.

[Swift for Android setup](https://www.swift.org/documentation/articles/swift-sdk-for-android-getting-started.html)
