# Native App Store readiness — 2026-11-16

Scope: current saved working tree; exact standalone `com.taptapdesign.stacktosix.native`.
Initial audit followed by the user-authorized Debug/Release DEV separation.
No phone operation, upload or submission.

Verdict: **FAIL for submission readiness**. Physical acceptance also remains
**NEEDS PHYSICAL TEST**. This is not a claim of a newly reproduced gameplay bug.

## Confirmed release gaps

1. Production DEV access was confirmed open. User authorized separation during
   this audit: NativeBuildMode now uses DEBUG at compile time, Settings entry and
   action admission follow it, Release does not register the handler, and direct
   progress/tutorial/board DEV entry points refuse Release calls. Validation
   complete for configuration behavior below; Debug keeps the existing tools.
   No persisted player flag. Initial Settings construction also hides the Release
   button, panel opening refuses Release calls, and no DEV callback is registered.
2. CLOSED in follow-up: normal export options now select the Native bundle.
   Separate Native TestFlight upload and historical PWA export options retained.
3. Existing local physical Release app is development-signed: inspected actual
   entitlements contain get-task-allow=true. This is normal for phone testing,
   but does not establish App Store distribution readiness. Native source and
   built app are 1.0 (1); old release profile says 1.0 (3). Select the next build
   number against the actual Native App Store Connect upload history.
4. Current release readiness/account/submission documents largely describe the
   August hybrid app. Rewrite submission copy for current Native behavior;
   do not treat that old account/provisioning blocker as confirmed current.
5. CLOSED in follow-up: the three stale expectations were reconciled without
   runtime changes. Final relevant mounted Native cohort34/0 PASS. This remains
   a bounded cohort, not a claim of a complete Native UI suite run.
6. Final device acceptance is open: fresh tutorial and existing save, Journey/
   Arcade, final merge/NO MOVES, special dice, Reduce Motion, background during
   drag/Special/Exit, audio interruptions and sustained memory/thermal play.
   Historical invisible die11 incident was not reproduced or causally resolved
   by the separate confirmed entry fixes. Retain this limit during acceptance.
7. Latest nine marketing PNGs are 1170x2532. That is a supported medium Face ID
   size but does not complete the required larger/fallback iPhone screenshot
   set. Prepare required current iPhone coverage and 13-inch iPad screenshots.
   Prefer e.g. 1206x2622 for the current required medium Dynamic Island slot and
   2064x2752 or 2048x2732 for iPad. Verify in App Store Connect. Show actual app
   behavior; Fishy composited effect still is not a captured activation proof.

## Verified foundations

- Fresh qa:ios PASS: actual Native identity/root/membership admission.
- Native source privacy manifest: tracking false, no collected data categories,
  UserDefaults CA92.1, System Boot Time 35F9.1. Export compliance false.
  Final exported archive must repeat manifest/API/entitlement verification.
- Xcode26.6, installed iOS26.5 SDK; inspected prior Release built with that SDK.
  Meets current Apple Xcode26/iOS26 minimum (since April28,2026).
- Universal iPhone/iPad, iOS17 minimum, portrait; packaged AppIcon present.
- Public privacy and support URLs both returned HTTPS200 in this audit:
  https://taptapdesign.com/stacktosix-privacy-policy/
  https://taptapdesign.com/stacktosix-privacy-policy/support.html
- Fresh Core Swift package:576 tests/0 failures.

## Account and final artifact checks still needed

No authenticated App Store Connect account was inspected. Verify Native App ID /
app record, distribution certificate/profile, existing build numbers, agreements,
EU trader verification, pricing/territories, app privacy answers, updated age
rating questionnaire, review contact/notes and artwork/audio rights evidence.
Bank/tax setup is dependent on the chosen commercial release model.
Create and validate a Native distribution archive/export, upload to TestFlight,
inspect processing warnings, test that exact candidate, then submit.
Local unthinned development app is about1.4GB; measure final App Store download/
thinned size before claiming its customer footprint. Asset optimization/removal
remains unauthorized and out of scope.

