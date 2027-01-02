# Journey comparison with the iOS release

Reference commit `9d78cf42914e8de52d11a96f0882832037054d3d` (`stack-to-six-v1`). The phone App Store image includes promotional artwork across the bottom and shows a progressed save. Use the raw iPad capture for an unobscured view of all three flags. Compare fresh counters to a fresh save. Keep the requested wider Android phone spacing.

- [iPhone App Store composition](../../game%20design/output/2026-12-30-app-store-export/iPhone-1206x2622/04-three-islands.png)
- [Raw iPad Journey capture](../../game%20design/output/2026-12-30-app-store-export/source-captures/iPad-13-fresh/04-three-islands.png)

| Interaction | iOS acceptance check | Release source |
| --- | --- | --- |
| Read each Hub flag | Forest and Beach show their counts on the right-hand cloth, Area 55 on the left. The label occupies 48% of the banner width. Progress follows the saved World count. | `JimiV9HubView.updateProgress` and `layoutSubviews` in [JimiV9HubView.swift](../jimi-2026/JimiV9HubView.swift) |
| Enter the Hub and select an island | Check the 13 authored cloud placements and one left fill per island. Watch their motion through selection and return. Verify the three complete islands and their flags remain readable on both form factors. | [JimiV9HubView.swift](../jimi-2026/JimiV9HubView.swift) |
| Press Back while a World enters | Once the World becomes active, tap the header Back before the final Unit settles. It should return to Journey once and cancel the remaining entry work. Repeat with the Android system Back gesture. Stage and Backpack input still wait for World admission. | `hitTest` and `back` in [JimiNativeWorldView.swift](../jimi-2026/JimiNativeWorldView.swift), `worldAction` in [NativeAppController.swift](../gameplay-app/NativeAppController.swift) |
| Open a World on a tablet | Compare the first two Units and the last Unit against the projected route. Use phone Unit composition, proportional cards, 1.105 Unit scale and release World-specific offsets within the tablet canvas. | `worldSnapshot` in [NativeBootstrap.swift](../gameplay-app/NativeBootstrap.swift) and [NativeTabletLayout.swift](../jimi-2026/NativeTabletLayout.swift) |
| Enter a fresh Forest | Compare each visible Unit's entry, the first card's 12pt phone paint offset, and the card spotlight, pointing hand and “Tap the card” cue. Tap the interim card to continue, then repeat with a locked Unit and with a scroll gesture. Only the interim tap should enter gameplay. | `enter`, `populate` and `card` in [JimiNativeWorldView.swift](../jimi-2026/JimiNativeWorldView.swift), `presentJourneyIntroIfNeeded` in [NativeAppController.swift](../gameplay-app/NativeAppController.swift) |
| Open the first board | Check the prepared board’s 5 × 9 phone or 7 × 9 tablet grid. Dice enter with input locked. After entry and face preparation, “Clear the board” appears with “Merge anywhere to make 6. Clear every die to win.” Tap “Got it” to reach “Let’s stack!” and “Drag 3 onto 2 to make 5.” Compare a drop on an unrelated 2 against a valid guided merge. On the phone, the guided 3 and 2 start at zero-based (column 1, row 3) and (column 3, row 5). Either direction is legal for these two tile IDs. Compare tile state, HUD and the following cue. Background, resume and return to Forest to exercise ownership. | [NativeBootstrap.swift](../gameplay-app/NativeBootstrap.swift), [NativeTutorialOwner.swift](../gameplay-app/NativeTutorialOwner.swift) and [NativeTutorialOverlay.swift](../gameplay-app/NativeTutorialOverlay.swift) |
| Open Backpack | Exercise both Hub and World header buttons, return to the originating route and verify saved progress. | [JimiNativeWorldView.swift](../jimi-2026/JimiNativeWorldView.swift) and [JimiV9HubView.swift](../jimi-2026/JimiV9HubView.swift) |

## Live paired board playback

The retained iPhone 13 release Simulator was already at the later “Come on”
checkpoint. Its existing run was preserved. The comparison used the same
two legal die-value pairs on iOS and on a fresh in-memory Android tutorial.
Absolute scores, refill positions and HUD visibility depend on the starting
checkpoint and are separate from animation comparison.

