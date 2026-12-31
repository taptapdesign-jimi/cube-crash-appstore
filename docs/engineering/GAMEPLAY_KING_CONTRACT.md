Native Ball refill override (user clarification2026-11-08): Beach Ball must create
exactly the same number and cell arrangement of new dice as Shroomy/Mushroom.
Canonical Native Beach Ball gameplay is Juice with Mushroom's captured4–6 bonus
count and shared primary/closed/active allocation, in Journey and Arcade. Old
saved Ball TNT/Juice/Magnet provenance remains compatible and normalizes through
the existing restore owner; no save reset or schema change. Retain the authored
Ball finale, its original media, input/transaction/lifecycle ownership and existing
production combo-based coin policy; the legacy non-combo final-pair branch keeps
its three coins. Final merges still produce no board or meter dice.
This supersedes Ball's former four-target TNT replacement behavior only; other
variants, preserved PWA rules and immutable historical references are unchanged.

Native iPad Wild-meter tuning override (user decision 2026-11-04):
Normal Native gameplay on iPad credits 70% of the previous Wild-meter gain per
accepted action, including Journey and every Arcade mode. The device factor
multiplies existing mode/stage/spawn modifiers once; Slow Burn remains at its
existing half-rate relative to Endurance (effective 0.35 before stage/spawn
modifiers on iPad). iPhone retains factor1. First-play tutorial milestones through completion,
already-earned/saved charge, thresholds, drop animation, rewards, one-drop limit,
carry/reset, RNG, input and save schema remain unchanged. NativeBootstrap selects
the runtime factor by actual device idiom, not saved board dimensions. This is an
approximate feel adjustment; proportional cell-count fairness is not established.

Native World-final result override(user2026-11-01): successful local Stage10
(boards10,20,30),both first clear and replay,shows Back to World as primary
and Play again as white secondary. Primary uses existing Journey exit/World
preparation;secondary uses existing same-Stage restart. This takes precedence
over ordinary first-clear Continue/replay primary choice below. Other Journey
stages,Fail,Arcade,first-play tutorial completion and saves remain unchanged.

Native Journey result primary override(user2026-11-01): first successful clear
of a not-yet-completed Stage shows Continue and uses existing next-Stage route.
Re-clearing an already completed Stage shows Play again and restarts that same
Stage through the existing restart owner. Capture first-clear status before the
attempt commits(progression.completedJourneyBoards);a new high score or improved
stars does not turn a replay into a first clear. Fail and Arcade behavior,
reward/score/star persistence and Stage30 boundary stay. First-play tutorial
completion retains its existing Continue->World exception,including imported
profiles with an already completed tutorial Stage.

# Stack to Six Gameplay KING Contract

Native Beach Unit03 Ball probability override(user2026-11-08): on Journey board13,
the first Ball remains uniformly introduced among the first three Special drops.
After each completed Ball, its next-drop probability becomes40%,20%,10%,5%,then2%
and stays2%. Other identities share the remaining weight in the existing eligible
Beach pool,including discovered replay dice. An additive per-run Ball count is
serialized and advances only through canonical completed meter-drop bookkeeping;
reservation,cancellation and non-Ball drops do not advance it. New/restarted runs
reset naturally. Legacy saves preserve introduction evidence and use visible Balls
as a lower bound where the former save had no count. Other boards,Arcade,Ball refill,
assets,input,charge and terminal ownership remain unchanged.

Native Efficiency override(user2026-11-04): at existing eligible Clean Board result,
Efficiency=round(max(3*authoredEfficiency,0.30*preResultGameplayScore)*(1+0.5*fastShare)).
fastShare is accepted combo continuations within1second divided by all timed
accepted combo continuations;zero measured continuations gives0. Existing combo
speed awards remain unchanged. Special transactions count once at canonical
commit,using captured accepted time,not animation duration. Additive board-save
counters default0 for legacy saves;restart/new board resets them with the board.
Existing eligibility,raw Arcade round carry,result countdown,one-time commit,
Journey ranking thresholds and999999total cap remain. This supersedes earlier
instructions below to keep Efficiency unchanged;no retroactive score rewrite.

Native speed-combo override (user decision2026-11-01): ordinary continuation
remains3.5s;after Wild/Special it is5.0s(previously5.5s). NativeBootstrap opts
into speed-weighted earnedComboBonus: for an existing live streak, each normal
streak-bonus increment is multiplied by1+2*(1-dt/3) when0<=dt<3seconds,
rounded to the nearest integer;at3seconds or slower the authored increment
remains. dt uses accepted move timestamps,excluding absorb animation delay;
Special multi-target transactions capture one elapsed time at admission and
award once through existing commit owners. First move/restored timestampless
state gets no speed multiplier. Existing first-two-move zero streak bonus,
combo counts,efficiency formula,terminal eligibility and999999score cap stay.
Already-earned boosted bonus uses the existing serialized earnedComboBonus;
no timestamp/save-schema/UI/audio/asset changes.

