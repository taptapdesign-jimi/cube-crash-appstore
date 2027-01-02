# Stack to Six Android parity review and roadmap

Match the iPhone and iPad release at `stack-to-six-v1`
(`9d78cf42914e8de52d11a96f0882832037054d3d`). Use the original
[iPhone source captures](../../game%20design/output/2026-12-29-app-store-complete/sources/iPhone),
[raw iPad captures](../../game%20design/output/2026-12-30-app-store-export/source-captures/iPad-13-fresh)
and [paired Journey checks](JOURNEY_ACCEPTANCE.md). Keep captures out of the
app package. Compare the same route, board, seed and save checkpoint wherever
the two builds admit it.

**Verified** means the named behavior was exercised with the stated evidence.
**Partial** means the Android route or behavior exists and has specific gaps.
**Open** means the route, effect or acceptance check still needs work.
Phone and tablet acceptance remains separate from build and emulator checks.

## Current review checklist

- [x] Full-screen paper shares iOS's proportional 24 dp bottom overscan on
  Home, hubs, Worlds, gameplay, Settings, collections, results and transitions.
- [x] Gameplay paper backdrops fade in over 500 ms and out over 200 ms.
  Backpack item details retain the collection backdrop.
- [x] The Backpack landing moves the board and HUD behind the paper,
  starting at 357.5 ms and settling over 480 ms. The first recoil is
  2.772pt right and 2.079pt up. The emulator recording shows the recoil and return to rest.
- [x] The HUD bag opens as the collection enters, stays open over details,
  and closes 390 ms into the collection's exit. Both artwork swaps were observed on the emulator.
- [x] Backpack and Box detail cards share the iOS visible-body sizing and
  per-identity floor geometry. The Android layout probe covers all 22
  identities at compact phone, iPhone 13 and portrait tablet sizes. Emulator
  review includes mounted Honey and Juice in Backpack and Honey in Box.
  Exact live silhouette-following and physical appearance remain open.
- [x] The collection/detail exchange keeps one backdrop and one visible
  paper. The collection yields at 195 ms and returns at 260 ms after a
  detail close.
- [x] The idle nudge uses the iOS 10-second eligibility window and stops
  on pickup, modal entry, backgrounding, and board replacement.
- [x] Home recordings show Journey leaves and petals, Arcade balloons, and
  Settings dice. Repeat the lifecycle comparison on physical hardware.
- [x] Home captures show the softer selected-icon shadow and the CTA shimmer.
  The two-sweep schedule is implemented for all three slides.
- [x] Pixel 7 emulator install and Backpack navigation preserved the save
  byte-for-byte. Physical timing and tablet layout still need review.
- [x] Pixel 7 opened and flipped all three Arcade mode cards, opened the
  corresponding board, resumed after backgrounding, and returned to the Hub
  and selected Home slide. The seeded One Lucky Drop run advanced to Round
  02 and displayed the reached-round summary after a subsequent loss.
- [x] All three Arcade mode cards play the original iOS enter layer and
  swoosh, and X plays one Back click and one exit swoosh. Emulator playback
  receipts also cover Android Back and Settings Story and Privacy. Gameplay
  modal cue routing was compared in source. Physical speaker mix remains open.
- [x] Pixel 7 opened Arcade Box and Cubero Story, and opened Backpack from
  Journey Hub, Forest, Beach and Area 55, returning to each origin. These
  collection checks used Reduce Motion.

The [Android audio checklist](../../docs/audio/ANDROID_AUDIO_PARITY_CHECKLIST.md) tracks cue sources, runtime evidence and remaining audio checks.

## Audit at a glance

