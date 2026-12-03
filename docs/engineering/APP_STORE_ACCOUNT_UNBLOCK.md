# Current Native signing status — 2026-11-16

Verified live in App Store Connect and Xcode Apple Accounts during the user's
Native TestFlight preparation request. The configured own account exposes only
Personal Team / On Device Testing. Other available teams are unrelated employers
and expose Marketing roles. No own paid team is available in App Store Connect.
Local Keychain reports no Apple Distribution identity. No ASC API env/key is
available in the documented local credential locations or current environment.

**BLOCKED: Native TestFlight upload requires the user's paid Apple Developer
Program team.** The user must enroll/activate that membership themselves, or
identify/sign into an existing paid team with distribution access. No employer
team was selected for Stack to Six. No payment/terms acceptance,
certificate/key creation or external app record mutation was performed.
User subsequently confirms no paid membership and selects their own company
Organization. Initial identity and Company/Organization steps are complete;
company verification accepted the DUNS and advanced to the signing-authority/
work-email step in personal Chrome. User paused enrollment to prepare a real
company homepage; local cPanel package is in output/taptapdesign-one-page-20261116/.
No work-email OTP or final membership activation has been completed. DUNS was confirmed by
the official Apple lookup email; its value stays in the private enrollment/chat
context, not this repository. Company
contact information was confirmed by the user; no personal/contact identifiers
from enrollment forms are stored in this repository. No employer
team may own or receive access to this game.

After the correct paid team becomes available:

1. Verify/register `com.taptapdesign.stacktosix.native` and its Native app record.
2. Read that record's build history; select a new build number. Current source is
   1.0 (1), intentionally unchanged while upload history cannot be verified.
3. Configure/download the team's distribution signing/profile, archive current
   Release, audit actual identity/privacy/assets/dependencies/entitlements and
   export with `release/StackToSix-AppStore-ExportOptions.plist`.
4. Upload using `release/StackToSix-Native-TestFlight-UploadOptions.plist`, verify
   processing state and add What to Test. No public App Store submission is implied.

The normal Native export and upload options now use the exact `.native` bundle.
Historical PWA export options are retained separately as
`release/StackToSix-PWA-AppStore-ExportOptions.plist`.

Apple reference: https://developer.apple.com/help/account/basics/about-your-developer-account
Personal Team denotes an account not associated with a developer program
membership; App Store distribution and TestFlight need membership.

---

The following August record concerns the preserved PWA and is historical.
Do not use its bundle, archive or build number for current Native distribution.

# Stack to Six App Store Signing Unblock

Observed: 2026-08-27
Team: `Igor Ivankovic` (`L3H6B843AL`)
Bundle ID: `com.taptapdesign.stacktosix.Stack-to-Six`

## Exact blocker

The verified Stack to Six Release archive `1.0 (3)` was created successfully, but App Store export
failed before IPA creation with:

```text
Team "Igor Ivankovic" does not have permission to create "iOS App Store" provisioning profiles.
No profiles for 'com.taptapdesign.stacktosix.Stack-to-Six' were found.
```

This is Apple Developer account/provisioning state, not a source, gameplay, bundle, privacy-manifest,
or archive-identity failure. Xcode could create only a development-signed archive using the existing
Apple Development certificate and iOS Team Provisioning Profile.

## Where to fix it

1. Sign in at `https://developer.apple.com/account/` with the Apple ID that owns Tap Tap Design.
2. Open **Membership details** and confirm that the paid Apple Developer Program membership is
   active. A free Personal Team cannot create App Store distribution profiles.
3. If this is an organization team, open **App Store Connect → Users and Access** and ensure Igor's
   role/permissions allow Certificates, Identifiers & Profiles and App Store distribution. The
   Account Holder or an Admin can grant the required access.
4. In Xcode open **Xcode → Settings → Accounts**, select the Apple ID and team `Igor Ivankovic`, then
   **Manage Certificates…**. Create or download an **Apple Distribution** certificate.
5. If automatic signing still cannot create the profile, use
   **developer.apple.com → Certificates, Identifiers & Profiles → Profiles → + → App Store Connect**,
   select the exact App ID `com.taptapdesign.stacktosix.Stack-to-Six`, select the Apple Distribution
   certificate, generate the profile, download it, and open it to install it in Xcode.

Do not create or select a profile for Kockice Crash or the repository's unrelated Capacitor shell.

## When access is fixed

Use Xcode Organizer with the saved archive:

```text
/Users/user/Library/Developer/Xcode/Archives/2026-08-27/Stack to Six 1.0 (3).xcarchive
```

Then choose **Distribute App → App Store Connect → Upload**. Before final upload, verify Xcode shows:

- app: Stack to Six;
- version: 1.0;
- build: 3;
- team: Igor Ivankovic / `L3H6B843AL`;
- bundle ID: `com.taptapdesign.stacktosix.Stack-to-Six`;
- Apple Distribution signing and an App Store Connect provisioning profile;
- no `get-task-allow` entitlement in the exported App Store app.

The repository also contains the deterministic export configuration:
`release/StackToSix-AppStore-ExportOptions.plist`. After provisioning is fixed, the automated export
can be retried against the saved archive. Do not upload until export validation succeeds.