Native Arcade run-summary scoring override (user clarification2026-10-31):
a fail after clearing at least one round (current board>=2) retains its Clean
Board result presentation and Play Again/Exit, adds earnedComboBonus and the
existing Journey efficiency formula to the current score, and saves that capped
total once. The resolution remains a fail and grants no uncleared next round.
Real round-clear automatic transitions/raw-score carry and first-round fail
remain unchanged. Bonuses use the terminal board snapshot, with no new save schema.

Native Arcade record eligibility (user decision 2026-12-31): only a terminal
run with at least one cleared round earns High Score or Best Combo. Round 1
failure still finishes the run and retires its checkpoint, without recording a
score, combo, or new record. The existing Clean Board run summary retains its
score math and one-time save. All record surfaces use the same mode-scoped
qualification. Legacy scores need a positive rounds-won receipt; a legacy
combo without that field needs an unambiguous date match to a qualifying score.
Ambiguous history is excluded from records, and reading records does not write
or reset saves. Journey already requires a clean Stage for both records.

Native Journey level-star ranking override (user decision2026-10-21): all30
Journey boards share the v1 ten-row score table by local Unit01–10 in
`NativeJourneyContent`. Clean completion earns at least1 star, threshold2/3
earns2/3;3 grants Legendary. Existing combo/efficiency scoring is unchanged.
Persist best successful awards, preserve legacy stars/cards and never promote
from a failed high score. Full rationale, retuning/version and exact table:
[`JOURNEY_LEVEL_STAR_RANKING.md`](JOURNEY_LEVEL_STAR_RANKING.md).

Status: **ULTIMATE BEHAVIORAL AUTHORITY**
Established: 2026-08-27
Behavioral reference: Git commit `17d42949225380ac8a3ee8cef9045af10d2a74ff` (`v2.0.653`)
Product: **Stack to Six**

## 1. Authority

This document is the highest-priority contract for Stack to Six gameplay behavior. It protects the real, user-accepted gameplay that exists at the behavioral reference above while allowing implementation details to be improved safely.

If a cleanup, refactor, optimization, feature, migration, test, comment, or older document conflicts with this contract, **this contract wins** unless the user explicitly changes the desired gameplay behavior.

This is a behavioral baseline, not a claim that every visual surface of `v2.0.653` supersedes the immutable production recovery tag in `APPROVED_PRODUCTION_BASELINE.md`. The historical `production-benchmark-v2.0.636` must remain preserved.

## 2. Protected scope

The following behavior is locked:

- board state, grid membership, active-tile classification, stack depth, tile visibility and tile destruction;
- legal and illegal drag/drop behavior, hit ownership, pointer ownership and drag cleanup;
- regular stack and merge rules;
- merge-to-six spawn behavior and final-merge behavior;
- every registered wild/special archetype's gameplay handoff;
- clean-board, stuck/NO MOVES, fail, Play Again and next-board decisions;
- Journey versus Arcade routing and progression ownership;
- start, restart, load, resume, background/foreground and navigation lifecycle;
- save compatibility and recovery behavior;
- input lock scope, acquisition, revalidation and release;
- ordering between gameplay commit, visual tail, HUD/star reward and terminal presentation.

Animation art direction is governed by `JOURNEY_ANIMATION_CONTRACT.md` and accepted feature-specific contracts, but animation code may never change gameplay decisions or leave input/state ownership behind.

## 3. Explicit asset preservation order

Until the user explicitly revokes this order:

- **MUST NOT** optimize, recompress, resize, rename, deduplicate, relocate, delete or replace assets;
- **MUST NOT** use asset size, duplication, filename style or folder structure as a cleanup blocker;
- **MUST NOT** remove an asset merely because static analysis finds no direct import; runtime-relative lookup, native packaging and future authored use remain possible;
- asset work is reserved for the user's separate final pre-Apple session;
- release audits may verify that required files are packaged, but may not mutate or recommend cleanup of the asset library in this phase.

This order must survive later folder/code cleanup. A general request to "clean the project" does not authorize asset changes.

## 4. Canonical owners

There must be one decision owner for each gameplay concern.

| Concern | Canonical owner | Contract |
| --- | --- | --- |
| Gameplay snapshot | `gameplay-snapshot.ts` | Classifies the live board once for a decision. |
| Continue/wait/spawn/complete/fail | `gameplay-resolution-engine.ts` | Central decision authority. No new parallel terminal resolver. |
| Final merge | `final-merge-rules.ts` plus resolver | Finality comes from the active physical merge snapshot, not a local animation flag. |
| Legacy end-game observation | `endgame-checker.ts` | Compatibility/diagnostic input; must not independently override the resolver. |
| Input permission | `input-gate.ts` | All gameplay-wide and wild-only locks pass through the shared gate. |
| Drag lifecycle | `drag-core.ts` and installed drag owner | One active pointer/drag owner; cleanup before replacement. |
| Tile removal | `tile-lifecycle-service.ts` and established board helpers | Grid, tile list, input and display ownership must be cleared coherently. |
| Run origin | `run-mode.ts` | Arcade is `arcade_home`; Journey is `journey`. |
| Terminal presentation | `endgame-flow.ts` via the central app-core handoff | One clean/fail/continuation handoff. |
| Board generation lifecycle | `app-core.ts` plus extracted `app-core-*` owners | Old async work cannot cross a new gameplay generation. |
| Save/load | `app-core-save-*`, `app-core-load-*`, atomic storage/recovery owners | Save schema changes require compatibility or an explicit migration. |