| Checkpoint | Observed on iOS | Android verification |
| --- | --- | --- |
| 3 + 2 | A live Wood stack of 5 with visible depth and rotation. Score 298 → 303, combo ×0 → ×1. | The baseline produced the same stack value. Verify reservation, contact face and delayed postcheck against the shared Swift receipts. |
| 5 + 1 | Stack clears. Smoke, fragments and a circular ×3 depth badge paint at impact. Refill grows into the board. Score 303 → 339, combo ×1 → ×2. | The baseline cleared into the Special bar lesson. Verify separate commit and refill arrivals and compare the actual visual timing. |
| Special meter and later HUD | The ribbon eases and emits small warm bubbles. The later tutorial shows score, combo and Backpack. | Check ribbon gain at contact. Keep later HUD and Special delivery open until reached through real Android progression. |

[Live iOS recording](app/build/paired-review/ios-board.mp4) ·
[Android baseline recording](app/build/paired-review/android-before.mp4) ·
[Android after the staged-contact changes](app/build/paired-review/android-after.mp4) ·
[Android Merge 6 impact frame](app/build/paired-review/android-merge-six-impact.png)

## Pixel 7 emulator review

The updated Hub capture shows the wider island spacing, with all three counts on the flag cloth. The Forest Stage 1 objective capture shows the character art meeting the paper edge and the close button below the status clock. The following sheet highlights the expected 3 and 2. A host-side check exercised the Android Swift bridge for five seeds at both board widths. It verified the final pose for every die, the prepared guide IDs, objective acknowledgement and rejection of duplicate actions.

- [Android Hub](app/build/stack-to-six-android-journey.png)
- [Forest Stage 1 objective](app/build/stack-to-six-android-forest-stage-one-objective.png)
- [First guided pair](app/build/stack-to-six-android-forest-stage-one.png)

The final Pixel 7 build also applies the absolute 20% opacity to locked and
ordinary non-highlighted cells. Both early Back paths returned to Journey
during World entry. The [emulator recording](app/build/stack-to-six-android-forest-entry.mp4)
shows the normal route into the objective and first guide.

## Tutorial HUD checkpoints

The Journey board has no top stage title. The original HUD is gated by the
tutorial state, independently of the board and objective sheet.

| Checkpoint | Expected presentation |
| --- | --- |
| Dice entry and “Clear the board” | No Journey title, close button, score, combo, Backpack or special bar. |
| First “Got it” | The objective descends in 280 ms and the first guide enters in 780 ms. Once the guide settles, the divider and empty special ribbon reveal over 380 ms. Close, score, combo and Backpack stay hidden. |
| Later tutorial lessons | Reveal score, combo and Backpack from the collection-preview or encouragement receipt. Apply the source HUD input lock while the tutorial or completion assist owns input. |
| Tutorial complete | Restore the normal Journey gameplay HUD and verify the exit and Backpack routes. |

Reference owners are [NativeBoardScene.swift](../gameplay-ui/NativeBoardScene.swift)
and [NativeTutorialOwner.swift](../gameplay-app/NativeTutorialOwner.swift).
Android system Back provides the platform escape during the tutorial.

## Board entry resource handoff

The iOS route waits for both prepared board textures and the World exit. Its
Forest Stage NN controller then hands off the original opaque paper while the
prepared board takes over. The Android board now waits for its Wood atlas,
holder, ghost, hand, live Wild first faces and selected foreground scene before
it starts the dice wave. The objective and touch admission still wait for the
final board frame.
The Android Stage NN scene remains a separate visual pass.

Use the isolated `check-release-home.py --board-entry` replay to check the
first objective, background return, restored guide after process recreation,
and reopening into the Wild fixture. The regular Forest card's Continue
showed the prepared scenery, HUD and saved Wee Bee at normal speed. Its
tiles and score matched the saved board. The timed combo reset under the
shared resume policy.

## Tutorial interaction checkpoints

- Confirm the Wood face against the release's `DeveloperHoneyBrownWood1…6`
  artwork and the production Wood rendering enabled in NativeBootstrap.