| Surface | Android today | iOS acceptance owner |
| --- | --- | --- |
| Home and launch | **Partial.** All three slides, Home artwork, slider motion, fixed nav slots and CTA art are present. Journey, Arcade and Settings open from the selected hero or CTA. Authored motion and layout comparisons remain open. | `JimiV9HomeView`, `JimiV9Motion`, `JimiHomeHubController` |
| Journey hub and Worlds | **Partial.** All three world maps navigate, project the original layouts and gate all 30 boards by progression. Backpack opens from the Hub and each World and retains the originating route. Collection animation and physical acceptance remain open. | `NativeAppController`, `JimiV9HubView`, `JimiNativeWorldView`, `NativeBackpackView` |
| Stage cards | **Partial.** Earned Forest 01 card flights, two swipe directions, both stat sheets and their X returns passed on the Pixel 7 emulator. Art, unlocks and history are projected from the saved profile. World-wide polish and card reveal paths remain open. | `JimiNativeWorldCardView`, `JimiNativeWorldEffects`, `NativeScoreModal` |
| Stage transitions | **Partial.** Forest, Beach and Area 55 Stage NN covers share the painted-board handoff. Android samples the iOS scene and cloud plans, including Beach's moving props and Area 55's fighter and beam tracks. Authored sound mix and physical motion acceptance remain open. | `NativeThemedBoardTransitionController`, `NativeTransitionScenePlan`, `NativeJourneyTransitionAdmission` |
| Board, HUD and sheets | **Partial.** Shared Swift Journey engine, 5/7-column board, tutorial HUD gates and selected Special animations are present. HUD X opens Exit with Restart and Exit actions. The score and combo counters open their gameplay history sheets. Gameplay Backpack shows the current World's earned and locked collection. | `NativeBoardScene`, `NativeGameplayViewController`, `NativeEndRunOwner`, `NativeScoreOwner` |
| Results and unlocks | **Partial.** Journey has separate full-screen clean and failed results, a last-move announcement, score and bonus count-up, and the first-clear reward reveal. World-specific particles, reward glow and the played-card return spin are implemented. Authored result audio is connected. Exact effect rendering and a cue-by-cue timing comparison remain open. | `NativeResultOwner`, `NativeResultPresentationPlan`, `NativeJourneyRewardController`, `NativeRewardPresentation` |
| Arcade | **Partial.** Home opens the Arcade Hub, three mode cards, Box and playable boards. The shared Swift bridge owns variant saves and ranked results. Arcade cards, board music, and the first result cues use iOS audio. Authored rounds, cards, early-mode coaching and exact audio timing still need a side-by-side pass. | `NativeArcadeHubView`, `NativeArcadeVariant`, `NativeArcadeRoundPresentation`, `NativeArcadeBoxContent` |

## 1. Home and launch

- [x] Cold Tap Tap intro uses original artwork and the prepared character.
  Pixel 7 recordings cover the handoff into Home and both Journey exits.
- [x] Journey, Arcade and Settings slide selection, drag and footer tabs.
  The fixed tab slots, rounded paper tray, inner shadow and 380 ms
  selection motion were checked at phone and tablet sizes in the emulator.
- [x] Home entrance and first idle frame share a cloud offset. Logo and
  shards follow the finite entrance and exit when Journey opens from the
  artwork or the CTA.
- [ ] Compare all three slide arrangements and original sculpted CTA faces,
  both entry points per slide, pressed state, release bounce, idle, swipe
  snap and canceled selection. Arcade's hero and CTA now open its Hub.
- [ ] Compare Home cloud groups, depth, drift and parallax across startup,
  swipes, rapid tab changes and the first settled frame after return.
- [ ] Check the authored entrance and exit for each title, hero, shard, CTA,
  footer tab and shadow. Match interrupted motion to its painted pose.
  Confirm the footer remains fixed and touch targets stay reliable on tablets.

## 2. Journey hub, Worlds and Stage cards

- [x] Visible navigation targets accept taps during Android screen entry.
  Pixel 7 verified Forest from the entering Hub, Back from the entering
  World and Hub, and Stage 01 while its card was still settling.

- [x] Forest, Beach and Area 55 open using the shared World layout.
  All three flag counts sit on the appropriate cloth on Pixel 7. The
  shared header retains its 66pt content baseline and original arc and shadow.
- [x] Board identity, locks, Continue and saved stage statistics use the
  shared progression. The map restores its scroll offset on return.
  Per-Unit entry delays were compared for the three Worlds.