`app-core.ts` remains the orchestrator. New business decisions must not be added there when a canonical decision owner already exists.

## 5. Locked gameplay behavior matrix

### 5.1 Regular drag, stack and merge

| Scenario | Required result |
| --- | --- |
| Valid regular pickup | Drag starts when the tile is active and no applicable input lock exists. |
| Valid stack/drop | Mutation commits exactly once and the tile remains bound for subsequent legal play. |
| Valid regular merge below six | Merge commits, score/combo/state update once, then normal continuation runs. |
| Regular merge equals six with other active blockers | It is **not** terminal; required spawn/continuation occurs. |
| Only physical regular pair sums to six | It is final complete; no extra gameplay tile is spawned. |
| Illegal target/drop | Board state is not mutated and the source returns through the canonical drag cleanup. |
| Rapid sequential drags | A completed accepted drop cannot be rejected by a stale previous owner or stale input lock. |

Regular tiles use a stable parent hit area and child visuals do not intercept the regular hit target. Special dice may retain their explicitly authored child interaction path.

### 5.2 Wild and special dice

| Scenario | Required result |
| --- | --- |
| Wild/special plus regular reaches final six | Resolver completes the board when those are the only physical active merge participants. |
| Magnet still has playable pull/merge work | Continue/wait; never complete early. |
| Special gameplay transaction is active | Terminal evaluation defers until the transaction releases or is safely cancelled. |
| Visual tail remains after gameplay commit | Every stable ordinary stack/merge through six may resume, including a new ordinary merge-6; a visual tail alone must not create a global gameplay or terminal lock. Special dice and exact tiles still owned by unfinished gameplay mutation remain gated. |
| Hidden/pending-removal residue | Must be classified by canonical active-tile rules and must not create false finality or false stuck. |
| Locked future placeholder | Must follow canonical placeholder classification and must not invent a playable physical blocker. |

New visual variants must map to an existing gameplay archetype unless the user explicitly requests a new gameplay rule.

Native Journey order (user decision 2026-10-18) swaps the first two dice and
cards in each World: Forest Bee then Star; Beach Juice then Fishy; Area 55
Bibi Ribi (Robo Cube) then Kanta. Common/legendary and both card densities use
the same mapping. Existing later cumulative unlock thresholds remain unchanged.
All 30 Native Journey boards choose uniformly from their current cumulative
pool, including the first meter reward. No forced introduction, fallback-first
die, Beach alternation, history/streak override or extra weighted draw is allowed.
The persisted wildSpawnCount and existing saved dice remain valid; this changes
new reward selection only. Tutorial demonstration remains separate; Arcade now also uses random selection from its first drop. NativeJourneyContent owns this policy;
preserved PWA rules and assets are unchanged.

**Native Wild Star availability override (user decision2026-10-16):**
Plain Wild Star (Star archetype with no visual variant) is a Forest-only Journey
reward: boards2–10 include Star in their cumulative pool;
Beach11–20 and Area55 21–30 never select plain Star. This overrides plain-Star
membership in the historical Area55/PWA description above for Native only.
Fish, Bee, Kanta and Cubero retain Star gameplay and their original visuals.
Forest Unit2 unlock uses the existing Backpack milestone (Unit2 or later opened/played,
or Unit1 completed, or equivalent durable Forest progress); the default unplayed
interim1, other Worlds and tutorial completion alone grant nothing. Once unlocked,
plain Star is eligible for normal Arena/Arcade rewards. Before unlock, Arcade
normal pools exclude it and remain nonempty. Arcade uses random selection from the first drop; its former introductory sequence is removed (2026-10-19). Journey forced-first rewards are removed.
Existing saved tiles, scripted tutorial demonstration, final-merge behavior and
save format version are preserved. An additive optional wildStarUnlocked Bool
latches existing Forest evidence before World changes; old saves decode without it.
Restriction applies to future ordinary meter selection;
no persisted tile is deleted/replaced. Preserved PWA source/oracle is unchanged.

- User-requested Native carrier independence (2026-10-14): a reserved Journey backpack or Arcade crate drop owns its die through travel, landing and presentation handoff. Concurrent ordinary or Wild/Special merge-6 effects cannot capture its transform or cancel its bookkeeping. Explicit route/restart/generation retirement still cancels the obsolete owner; background/modal pause retains normal lifecycle ownership.

### 5.3 Clean board and final merge