- Verify a rejected drag returns the same die to its origin, 3 + 2 produces
  a single stack of 5, and 5 + 1 plays the clear effect before Special bar.
- Check that the Special ribbon fills from the Swift board meter and that
  Special bar appears only after both guided merges.
- Continue the comparison through free play, Special delivery, Backpack
  opening and the actual Special landing. Then verify Special merge,
  collection visit, combo lesson, completion, result and durable Continue.

The Pixel 7 emulator played the normal Forest 01 route through the Special
delivery, Backpack, Wee Bee Story, combo lesson and free play. The same run
restored its tiles, moves and score after an in-place update and process
restart. The ARM64 engine probe also cleared Forest 01 at phone and tablet
board widths, exercised all 30 Journey openings and verified Forest 02
Continue and tutorial lesson transfer between Worlds.

Full Stage 1 visual parity remains open. Compare the complete result and
reward transitions against the release. The World Backpack, tablet
projection and physical animation review also remain open.

## Forest Stage 3 physical playthrough follow-up

Android observations below come from the user's physical playthrough. The
paired reference recording, Android build identification and retest are open.
Use matched progression and Reduce Motion settings. Record iOS and Android
at the same route and action, using an isolated fixture for the two-Flower
case and first clear. Keep the existing device saves intact.

| Checkpoint | Android observation | Paired acceptance check |
| --- | --- | --- |
| Forest map at rest and on return | Stars on the stump do not bounce. Cards sit too high and too far from the stumps. | Compare the star trigger, delay and bounce against the release. Measure the painted card-to-stump gap after entry, scrolling and return. |
| Forest Stage 3 board at rest | Excess gap above the dice. Board is cramped against the bottom Forest scenery. | Measure HUD-to-grid and grid-to-scenery gaps inside usable bounds. Compare short, tall and wide phone viewports and a tablet using the corresponding iOS layout. Confirm drag targets follow the grid. |
| Backpack Star landing and use | Landing shake and impact feel absent. Sparkles look almost white. | Align contact frames, check shake scope and cue onset, and compare the authored warm yellow sparkle tint. Listen on device and verify any associated haptic against iOS. |
| Flower Blossom | Blossom animates without the screen shake. | Align the Blossom impact and recoil, then compare settle and input recovery. |
| Two Flowers with dice 5 and 4 | Flower onto 5 triggers Backpack and Weeby while incoming Blossom dice stay translucent for another second or two. | Record refill admission, first paint, full opacity and input availability through delivery. Compare with a Blossom without delivery and confirm accepted merges, committed dice and Continue state agree. |
| CLEARED | Dice exit but the HUD and bottom scenery do not follow the downward fade and scale. | Compare the board, HUD and scenery at onset, midpoint and terminal frame before reward entry. |
| New Reward and Flower Day | Entry artwork is static, and the Flower Day turn visibly deforms the card. | Compare the live SVG at entry and rest and sample the card front, edge and back through the turn. Retest the reported working tap, squeeze, Clean Board and Exit sequence. |

Use the same action and save state for each pair, sampling before the
trigger, at contact or peak, and after settling. Record the two build IDs,
viewport and motion setting alongside each recording or frame sequence.
Engine assertions cover dice, receipts and saves. Frame comparisons cover
layout, tint and motion. Physical acceptance covers timing feel and feedback.

### Android review build

Emulator frames verify the Forest header Backpack float. The earned-star
bounce is wired to the visible World idle clock. Its authored burn and halo
remain open. Forest phone card spacing and responsive board clearance are
implemented and still need paired visual acceptance. The layout probe checked
short, regular and tall phones and two tablet widths.

The landing cue and recoil, Flower activation recoil, Star compositing,
HUD departure and reward perspective changes are in the review APK. A paint
clock probe covers late Flower impact arrivals and suspended time. The exact
two-Flower overlap still needs a paired playthrough. The live New Reward SVG
remains open. Physical acceptance is pending.


### CLEARED departure follow-up

The Forest final-merge capture uses independent residual, chrome and scenery
tracks. The board settles before the staggered upper HUD departure, and the
scenery descends while the CLEARED art remains in view. The isolated run
reached the reward and Clean Board. Retest the appearance side by side on
the target Android device and the iOS release.