- [x] **Journey Hub flag placement and spacing.** Flags pivot at the rope
  attachment, with the Native iOS per-World placement and mirrored Area 55
  cloth. Android's painted inter-island gaps are 30% smaller than the prior
  review build. Phone and portrait tablet viewport captures retain all flags.
- [x] Journey Hub groups each island and flag in one route shell. Entry
  uses the iOS 80/170/260 ms stagger and 560 ms spring. Selected and
  sibling exits use the iOS two-leg collapse, with separate cloud and flag
  tracks. Back can interrupt the Hub entrance. World clouds retain their
  painted pose when their entrance is interrupted or when idle yields to exit.
- [x] **Backpack from Journey.** The Hub or World plays its standard exit
  before the Backpack header, section captions and visible cards enter.
  Close stages the reverse handoff to the retained origin. The grid uses
  the navigation row as its inset, with the iOS section type and phone gutters.
- [x] **Backpack Story presentation.** Android uses the shared paper flip,
  independent scrim and Close tracks, iOS title casing and two-word color
  accent, animated selected artwork and a floor shadow. Reduced Motion
  keeps the settled illustration and shadow.
- [ ] Compare physical Backpack frame pacing, artwork idle, unread alerts
  and Story sheets. The Journey and gameplay Backpack share the catalog.
- [ ] Compare the top navigation controls and background handoff across
  Hub, Worlds and Backpack. Cover Back during entry, rapid taps,
  scroll/tap cancellation and one-hand touch targets.
- [ ] Audit each visible Unit's island float, entrance, exit, hit target
  during motion, star bounce and burn, cloud layers, and World-specific
  ambient art. Include first, middle and last islands on phone and tablet
  and prove offscreen effects retire.
- [ ] Compare interim appearance, spotlight, hand, card pickup, locked
  feedback, horizontal scrub, flip and flip-back, snap, rarity foil and
  landing spring. Keep Stage score and combo sheets tied to that Stage's
  records. Verify their X, Android Back, repeat opens and partial gestures.
- [ ] Capture hub exit, World entrance, World return, and card enter and
  exit side by side for each world at normal and reduced motion.

## 3. Board transitions and HUD

- [x] Android's board-artwork barrier delays the dice wave until the
  relevant first frames are ready. Isolated Forest entry passed
  background, process recreation and reopen. Continue reopened the same
  saved layout and score.
- [x] Forest 01 Continue played the original scenery and digit timing on
  Pixel 7, with the prepared board under the cover until it had painted.
- [x] The shared renderer projects Beach surf, shore and prop tracks and
  Area 55 ground, robots, fighters and beams using the original art. The
  deterministic projection probe checks all three worlds at phone and
  tablet sizes, including digit timing and scene retirement.
- [ ] Compare the three covers side by side through Play, Continue and the
  next stage. Compare the Forest, Beach and Area 55 ambience and soundtrack
  ducking, and physical haptic and tablet motion acceptance.
- [ ] Match board scenery, holders, pop-in stagger and the first readable
  frame to iOS. Check that touches are admitted only after the prepared
  board paints, including interruption, rotation and reduced motion.
- [x] Initial tutorial objective, guide, Special ribbon reveal and later
  HUD gates were exercised in Forest. Pixel 7 also reached the first
  delivery, Wee Bee Story, combo lesson and completion.
- [ ] Compare each close, score, combo, Backpack or Box icon's entrance,
  press, bounce, hold and return. Audit the score count-up, combo levels,
  Special meter charge/drain and input locks.
- [x] HUD X opens the Exit sheet and pauses board presentation. Exit
  delegates to the existing save-and-return route.
- [x] Exit uses the original iOS paired Restart and Exit artwork. Restart
  replaces the current Stage attempt after the new board becomes ready.
- [ ] Compare the Restart-specific retained HUD and board transition
  against iOS and exercise interrupted motion on physical devices.