- Clean Board Combo bonus (user-requested 2026-09-21) belongs to the current
  attempt, independently of the persistent longest-combo record. Every streak
  of length `n >= 3` earns `50*n + 25*(n-3)*(n-2)/2`; shorter streaks earn zero.
  Incremental credit includes the final live streak and Magnet combo jumps once.
  New attempts reset the reward; save/resume preserves earned points and starts
  a new live streak. Legacy saves without this optional reward start at zero.
  Reward projection and the result modal must use the same captured total.
  Live combo timing/multipliers and Arcade round carryover remain unchanged.
- Clean Board Efficiency includes a move-saving reward: retain the existing
  completion/stack component and add `4 × baseBonus × (remainingMoves / maxMoves)²`,
  with the move ratio clamped to 0..1. Total Efficiency is bounded to 0.30..5.00
  times the board bonus. This user-requested scoring change (2026-09-20) rewards
  short Wild-assisted clears independently of accumulated score, elapsed time and
  combo. Existing Combo scoring, score caps and Arcade round carryover are unchanged.
- Resolver output is authoritative.
- A resolver error **MUST fail closed** to `wait`; legacy output cannot authorize clean or fail.
- Legacy last-merge booleans may remain diagnostic but cannot override central final-merge rules.
- A final regular or final wild merge must preserve its final snapshot through animation/residual cleanup.
- Clean presentation occurs once through `triggerCleanBoardFlow`/the canonical terminal owner.
- No duplicate modal, reward, next-level or save commit may occur.

### 5.4 NO MOVES and fail

- Candidate stuck state does **not** immediately own all input.
- The confirmation window remains playable.
- From the first visible `NO MOVES` candidate frame, navigation alone is locked: HUD X, an already-open End Run restart/exit, the menu handoff and the final `exitToMenu` boundary must not replace the board underneath the terminal presentation. Only the CTA owned by the mounted Fail/summary modal may explicitly bypass that navigation lock.
- Immediately before fail presentation, the board is re-snapshotted and re-resolved.
- `terminal-no-moves` is acquired only at the atomic final commit boundary.
- After acquiring the lock, the board is checked again before presenting fail.
- Any board mutation, active drag, wild continuation, gameplay transaction, end-game guard or changed signature cancels/defers the candidate.
- Cancellation releases every flow-owned lock and schedules safe reevaluation.
- Resolver failure during stuck confirmation fails closed and retries; it never falls back to an unverified fail.

### 5.5 Merge-six rescue

The current stuck-path repair is protected compatibility behavior:

- an unlocked, non-special, non-final lingering regular six may be consumed only when other active tiles prove the board should continue;
- its grid cell is captured before removal;
- removal clears grid/input/display/tile ownership through established helpers;
- one mandatory replacement attempt is made at that cell;
- successful replacement clears the pending repair marker and restarts end-game evaluation;
- final-merge sixes, magnet-owned sixes and pull-owned sixes must never enter this rescue;
- failure to respawn may continue stuck evaluation only through the existing guarded path.

This rescue may not be deleted or generalized until an equivalent tested canonical resolver/spawn transaction replaces it.

### 5.6 Journey and Arcade

- Arcade progression must not write Journey progression.
- Journey completion targets the current Journey board and returns through Journey-owned routing.
- Arcade completion advances the Arcade run/stage through its owner.
- Shared gameplay rules remain identical unless a mode difference is explicitly represented by `run-mode.ts` and tested.
- Internal persisted `board` identifiers must not be renamed merely to match player-facing Stage/Round terminology.

### 5.7 Restart, Play Again, load and navigation

- User-requested Native failure containment (2026-10-12): an internal die presentation or Source phase rejection must not automatically navigate out of gameplay, restart the round, commit a result, or save a partial phase. A valid retained cleanup owner continues its existing lifecycle. A genuinely rejected phase retains the board and last coherent durable save under its authority gate, with an explicit authored Replay Board/Exit choice. Replay clearly restarts the round and uses the existing restart owner only after the player chooses it; unavailable or failed preparation retains the choice. No generic reconstruction of in-flight captured closures or silent rollback is permitted.
- A new board increments/changes generation ownership and cancels old end-game timers, animation frames and level-flow work before awaiting new entry work.
- Restart and Play Again clear transient gameplay locks, special transactions, stale tiles, FX owners and pending terminal state.
- User-approved Native Exit-menu Restart (2026-10-11) installs a fresh board directly after existing resource/readiness admission, without a Journey board transition or Arcade round announcement. This applies uniformly to all Worlds/Units; fresh-generation cleanup and normal board entry remain owned by their existing services. User-approved Exit-menu Restart (2026-10-12) keeps top/bottom gameplay chrome settled while only the dice grid reenters. Direct announcement-free Native restarts retain the previous painted view until the incoming board first-frame receipt to avoid exposing an unprepared frame. User-approved Native Fail-screen Play Again (2026-10-12) likewise starts the fresh board directly with normal board entry, without Journey board transition or Arcade announcement. User-approved Clean Result Play Again (2026-10-12), including Journey next-board continuation, skips the board announcement and enters dice plus upper/lower HUD. Progression and score carry remain unchanged; Arcade automatic next-round cue retains its owner.
- User-requested Native Arcade automatic Round01→02 and later round continuation (2026-10-13) preserves visible settled upper HUD and lower Round indicator through the clean cue and incoming dice wave, matching preserved PWA. Only board residue exits; incoming prepared gameplay adopts settled chrome and retains old painted coverage until its actual first-frame receipt. Fail, Journey, tutorial and Homepage entry retain their existing presentation.
- Save loading either restores one coherent board or enters the existing fresh-board recovery path; it must not combine two partial boards.
- Navigation cleanup must not destroy application-wide shared services needed by the next screen.
- Background/foreground recovery must not allow an old callback to mutate the current board.

