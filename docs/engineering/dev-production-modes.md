# Stack to Six Native build workflow

## Current Native target (2026-10-10)

Active: `native/standalone/Stack to Six.xcodeproj`, scheme `Stack to Six`,
bundle `com.taptapdesign.stacktosix.native`. The storyboard runs
`NativeStandaloneViewController -> NativeBootstrap -> Swift/UIKit/SpriteKit`.
`GameViewController.swift` and `Web.bundle` are archived and excluded from the
application target. Original artwork/audio are copied unchanged into
`NativeAssets.bundle`. Native builds do not need `dist` or a PWA bundle sync.

Run `npm run qa:ios` before a Native build. It audits this actual target and
the unchanged original asset bytes. `qa:ios:source` is the fast source-only
identity/root/membership guard used by source QA. For a compiled Release app:

```bash
npm run release:native-audit -- --built-app '/tmp/native-main-core-integration-derived/Build/Products/Release-iphoneos/Stack to Six.app'
```

That compiled audit rejects any WebKit/JavaScriptCore dependency and Web.bundle.
The private DEBUG QA producer can link WebKit; such a test host intentionally
fails this shipping dependency gate. Use an actual Release artifact for shipping
dependency evidence. A historical artifact is not proof of current Swift code.
Source fidelity, signing and physical acceptance remain separate.

If Native assets need preparation, use the explicit native-only
`node scripts/prepare-native-artwork.mjs`; it copies original bytes without
transforming source assets. Transitional web builds/QA retain
`SKIP_NATIVE_BUNDLE_SYNC=true`. The preserved PWA audit is `npm run qa:ios:pwa`,
only when that separate PWA audit is requested. Do not use any PWA build/sync/
install instructions below as a Native side effect.

## Native DEV tools and shipping Release (2026-11-16)

`NativeBuildMode.developerToolsAvailable` is a compile-time capability:
Debug enables the existing DEV tools; Release (including Archive/TestFlight/App
Store) disables their Settings entry, action handler and direct profile/tutorial/
board mutation admission. It is never a saved preference or a hidden player
unlock. Use the normal Debug configuration for development tools and the normal
Release configuration for shipping; never add DEBUG to Release to regain tools.
This does not create another bundle ID or authorize physical installation.

## Native App Store / TestFlight export

Use `release/StackToSix-AppStore-ExportOptions.plist` for Native local export,
or `release/StackToSix-Native-TestFlight-UploadOptions.plist` for Native upload.
Both select `com.taptapdesign.stacktosix.native`. The preserved PWA recipe is
`release/StackToSix-PWA-AppStore-ExportOptions.plist`; never use it for Native.
Verify the paid team, app record and remote build history before choosing the
Native build number. Current account unblock state: APP_STORE_ACCOUNT_UNBLOCK.md.

## Historical preserved PWA workflow

## Explicit separate Native app exception (2026-10-06)

The user authorized `native/standalone/Stack to Six.xcodeproj`, scheme `Stack to Six`,
bundle `com.taptapdesign.stacktosix.native`, display name **Stack to Six Native**,
for side-by-side installation on iPhone 13 blue. Build from the complete normal
web payload using `SKIP_NATIVE_BUNDLE_SYNC=true`; copy only into that project's
ignored Web.bundle. Verify the `.native` identity before installation. Do not
reuse the original bundle ID or import/reset its save. See its README for scope.

The original app's **Stack to Six PWA** label was applied to a copy of its last
recorded installed archive without changing its Web.bundle or runtime dylib,
then re-signed and installed over the same original bundle ID, without uninstall.
The official source project is unchanged; future original-app builds must
explicitly preserve the requested label. PWA is a user-facing distinction here;
the original remains a bundled WKWebView shell, not technically a PWA.

The preserved PWA uses `/Users/user/cube-crash` as its web source and `/Users/user/Stack to Six/Stack to Six.xcodeproj` as its separate bundled shell.

Do not use the legacy `/Users/user/Kockice Crash/Kockice Crash.xcodeproj` workflow unless the user explicitly asks for it.

## Explicit PWA workflow

When a change must be visible both on web and in the iPhone app:

1. Edit the source in `/Users/user/cube-crash`.
2. Verify on web at `http://localhost:5174` when useful.
3. Run `npm run build`.
   - `postbuild` runs `scripts/postbuild.mjs`.
   - It syncs `dist/` into `/Users/user/Stack to Six/Stack to Six/Web.bundle`.
   - It must not sync or modify the legacy Kockice Crash project.