- [x] In-game High Score shows the live score and the three most recent
  Journey clears. The Combo sheet shows the live combo and up to two
  best saved combos for this Stage. Both use the paper motion and close
  back to the same board. Stage card history keeps its own data.
- [x] **Coin artwork and HUD arrival.** The flight uses the six original iOS
  coin atlases with 60 Hz frame selection, tracked fan lanes, an accelerating
  trophy approach and the gentler TNT launch. The trophy and score number
  react independently on the credited arrival. Check physical frame pacing
  and compare the authored arrival sound on phone and tablet.
- [ ] Compare authored HUD modal cues, drag feedback, and tablet layout
  side by side for the gameplay sheets.
- [x] Gameplay Backpack uses the iOS collection catalog, die holders and
  padlocks for the active World, with detail and return to the board.
- [ ] Finish gameplay Backpack unread state, authored motion and Arcade Box.
  Exercise all Worlds, the tutorial, threshold arrivals and repeated visits.

## 4. Board interaction and Special effects

- [x] Pixel 7 normal-speed verification proved rapid 3 + 2 → pickup of
  the new 5 → 5 + 1 at painted contact with one debit per move. The shared
  Swift probes produced matching seeded traces and exercised all 30
  Journey openings. Repeat the regression as presentation changes.
- [x] **Rapid carry during the previous effect.** The Pixel 7 developer board
  reproduced a held 1 appearing over the preceding 2 + 1 receiver before
  snapping back to its own 1 + 5 drop. The previous absorb clock now stops
  writing the drag pose when its captured donor overlay retires. The same
  gesture on the signed build keeps the 3 visible and the carried 1 in its
  original column, then both moves settle. The Swift fixture also admitted
  both moves and debited exactly twice. Before and after frames are in
  `/Volumes/Stack To Six Android Tooling/build/android-parity-round/merge-results/rapid-drag-before-after.jpg`.
- [ ] **Target edge.** The draw path now follows the painted receiver's
  inset contour and pull pose. Compare entry, hover, drag-away and stack
  for deep stacks, edge cells and both board widths.
- [ ] **Carry shadow.** Removed the oval from the shared live carry and
  reject-return paths. Check every identity, including interrupted drags.
- [x] **Input during regular Backpack and Box drop.** The board continues
  accepting eligible dice through the queued drop and flight. Swift retains
  the incoming die's individual handoff gate. ARM64 covers pending, flight,
  landing and suspension for Journey and Arcade. Pixel 7 recorded an ordinary
  stack during the carrier opening.
- [ ] **Backpack delivery.** Ordinary Journey meter delivery now enters from
  the lower-right and uses the reserved die and slot. The guided tutorial
  uses the centered entrance authored for that lesson. Verify post-tutorial
  deliveries on both board widths and check Arcade's Box separately.
- [x] **Wild refill first paint.** The numbered replacement uses the iOS
  560 ms bounce from zero scale. Secondary entries follow the primary
  painted arrival, with separate Magnet and TNT impact schedules and
  separate locked bonus holders. The Pixel 7 Wee Bee fixture exposed the
  previous nearly full-size fade and showed the corrected growth.
- [x] **Merge 6 recoil and holder opacity.** The Android board samples the
  iOS shake configurations at ordinary and Wild contact, with a second
  pulse at Magnet convergence. Journey decor follows the damped iOS
  translation and TNT finale artwork follows the board offset. Both
  ordinary and Wild refills keep a zero-scale first paint and bound the
  elapsed time after a missed frame. Ordinary input waits for a usable
  refill paint and a pickup inherits the painted scale and tilt. The
  destination Six has its own contact bounce, and board recoil can recover
  after the next drag starts. Closed holders retain their Swift model alpha,
  capped at 25% for legacy locked-zero faces.
- [x] **TNT-family impact transactions.** Match the shared iOS reservation,
  per-target impact, coin origin, delayed meter, and final settlement.
  Laser keeps the struck die ID and changes its face at beam contact.
  The shared engine probe covers all 22 Wild and Special identities from
  both drag directions on five and seven columns, plus Laser suspension.