## 6. Runtime bridge policy

`window.CC` and named window hooks are compatibility adapters, not an invitation to add global state.

- Existing bridge methods remain until all call sites and recovery paths are migrated.
- New gameplay modules should use typed imports or injected capabilities instead of adding globals.
- A bridge method must delegate to one canonical owner; it must not contain a second implementation.
- Removing a bridge requires repository call-site proof, runtime/console compatibility review and `qa:gameplay-lock`.
- The current inventory and migration classification live in `RUNTIME_BRIDGE_CONTRACT.md`.

## 7. Legacy strangler protocol

Every legacy candidate must be classified before modification:

- `KEEP`: active canonical or safety behavior;
- `ADAPTER`: active compatibility bridge delegating to a canonical owner;
- `REMOVE`: proven no-op/unreachable with no runtime or external contract;
- `UNKNOWN`: ownership is unclear; do not change it.

Removal requires all of the following:

1. direct and indirect call-site search;
2. runtime flag/event/storage-key search where applicable;
3. replacement or proof of no behavior;
4. focused regression test;
5. `qa:gameplay-lock` and `qa:full` pass;
6. physical test when touch, animation feel, lifecycle, performance or native behavior can change.

No big-bang rewrite of `app-core.ts`, `drag-core.ts`, `endgame-flow.ts`, `input-gate.ts`, the resolver or save/load owners is allowed.

## 8. Change and versioning protocol

For every future gameplay-affecting change:

1. state the intended contract delta before editing;
2. identify canonical owner and all call sites;
3. add/update focused behavioral tests first or in the same change;
4. keep one ownership boundary per change where practical;
5. run `npm run qa:gameplay-lock`;
6. run `npm run qa:fast` during implementation;
7. run `npm run qa:full` before checkpoint, commit, push or release preparation;
8. use `npm run qa:ios` before native build/install;
9. physically verify touch/animation/FPS/thermal/native lifecycle when affected;
10. record source, bundle, built app, installed app and physical acceptance separately.

Versioning rules:

- immutable accepted tags are never moved or deleted;
- source version, native marketing version and native build number must be intentionally advanced and verified for release;
- a cleanup with no behavior change still requires a new checkpoint, not rewriting an accepted tag;
- rollback uses the named immutable reference, never an assumed recent commit.

## 9. Definition of done

A gameplay cleanup is done only when:

- behavior remains within this contract;
- no second source of truth was introduced;
- lifecycle ownership and cancellation are explicit;
- changed decisions have focused tests;
- `qa:gameplay-lock` passes;
- `qa:full` passes;
- asset preservation remains intact;
- physical-only claims remain `NEEDS PHYSICAL TEST` until tested;
- `CURRENT_HANDOFF.md` records the actual source/bundle/device state.

## 10. Changing this contract

Automated cleanup, refactoring, dependency upgrades, linting and agent preference may not silently change this document. A behavioral clause changes only when the user explicitly requests the gameplay change and the same change updates tests and the contract.

### Native Arcade variants — user requested 2026-10-17

Arcade Home opens a dedicated three-world Hub with individual information/Play modals. Endurance retains the existing Arcade rules and legacy durable slot. One Lucky Drop (save identifier pureDice) slowly charges the meter at40percent first-round gain (4.6percent per ordinary merge,10.12percent per nonfinal six; same pace in later rounds), allows one random Special meter drop per round, then keeps meter at zero until the next round. The additive luckyDropUsed save flag is consumed with charge before travel and survives restore; rounds1–4 use small-value opening bias80/65/50/35percent and round5+ uses existing Arcade random draws. Slow Burn uses half normal meter gains across all merge paths and carries completed-round charge into the next round; explicit restart starts fresh. Existing special eligibility/unlocks, final reward veto, transactions, drag and scoring remain canonical. Each variant owns independent durable run, pending round and score/combo/stage records, encoded additively in the Native document; absent variant means Endurance. Journey progression/rules and preserved PWA remain separate.

### Native Arcade Star archetype parity — user requested 2026-10-18

All Native Arcade variants use Journey's complete Star spawn rules for plain Star, Fish, Kanta, Cubero and Bee. Reuse the saved 1–3 Star drop count (Bee fixed at one), existing normal/endgame primary and bonus phases, physical-final guards, input release and lifecycle cleanup. Never reroll at merge or restore. Final pairs still complete without spawning. Other archetypes retain their existing mode rules; Arcade score/progression and meter variants remain Arcade-owned.