## Fresh gate evidence

Logs: /tmp/app-store-readiness-20261116-{full,core,state}.log.
Initial full QA PASS:530 suites/4011 tests plus KING330 and build/audits.
Fresh State Swift package PASS:124 tests/0 failures.
After DEV separation qa:fast and qa:ios PASS. Configuration tests/builds follow.

## Apple sources checked live

- https://developer.apple.com/news/upcoming-requirements/?id=04282026a
- https://developer.apple.com/help/app-store-connect/reference/app-information/screenshot-specifications
- https://developer.apple.com/app-store/review/guidelines/
- https://developer.apple.com/help/app-store-connect/manage-compliance-information/manage-european-union-digital-services-act-trader-requirements

## Authorized DEV separation validation

- Debug mounted capability/profile test:1/0 PASS.
- Initial Release attempt could not compile unrelated existing Debug-only tests
  (JimiHomeHubController / sourceDirectContactAdmissionDiagnostics). No production
  DEBUG flag was added to make these compile.
- Isolated Release configuration test compiled with testability/-Onone and only
  NativeBuildModeTests + NativeTestResources:1/0 PASS after initial hidden-button
  failure. Final test checks real Settings entry, rejects panel/board/progress
  mutations and proves save equivalence. The first failing test is retained in
  /tmp/native-devmode-release-isolated-test.log; final evidence is
  /tmp/native-devmode-release-isolated-final.log.
- Post-separation fullQA PASS (530 suites/4011 tests), final corrective UI
  qa:fast and qa:ios PASS. Core576/0 and State124/0 belong to the readiness audit.
- No new animation/resource owner, save schema or original asset changes.

Normal optimized unsigned iOS Release BUILD SUCCEEDED, exact Native bundle,
no test PlugIns; compiled asset/dependency audit PASS. Artifact:
/tmp/native-devmode-shipping-products/Stack to Six.app. Evidence:
/tmp/native-devmode-shipping-{build,audit}.log. Signing/distribution/upload are
still open. Existing signed phone artifact and phone were not overwritten.

Final retained normal Debug Simulator preview built/installed/launched PID68111,
Home visually observed, actual Silent Mode ON, both canonical saves unchanged
through test/install/launch. Receipt /tmp/native-devmode-preview-receipt.json.
No physical phone installation or App Store account change was performed.

## Follow-up: export / baseline tests / TestFlight preparation

User explicitly requests closure of these three items. Normal export options now
name `com.taptapdesign.stacktosix.native`; a separate Native upload options plist
sets destination=upload and internal-only=false. Original PWA options retained
as StackToSix-PWA-AppStore-ExportOptions.plist. All three plist identities and
destinations inspected. No preserved PWA project/app operation.

The three baseline test failures are closed. Scene tests now assert immediate
preparation at the actual entry completion, no tutorial-activation1250 receipt,
no duplicate activation, same-object paint preservation, and retirement BEFORE
entry completion preventing pending activation. The Bootstrap test verifies an
untouched Arcade layout stays nonresumable while its round/score/meter receipt
persists. No production gameplay changes. First new test assertion incorrectly
counted unrelated safety timeouts; corrected to the activation owner's exact
sourceID prefix, preserving the safety graph. Final cohort34/0 PASS includes
entry/Reduced Motion/Bootstrap, activation owner8/0 and Debug DEV capability.
FullQA530 suites4011 tests and KING330 PASS; qa:ios and diff checks PASS.
Logs /tmp/native-testflight-{entry-tests,entry-tests-final,full,ios}.log.

TestFlight is BLOCKED on the user's current Apple account: live ASC exposes only
unrelated employer teams; Xcode own account has Personal Team / On Device Testing.
Other teams show Marketing roles. No local Apple Distribution identity or ASC
API credential configuration. No own Native app record or upload history could
be verified. Build number is intentionally unchanged at1.0(1). No archive/export/
upload/app-record mutation or enrollment/financial/legal action was attempted.
See APP_STORE_ACCOUNT_UNBLOCK.md for exact next steps after paid team access.