- [x] **Wild and Special Merge 6 caption halos.** The shared Android caption
  renderer uses the four iOS glow layers. Emulator captures cover Balloon,
  base Star, base Juice, Bloob and Flower. The Balloon recording covers
  entry through retirement. Physical phone and tablet visual checks remain open.
- [ ] **Wild input and presentation parity.** Compare ordinary input during
  released Wild tails, Magnet's phased cascade, per-identity finale timing,
  Laser glow, audio and haptics, and physical timing on both board widths.
- [ ] Compare touch-down hit area, drag trail, legal-target feedback,
  rejected return, stack contact, tilt, shards, smoke, multiplier, score,
  and handoff for ordinary merges. Test multi-touch, lost focus, edge
  drops, restart, and final board admission.
- [ ] Compare every registered Wild and Special identity in each eligible
  Journey or Arcade mode. Exercise pickup, valid target, ordinary stack,
  Merge 6, final-effect timing, refill and terminal handoff. The developer
  fixture covers identities and base handoffs. Android projects the selected
  reservation into a dedicated presentation for all 22 identities. The
  shared engine probe verifies gameplay per identity on both widths.
  The January 2 pass traced all 22 current iOS owners, repaired missing
  Android tracks and sampled Android pickup/contact/settle in the Developer
  fixture. Keep full device comparisons open for eligibility, Reduced
  Motion, interruptions, exact cue onset and speaker mix.

## Wild and Special parity checklist

The shared Swift registry supplies the four gameplay archetypes and all 18
Special identities. The Android engine probe exercises each identity as donor
and receiver on both board widths. The captions below are checked against the
iOS presentation owners. Captions, Android cue routing, and the engine probe
cover different parts of each interaction. The open items require matched
contact, peak and settled recordings on both platforms.

| Identity | Archetype | Caption | Animation and audio to verify |
| --- | --- | --- | --- |
| Star | Star | SPARKLE | Star field, contact layers, refill bounce |
| Wee Bee | Star | WEEEE! | Bee, leaves, brushing and happy-bee timing |
| Fishy | Star | FISHY | Exact fish media, splash and contact timing |
| Kanta | Star | CLANK! | Walking cue, stomp, exit mix and retirement |
| Bloob | Star | BLOOB | Splat, reverse pose, beam and splat timing |
| Kite | Star | FLY AWAY | Companions, flags, glyphs and exit |
| Cubero | Star | Hiyaa! | Wave, debris, contact and cutoff |
| Juice | Juice | BUBBLY | Bubble, straw, lid, cup and removal |
| Balloon | Juice | BALOONEY | Balloon entry, contact and pop tail |
| Mushroom | Juice | SHROOMY | Mushroom and Juice-family contacts |
| Robo Cube | Juice | BIBI - RIBI | Nameplate, entrance, recoil and voice |
| Beach Ball | Juice | Boooing | Bounces and legacy saved identity |
| Magnet | Magnet | SWOOP | Convergence, force tail, phased respawn and handoff |
| Bottle | Magnet | S.O.S. | Glass, identity force, water and clings |
| Honey | Magnet | BUZZING! | Swarm and hold checked previously. Verify force tail and handoff |
| Spaceship | Magnet | WOOMBUU | Attraction, beam, debris and exit |
| TNT | TNT | BOOM | Frame-six return, up to four timed fresh faces, impact haptics and delayed meter |
| Barrel | TNT | POOOF | Whole-board targets, wood and authored smoke cue |
| Flower | TNT | BLOSSOM | Per-target impact, leaf/spark and readable glyphs |
| Coconut | TNT | COCO LOCO | Contact deformation and loop retirement |
| Bloob Ball | TNT | GASSS! | Whole-board replacements, gas and layered audio |
| Laser Gun | TNT | ZAP - ZAP | Gun pose, beam glow and same-body face swap |

### January 2 source alignment