## Native Arcade final merge meter carry (user decision 2026-12-03)

On real Endurance and Slow Burn stage clears, keep the outgoing Wild meter
visible at its earned charge. Persist the final merge-six's normal charge in
the successor round, with the outgoing charge available for the live handoff.
Once the successor is visible, fill only the difference and use the existing
meter queue after physical board admission. The cleared board still admits no
die or meter drop. Keep overflow after a successor drop and persist a settled
Special even if the player has not yet made a move in that stage. Older pending
rounds keep their saved charge and fallback behavior. One Lucky Drop, Journey,
practice, losses and explicit fresh starts retain their existing rules.

## Native final merge HUD coins (user decision 2026-10-18)

A confirmed final merge-six earns visible upward coin flights to the trophy HUD before the result handoff, including ordinary, Wild and every Special variant in Journey and Arcade. This is an explicit Native reward-policy addition: final ordinary/Magnet receive one coin; final TNT gameplay archetype (all variants, including legacy Beach Ball provenance) receives three coins, only in this endgame branch; Star-family retains its saved effective1–3 count (Bee one), independent of missing board-local orbit artwork; Juice-family retains its existing1–3 selection. Each genuine HUD arrival credits the existing100 points once. Finality still vetoes every board die/meter spawn. Existing pending-HUD gates must hold terminal publication until those flights complete, then resume the exact captured final transaction/terminal once. Generation replacement/disposal cannot award stale arrivals. Nonfinal reward policy and preserved PWA behavior are unchanged.

Final-coin pacing correction (user2026-10-22): final merge coins use the same normal trophy-flight speed and stagger as nonfinal coins. Never stretch/compress that clock to match a finale duration. Existing arrival-owned score, pending-HUD receipts, visual tails and terminal publication gates remain independently authoritative.

### Native combo coin rewards — user decision 2026-10-19

Supersedes the family-specific Native coin counts above. The active Native composition root enables one total reward per Wild/Special merge-six for every original and variant, including Bee: resulting combo0–2 =>1 coin,3–4 =>2,5–9 =>3,10–14 =>4,15–19 =>5,20–24 =>6,25+ =>7. TNT archetype (original, Flower, Barrel, Laser and other compatible variants) distributes total max(combo reward, actual impact count) across actual changed dice, at least one per affected die. Extras are balanced with a private seeded shuffle:7 coins over4 targets is2+2+2+1; counts differ by at most1. No excess coin launches from merge center when impact targets exist. Allocation is captured once after actual target reservation, and each target emits its full assigned batch at impact. With zero targets, the merge center remains the fallback; final-merge policy stays separate. Duplicate/stale callbacks cannot earn twice. Magnet uses the resulting combo including its existing pull increments. Final ordinary merges retain one coin. Each arrival still credits100 points exactly once. Current Wild contact always resolves as an effective merge-six; any future non-six reward must remain one coin. Bounded existing HUD jobs admit up to7 for Native readable coins, recycle the existing three size choices and retain arrival/retirement/generation ownership. The preserved Source oracle defaults and PWA remain unchanged. No save schema or assets change.

### Arcade High Score records completed runs — user decision 2026-12-03

High Score shows one live Current row and up to two ranked results for its Arcade
variant. A stage clear advances progression and saves Continue. Only game over
records the final cumulative score, rounds won and timestamp in the same save
as run retirement. Exit preserves Continue. New Game abandons the current run.
Existing history is retained because legacy score points have no run identity.
Combo statistics keep their existing per-stage behavior.

### Arcade reached-stage result — user requested 2026-10-19

A terminal loss on Arcade Stage 2 or later presents the Clean Board run summary with accumulated score and the reached round, across all Arcade variants. Stage 1 loss remains Fail. This is presentation success only: the lost round remains logically failed, grants no Journey bonuses/progression, and cannot queue or open another round. Play Again starts the same variant at Stage 1. Genuine cleared rounds retain their existing automatic continuation and meter carry rules.

Arcade Clean Board celebration uses the world of the last committed Wild/Special merge-six in that run, preserved through saves and genuine round continuation. Ordinary merges retain it; rejected or cancelled-before-commit actions cannot replace it. A fresh run resets it. Missing provenance and Arcade-only original dice use neutral Area55. Journey retains its board-world presentation.

### Journey world-only random drop isolation — user clarification 2026-10-19

All Journey meter rewards must come exclusively from that board's unlocked cumulative World pool. Exact introduction Units follow the later first-three-drop guarantee below; other drops retain their existing same-World weights, including Mushroom's separate rarity rule. Original TNT, original Magnet and Cubero are Arcade-only; Forest7–10 excludes original TNT and retains Barrel. Legacy Forest7–10 saved original TNT resumes as gameplay-equivalent Barrel without changing score, moves, charge, RNG or tile identity. A singleton eligible pool naturally always selects its one die. The separate tutorial remains unchanged; Arcade random-drop policy is defined below.