4. Build the Stack to Six native app.
5. Install the new Stack to Six build only on `iPhone 13 blue`. If it is unavailable, stop and wait; never fall back to another iPhone or iPad unless the user explicitly changes the target.

Use this guarded install cycle after user-visible changes. The build and sync steps are intentionally explicit so a successful build cannot silently package an incomplete asset tree:

```bash
SKIP_NATIVE_BUNDLE_SYNC=true npm run build
mkdir -p dist/assets
rsync -a assets/ dist/assets/
rsync -a --delete dist/ "/Users/user/Stack to Six/Stack to Six/Web.bundle/"
xcodebuild -project "/Users/user/Stack to Six/Stack to Six.xcodeproj" -scheme "Stack to Six" -configuration Debug -destination 'generic/platform=iOS' -derivedDataPath /tmp/stack-to-six-derived CODE_SIGNING_ALLOWED=YES build
/usr/libexec/PlistBuddy -c 'Print :CFBundleIdentifier' "/tmp/stack-to-six-derived/Build/Products/Debug-iphoneos/Stack to Six.app/Info.plist"
xcrun devicectl device install app --device 0F62B71E-0B04-53C3-906E-EC28F5D2390B "/tmp/stack-to-six-derived/Build/Products/Debug-iphoneos/Stack to Six.app"
xcrun devicectl device process launch --terminate-existing --device 0F62B71E-0B04-53C3-906E-EC28F5D2390B com.taptapdesign.stacktosix.Stack-to-Six
```

The expected `PlistBuddy` output is exactly:

```text
com.taptapdesign.stacktosix.Stack-to-Six
```

If it differs, stop before installation. Never substitute the Kockice Crash project, app path, or bundle identifier. Resolve the current CoreDevice identifier again if the phone has been re-paired.

## Current Native Mode

Stack to Six is normally kept in bundled mode:

- File: `/Users/user/Stack to Six/Stack to Six/GameViewController.swift`.
- Expected setting: `useDevServer = false`.
- Expected load path: `app://localhost/index.html`.
- The app runs from `Web.bundle`, works without internet, and does not require Wi-Fi.
- Web `localhost:5174` updates immediately after refresh, but the installed app updates only after the build/install cycle above.

This mode is App Store-friendly in principle because the app does not depend on a development server. A real App Store/TestFlight release still requires the normal release checks: version/build number, signing, archive, icons, privacy/orientation checks, and upload validation.

## LAN DEV Mode Is Not Default

The live iPhone DEV server path was tested with:

- iPhone URL: `http://192.168.1.189:5174/native-dev/`.
- Mac Chrome URL: `http://localhost:5174`.
- `useDevServer = true`.

It produced a white/empty screen on the physical iPhone because the native preflight timed out, even after Local Network permission was accepted:

```text
Native dev preflight failed: The request timed out.
```

Do not switch Stack to Six back to live `5174` loading unless the user explicitly requests another LAN DEV experiment and accepts the risk of the white screen returning.

Do not point the iPhone wrapper at:

- `http://192.168.1.189:5174/` root endpoint.
- old ports such as `5155`.
- the previous IPv6 `fdf2:...` address that failed with `No network route`.
- free localtunnel URLs that show interstitial pages.

## Always Verify

Before comparing performance or debugging mode-specific behavior:

```bash
rg -n "useDevServer|devServerURL" "/Users/user/Stack to Six/Stack to Six/GameViewController.swift"
```

Expected normal output should show bundled mode:

```text
useDevServer = false
devServerURL = ""
```

Also verify the app bundle receives the latest web build:

```bash
cmp -s dist/index.html "/Users/user/Stack to Six/Stack to Six/Web.bundle/index.html"; echo $?
```

`0` means the bundled native web entrypoint matches `dist`.

Also verify a representative runtime asset and launch assets inside the final app:

```bash
test -f "/tmp/stack-to-six-derived/Build/Products/Debug-iphoneos/Stack to Six.app/Web.bundle/assets/tile.png"
grep -o 'taplogo-[A-Za-z0-9_-]*\.png' "/tmp/stack-to-six-derived/Build/Products/Debug-iphoneos/Stack to Six.app/Web.bundle/index.html"
grep -o 'lik-board-[A-Za-z0-9_-]*\.png' "/tmp/stack-to-six-derived/Build/Products/Debug-iphoneos/Stack to Six.app/Web.bundle/index.html"
```