| Identity | Android alignment applied |
| --- | --- |
| Star | Journey-only above-HUD baby star orbit and gold main-contact shards |
| Wee Bee | Top-center hover pivot, shared contact particles and iOS light beat cadence |
| Fishy | Authored bubble plane, glints and pop rings with the original swimmer track |
| Kanta | Per-can pickup and exit cues, three pile exits, exact captured walking/Bibis fade |
| Bloob | Restored the missing render path, original reverse droplets, 66 orb and 24 die trajectories, board reaction |
| Kite | Restored the missing render path, three independent formations, flag poses and light beats |
| Cubero | Shared main-contact shards and smoke alongside the existing wave and debris |
| Juice | Original text bubbles, prop launch cues, idle fizz, paint-driven finale retirement |
| Balloon | Restored the missing render path, 24 flights, jet and side collisions |
| Mushroom | Local idle puffs, paint-driven retirement and removed unrelated Juice finale prop cues |
| Robo Cube | Captured neon clock and tablet projection, non-repeating painted head exit |
| Beach Ball | Original density-aware art, live birth cap and retirement, idle fizz and reserved impact particles |
| Magnet | Masked shimmer, main/pull contact particles, multiplier, receiver and pull pivots |
| Bottle | Captured outward hold and convergence return, receiver cleanup and native pull cue order |
| Honey | Three-bee orbit, velocity-driven chase and re-entry alongside the existing pull and swarm |
| Spaceship | Nine thruster lanes, hover during drag, intake shake and beam/exit cue timing |
| TNT | Pinned debris, silhouette separation, smoke/wood depth and authored impact particles |
| Barrel | Separate whole-board wood and dice flights, captured clearance, native smoke proportions |
| Flower | Existing blossom release and per-hit smoke/shards, shared main-contact particles |
| Coconut | Per-wall squash, spin and shake, bending palm bands, loop/impact audio and return receipts |
| Bloob Ball | Layered gas envelope, native board reaction, separate wood/dice trajectories and authored scaled cues |
| Laser Gun | Same-body relay strikes with impact smoke/shards, individual shakes and final-pair gun fake-out |

The shared Wild contact renderer samples the regular Merge 6 particle recipe
at the committed destination with the iOS shard palette. Captured motion
oracles cover Kite, Honey, Magnet shimmer, Bloob, Juice bubbles and
retirement, Beach Ball flights and Robo neon. Android playback logs record
sample starts, gains, rates and scheduling lateness. These measurements
leave device-wide rendering, physical speaker mix, and interruption cases
open. Evidence is under `review-archives/special-dice-parity` on Transformer.

- [x] Android ARM64 engine coverage for all 22 identities, both drag
  directions and both widths. Core TNT also checks that the eligible bonus
  target count is preserved and each impact changes its captured face.
- [x] Compare the 22 caption strings to the iOS source. Match the readable
  Flower and Kite sizing, Coconut letter emphasis and glow fade, and Robo
  divider spacing to their iOS glyph rules.
- [x] Android Developer drag captures for all 22 identities. The phone
  samples include before, early, mid and settled frames, plus logged audio
  starts per drag with Sounds enabled.
- [ ] Compare resting art, pickup/reject, Merge 6, terminal merge, caption
  entry and exit, refill, sound and haptics for every eligible Journey and
  Arcade identity. Run both motion settings, interruption and saved Continue.
- [ ] Verify ordinary input while released Wild tails continue. Compare
  contact, peak and settle at phone and tablet sizes.
- [ ] Verify physical speaker mix, haptics and visual timing on phone and tablet.

## 5. End of board, reward and next stage

- [x] The seeded bridge and Pixel 7 run cleared Forest 01, opened Forest 02,
  returned to the earned card, and preserved the board state and records.
- [x] Journey has separate NO Moves → fail and CLEARED → Clean Board
  presentations. Failure offers replay and exit. First clears and replays
  expose their respective Continue and Play again actions. The host bridge
  probe checks failure, first clear, replay, canonical scores and idempotent
  terminal commits.
- [x] First clears project the existing common or legendary result card
  from the Swift catalog. Reveal and collect precede the score count-up.