Beach eligibility follows local Units1=Juice,2=Fishy,3=Beach Ball,4=Bottle (global boards11–14). Each addition stays in the cumulative same-World random pool; Backpack unlock labels use the same thresholds. Existing saved dice are preserved.

### Arcade random from first drop — user decision 2026-10-19

All active Native Arcade variants start with one random pool draw. No forced opening sequence. The later streak cap below limits repeat eligibility. Endurance/Slow Burn retain previously available identities (plain Star when unlocked, Juice, OG Magnet, OG TNT, Bottle, Cubero, Barrel), now randomly eligible from the first drop. Pure Dice/One Lucky Drop retains its original core-only pool and one-drop-per-round rule. Plain Star unlock eligibility and separate onboarding tutorial remain unchanged. This supersedes older Arcade authored-sequence decisions; preserved PWA oracle/assets stay immutable.

### Progressive Arcade Box — user decision 2026-11-13

This supersedes the older fixed Arcade eligibility list and One Lucky Drop core-only restriction. All three Arcade modes start with Cubero, Balloon, original TNT and original Magnet. Each actually discovered Journey Special joins the Box and future ordinary Arcade meter reward pool; merely opening or completing a card does not invent a discovery. The existing first-landed Journey discovery receipt is authoritative. Bottle and other Journey-only identities cannot drop before that receipt. Existing dice in saved runs are preserved. Tutorial practice selects randomly among its four Box identities. The Endurance Balloon trial was removed on 2026-12-30. Each Arcade mode starts with a random eligible reward. One Lucky Drop retains one Special per round and every variant keeps its existing charge, continuation and save-slot rules.

Box shows only its four base dice plus discoveries, appending each new identity in durable first-discovery order without duplicates. An additive journeyDiceUnlockOrder field records that order on the same progression mutation as discovery. Old sets have no exact chronology: migration uses available introduction-board stat dates, then stable introduction order for undated entries, without granting additional dice. Future discoveries keep exact event order across save/relaunch. Fresh profiles have four Box entries. All Box grids use three columns on phone/tablet; overflowing gameplay modal content scrolls with normal cell sizes and existing visible-cell/media lifecycle ownership.

Ordinary Arcade identity selection uses one random pool draw. User decision 2026-12-30 caps consecutive rewards at two of the same archetype across all three Arcade modes and both device families. After two, exclude that archetype for the next draw, including its variants. Continue and round changes preserve the streak for the same run. Fresh runs start with a full eligible pool. Older pending-round saves without history resume with a fresh streak. Journey discoveries determine pool membership. Mushroom retains its existing 5percent rarity when discovered and eligible. Journey world isolation, meter transactions, final reward veto, input, scoring and source assets remain unchanged.

### Native combo grace extension — 2026-10-19

Active NativeBootstrap adds1.5s to the canonical combo window: ordinary2→3.5s and Wild/Special4→5.5s, preserving each existing last-mutation anchor. The same expireCombo gate owns HUD and gameplay expiry. Source-reference default remains0 extension; no change to earned rewards, combo thresholds or save format.

### Journey discoveries and first-three-drop guarantee — user correction 2026-10-22

Every fresh attempt and Restart begins with ordinary opening dice only. On an exact introduction Unit, its assigned die must occur within the first three completed earned Special drops, on first play and replay. First appearance is uniformly distributed over earned drops1/2/3:1/3 on first,1/2 on second if still absent,guaranteed third. Reuse the existing random draw and remap the remaining pool;singleton pools necessarily select their only die. Canonical cumulative World-pool differences define introduction Units; Units without a new die do not gain an invented guarantee. All landed Backpack discoveries from the same World expand the current cumulative pool, including replay of earlier Units. Other Worlds and undiscovered future additions remain excluded.

The additive per-run earnedJourneyDice receipt and existing wildSpawnCount commit only when the actual immediate drop or staged drop continuation completes. Continue and consumption of the visible die retain the guarantee receipt; cancellation does not consume it. Missing receipts on existing runs with prior drops preserve the old guaranteed-first introduction rather than forcing it again. Restart starts a fresh run. Do not extend a level that ends before three drops, or change charge, arrival, final-merge veto, input, existing dice or artwork. Mushroom is explicitly excluded from the new generic guarantee: preserve its existing separate Unit6 first-three introduction and5percent ordinary rarity rule. Arcade and scripted first-play tutorial remain separate.

### Pending Backpack carrier and Magnet ownership — 2026-10-19

Every Magnet-archetype pull (OG Magnet, Honey, Bottle and Spaceship) must exclude a current-generation Backpack/crate carrier until its real drop bookkeeping completes and its independent handoff lock releases. A painted or landed carrier alone is not an available pull donor. The same rule governs pull routing, physical selection and Scene readiness; other available dice remain playable. The pending die remains an actual finality blocker and its existing drop, warmup, cancellation and save ownership stay authoritative. Once released it becomes eligible normally. A rejected ordinary contact must return its exact captured dragged node through the existing return animation, without admitting the move, changing saves or releasing another transaction's input authority.

