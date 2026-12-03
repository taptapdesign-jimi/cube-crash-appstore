# Native gameplay audit — 2026-11-16

Reviewed current Native main after hidden-entry fix `3cc6d638` and its verified
physical delivery. Three independent scopes covered visibility/animation,
Core resolution/transactions, and lifecycle/input/persistence. This is a bounded
review, not a guarantee that every device sequence is defect-free.

## Confirmed finding and repair

**P1 — Reduce Motion can leave the initial board invisible.** Fresh and restored
construction owns exact hidden objects until the real entry releases them.
`NativeBoardScene.synchronize` previously skipped that entire entry when iOS
Reduce Motion was enabled, while its generic fallback could admit input. Source
entry also missed the completion receipt used for tutorial/save/meter follow-up.
Ordinary resumed Journey's Native fallback was affected as well.

Three deterministic Scene regressions reproduced hidden nodes and absent Source
completion before repair. The Source entry owner now has an immediate settlement
path: exact object/generation binding, canonical rest pose, HUD midpoint and the
existing successful completion/FIFO chain. It creates no wave random draws,
animation clock, sound or haptic. Native fallback releases its own entry roster
without fabricating a Source receipt. Normal animation remains on its existing
path. Initial pending entry is consumed after the real release, preventing a
second entry on later mounting.

## Other reviewed paths

- Ordinary spawn, pending fresh face, pickup, bounce cancellation and Magnet
  conversion: no additional proven invisible active-die defect found.
- Final pair, late-final recapture, Wild refill, TNT reservation and Magnet
  replacement, no-moves and callback identity: no new confirmed Core defect.
- Background/resume, touch cancellation, Exit/Restart, failure recovery,
  canonical save veto, atomic current/backup validation: no new confirmed defect.
- A suspected canceled locked opening was rejected as a bug after checking
  Source's mutation epoch policy. A new accepted ordinary move intentionally
  expires old delayed permits. The corrected regression verifies that the old
  coroutine still reaches finally, releases its exact lock and leaves input
  usable. Its first failing expectation is superseded, not a discovered defect.

## Verification

Evidence: `/tmp/native-gameplay-audit-20261116/`.

- Core: 576 tests, zero failures, including concurrent ordinary cancellation.
- State/save: 124 tests, zero failures.
- Native admission and KING: PASS; KING 330 tests.
- Full QA: PASS, 530 suites / 4011 tests.
- Reduced Motion Scene regressions: 3/0 PASS. Exact owner tests: 13/0 PASS,
  including immediate settlement with zero wave resources and reentrant retirement.
- Broader Native entry cohort: 22 passed / 3 failed. The three failing methods
  reproduce identically against pre-fix HEAD production implementations (only
  API-compatible optional test arguments retained). Two expect obsolete delayed
  tutorial phases; one expects an untouched Arcade run to be saved. No runtime
  change was made to satisfy these older expectations. Evidence:
  reduced-final.log / adjacent-baseline.log and both xcresults.
- Source/targeted checks PASS. Broader Native cohort FAIL with confirmed baseline
  failures; this audit does not claim a fully green Native suite.
- Physical phone unchanged in this audit. The previously reported invisible
  primary die11's historical cause remains unproven; this Reduce Motion finding
  is not asserted to explain that incident.

Normal retained Simulator Debug build/install-over/launch completed, PID54049.
Home observed, actual iOS Silent Mode On verified and both saves byte-identical.
Exact Native bundle has no test PlugIns/Web.bundle. Receipt in CURRENT_HANDOFF.md.
Physical Reduce Motion, background during drag/Special/Exit and optical timing
remain NEEDS PHYSICAL TEST.