- [x] The Android result stages the Clean Board score, stars and bonus,
  uses the World-specific particles, and prepares the World beneath the
  committed result exit. The played card turns once in its retained
  scroll position after World entry, with the original card back,
  three-layer flip cue and landing smoke.
- [ ] Finish exact parity for the original New Reward SVG, Legendary shimmer
  and drag, Forest bees, Arcade victory clouds, and authored result audio.
  The Android result now follows the sampled CLEARED and NO Moves glyph
  clocks, Clean Board and Fail entry, Common and Legendary card turn and
  collect spring, and Area 55 flybys. Recheck the complete terminal
  choreography and interruptions on a physical phone and tablet.
- [ ] Run Forest 01 → 02 → map → Continue, then equivalent Beach and Area
  55 paths. Verify stage unlocks, stars, record rows, the hub flags and the
  collectible inventory all reflect the same saved result.

## 6. Arcade

- [ ] Compare the connected Arcade Hub against iOS for header Back, Box,
  variant islands and intro assistance, clouds, island idle, entry/exit,
  and both Home hit targets.
- [x] Port the three mode cards and their records faces to the shared iOS
  paper layout, cloud banks, CTA phases and drag-driven perspective turn.
- [x] Compare the Endurance front and records faces against the supplied iOS
  reference. Both Android faces paint the joined paper Close tab. The
  records face uses the lighter center crop, warm row shadows, original
  trophy and combo art, left-aligned Best Combo and right-aligned values.
- [ ] Compare physical motion, audio, artwork speech and gesture coaching
  on the three modes and through the early Arcade tutorial.
- [x] Arcade sessions use the shared Swift variant. The bridge probe covers
  Endurance, Slow Burn and One Lucky Drop, separate saves, ranked completed
  runs, meter carry or reset, and the original first-practice reward policy on
  both board widths.
- [ ] Compare visual meter tuning and first four One Lucky Drop openings through
  live play. Check ordinary refills after the initial small-value bias.
- [ ] Reuse the board interaction checks from section 4 with Arcade's
  conditions. Match round intro and Round NN, HUD, optional tutorial,
  help, Box delivery and collection, and the first action after each
  round boundary.
- [ ] Compare the mounted Round Cleared and No Moves / game over flows,
  score and reached-round presentation, Play again and return to the
  originating mode. The shared bridge checks one saved result receipt per
  round. Verify authored celebration timing, interruptions and quick Back.
- [ ] Play seeded rounds in all three modes on both board widths. Compare
  dice, moves, reserves, score, Special eligibility, round tally and the
  saved result with iOS before accepting the play loop.

## Integration and release sequence

1. **Parallel batch.** One owner handles board contact, drag overlay and
   refill presentation. A second handles carrier staging and trajectories.
   The route owner integrates the Forest transition. Keep edits separated
   by owner or by disjoint sections of the board view, then review the
   combined patch before the shared build.
2. **Runnable vertical slices.** Verify Forest Play and Continue with the
   combined fixes. A separate route owner can build the Arcade Hub and
   select its mode while the shared board contract settles. Integrate the
   Arcade board session after the shared contact and reward checks pass.
3. **Common surfaces.** Finish HUD sheets and reusable Backpack/Box
   presentation, then the Clean Board and reward handoffs. Wire both
   Journey and Arcade into the shared surfaces as each becomes playable.
4. **World and mode coverage.** Complete all three themed transitions and
   map motion, then exercise the three Arcade modes and all eligible
   Specials through results, storage and return.
5. **Acceptance.** Run the isolated Android
   [screen checks](scripts/check-release-home.py) and shared-engine probes,
   Android build and lint, and relevant feature, gameplay, audio and full
   repository gates. Install in place and verify saves. Record both entry
   and exit on phone and tablet with the same iOS checkpoint, then check
   physical touch, frame pacing, audio, haptics, backgrounding, reduced
   motion and save-preserving upgrade.

A screenshot or an installed build establishes a review point. Completion
requires matching behavior through the interaction and its return, and
separate physical acceptance for motion, touch and sound.