A carrier pickup also waits for genuine drop bookkeeping, even if selected warmup and the independent wall unlock arrive first. After bookkeeping and wall release, a retained foreground-paint owner must transfer its exact node non-destructively to an accepted pickup or accepted Wild/Special transaction before that transaction consumes it. This does not invent a paint receipt, erase a pending reservation, cancel another drop, or globally lock input. Ordinary contact onto a bookkept destination during its remaining wall handoff retains its existing admission behavior.

### Gameplay Backpack notification is manual — user decision 2026-10-20

The first landed, previously unseen Journey die adds a persistent current-World
HUD alert while the backpack artwork remains closed. It must not navigate,
replace the board, or automatically open a collection/detail modal. Only the
player's HUD tap opens Backpack and runs the existing finite closed-to-open
fade/bounce; the icon stays open throughout the modal. Details require another
explicit selection. Accepted gameplay Backpack close (including X) immediately
starts the reverse open-to-closed animation alongside the modal exit, while the
board remains paused. Completed dismissal back to the same board acknowledges
that visit's current World notifications. Other Worlds' notifications, board state and existing
saves remain preserved. Journey navigation uses the same finite switch on its
image child during outgoing Journey exit and closes on return with the incoming
Journey header; source artwork and canonical route completion remain unchanged.

### Backpack collection discovery — user correction 2026-10-20

Journey reward-pool eligibility and reached/completed Units do not discover a
collection die. Every World collection and gameplay Backpack modal unlocks a
die only after its actual landed drop is durably announced. Already discovered
dice remain unlocked after reading, dismissal and save reload. Restored visible
eligible Wild/Special dice reconcile after actual board-entry admission; old
progression thresholds must not fabricate discovery. This collection policy
preserves reward eligibility, first-drop selection, Arcade pools and gameplay.

BLOB POD Special (`bloob-ball`,user replacement2026-10-23) uses shared Barrel/TNT whole-board ordinary-die replacement in Journey and Arcade,both directions. Historical Star-tagged Bloob saves resolve through the canonical TNT registry without changing stable IDs. Protected Wild/locked policy,capacity,endgame,save/input and arrival-owned HUD receipts follow the shared Barrel transaction. Old fixed-two Star bonus and six bespoke coin policy are retired;final merges never spawn. Gas artwork replaces smoke,with original assets and archived Shards Float Hovering recipe preserved.

Global Native new-face enter (2026-10-23): new numbered dice may remain at presentation scale0 while exact pending/bounce ownership is active. This is not an absent logical/model tile or a synthetic Source spawn marker. Physical pre-spawn/final guards retain their actual existing transaction semantics; cleanup must release pending/active entry and restore current live nodes,never old generations/successor entries. Primary/bonus receipt delivery follows the real visible bounce rather than a nominal fast timer; counters,final veto,save,input and once-only continuations remain canonical. Existing survivors keep fullsize.

## Contextual first-play onboarding (user decision 2026-10-26)
This supersedes the separate plain-Star tutorial exception above. Home Journey
opens World selection; tutorial begins on the selected first Unit Play (global
board1/11/21), uses that World's first Special, and completes via ordinary
CLEARED/result/card progression. Arcade first-play stays in its selected variant,
chooses an eligible random Special once, skips tutorial round-number entry/next
round presentation, and shows Tutorial completed/thumb/Continue before real
round1. Practice does not earn Arcade stats or advance Journey. One global
completion receipt suppresses all later onboarding. A single optional firstPlayRun
slot retains coherent guide checkpoints and selected Special; old saves default
absent. The post-Special Great merge sheet is acknowledged once per guide before
free board clearing. Original art, merge semantics and ordinary result motion stay.

### First-play mode handoff — user decision 2026-12-30

Switching between Arcade and Journey before the first Clean Board carries the
current lesson and acknowledged teaching milestones. The destination constructs
its own practice board and selects its own Special. Tile identities, practice
score, and mode-specific transient animation owners never cross that boundary.
Returning to the same World or Arcade resumes its exact durable checkpoint.
Selecting a different World opens that World’s first Unit and restores the next
lesson. A rebuilt board reoffers its Clear the Board instruction when needed. The farewell
is shown only after a genuine tutorial board clear sets the shared completion
flag. Either mode then enters ordinary gameplay without replaying onboarding.
The same shared completion flag suppresses the Tap the card coach in every
Journey World, including profiles that have only completed Arcade practice.


### Arcade tutorial finish — user decision 2026-12-30

Acknowledging the Special Bar lesson fills the meter. Only the guided carrier
can claim that charge. It delivers the saved selection from the four tutorial
Box identities once. The practice board earns no further Special drops after
that delivery. The guided Special merge and completion-assist refills and
rescues spawn only 1s and 2s. Rescues can build a final pair across multiple
merges. Existing dice in resumed checkpoints retain their values and identities.
Journey and regular Arcade keep their own meter and reward rules.
