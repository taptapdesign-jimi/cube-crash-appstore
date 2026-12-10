# Approved Production Baseline

Updated: 2026-12-10

## Current Native checkpoint — Production ready 1.0

User-designated Stack to Six Native Git recovery checkpoint for app version 1.0.
Annotated tag: `native-production-ready-v1.0`. It includes the Native Magnet
and endgame fixes, Developer Magnet Test, score history updates, and the latest
Backpack and Arcade Box layout refinements. Physical and App Store acceptance
are tracked separately from this source checkpoint.

## Historical Native checkpoint — Production ready v2

The user approved saving this Native snapshot locally and online on 2026-12-04.
Annotated tag: `production-ready-v2`. This earlier Git recovery
checkpoint remains immutable. [CURRENT_HANDOFF.md](CURRENT_HANDOFF.md) records the verified
Simulator build and QA. Physical device and App Store acceptance keep their
separate verification records.

## Historical Native checkpoint — Finished product v1.2

User approves the current reward/Story/result application state and requests a
new Git benchmark on 2026-11-16. Immutable annotated tag: `finished-product-v1.2`.
See [FINISHED_PRODUCT_V1_2.md](FINISHED_PRODUCT_V1_2.md). This supersedes v1.1 for
Native continuation/recovery; all historical tags and separate PWA references
remain immutable. Physical delivery/acceptance and release certification stay
separate from Git preservation.

## Historical Native checkpoint — Finished product v1.1

User explicitly requests preserving the complete current Native project online
as **finished product v1.1** on 2026-11-15. Immutable annotated tag:
`finished-product-v1.1`. See [FINISHED_PRODUCT_V1_1.md](FINISHED_PRODUCT_V1_1.md).
This supersedes `production-ready-v1` for Native continuation/recovery.
All historical Native and PWA tags remain preserved. The milestone name records
the user-selected checkpoint; existing physical and App Store release limits
remain documented and are not certified by Git publication.

## Historical Native checkpoint — Production ready v1

User explicitly selects the complete current project as the new **Production
ready v1** benchmark on 2026-11-08 and requests online Git preservation.
Immutable annotated tag: `production-ready-v1`. See
[PRODUCTION_READY_V1.md](PRODUCTION_READY_V1.md).
This supersedes `native-app-production-state-skoro-pa-gotovo` for Native
continuation/recovery. Preserve all historical Native and PWA tags. The milestone
name records user acceptance; documented physical/release/QA limits remain.

## Historical Native checkpoint — Native app - production state skoro pa gotovo

User explicitly requests saving all current project work online with this name
on 2026-11-08 and selects it as the latest Native benchmark. Immutable tag:
`native-app-production-state-skoro-pa-gotovo`.
See [NATIVE_APP_PRODUCTION_STATE_SKORO_PA_GOTOVO.md](NATIVE_APP_PRODUCTION_STATE_SKORO_PA_GOTOVO.md).
This supersedes `production-95-percent-ready` for Native continuation/recovery.
The milestone records the user's accepted current state; existing physical,
performance and release acceptance limits remain explicit. Preserve every
historical Native and PWA reference.

## Historical Native development boundary (2026-10-07)

`main` now develops Stack to Six Native toward 100% native gameplay/UI.
`native-benchmark-v1` is its starting source recovery checkpoint; see
[NATIVE_100_PERCENT_PLAN.md](NATIVE_100_PERCENT_PLAN.md). It does not claim
complete native or physical acceptance. The approved production baseline below
remains the immutable **PWA** recovery reference and is not overwritten by
Native checkpoint promotion.

## Preserved PWA benchmark — FLUIDNOST

**Production Benchmark v9 — Fluidnost** is the latest user-approved recovery
point. See [PRODUCTION_BENCHMARK_V9.md](PRODUCTION_BENCHMARK_V9.md). Preserve this
tested state before any further polishing experiment.

## User-approved state

The current Stack to Six source version explicitly approved by the user as the
new benchmark from which future work continues is:

- Git tag: `production-benchmark-v9`
- App version: `2.0.653`
- Canonical branch at approval: `main`
- Native delivery status: the exact promoted runtime was built for the
  authoritative Stack to Six target, synced to bundled `Web.bundle`, installed
  over the existing app on `iPhone 13 blue`, and launched without deleting app
  data. The 2026-10-03 control/rapid stress run was physically accepted as
  `skoro pa nema trzaja` / `jako je bilo fluidno`. World preparation stayed at
  or below 32ms across 17 rapid captures; thermal telemetry stayed nominal.
  Rare Hub/exit spikes, spaceship fly-out and longer sustained thermal behavior
  retain their explicit acceptance limits.

After accepting the physical run, the user explicitly requested saving the
current state in Git as the top fluidity benchmark before proposing more changes.
It includes v8 plus the installed navigation/terminal lifecycle, finite World
transform preparation, bounded resource/audio loading and regression work.
The detailed scope and physical acceptance boundary are recorded in
`PRODUCTION_BENCHMARK_V9.md`. This request creates a local Git checkpoint;
remote publication must be reported separately and is not implied here.

## Interpretation rule

When the user says **approved version**, **approved baseline**, **perfect version**, **the version that was super**, **production benchmark**, **benchmark fluidnost**, **stable release**, or otherwise refers to the last version they personally accepted, for the preserved PWA treat `production-benchmark-v9` as the exact source reference. Native uses `finished-product-v1.1` above.

Do not infer approval from a successful build, QA pass, device installation, merge, release, or positive comment about one isolated change. Only an explicit user statement that a newer complete state is approved may supersede this file.

## Protection rule

- Never move, recreate, force-update, or delete `production-ready-v1`.
- Preserve `native-app-production-state-skoro-pa-gotovo` and all earlier Native tags.

- Never move, recreate, force-update, or delete `production-benchmark-v1`.
- Never move, recreate, force-update, or delete `production-benchmark-v2`.
- Never move, recreate, force-update, or delete `production-benchmark-v3`.
- Never move, recreate, force-update, or delete `production-benchmark-v4`.
- Never move, recreate, force-update, or delete `stable-release-v1`.
- Never move, recreate, force-update, or delete `production-benchmark-v5`.
- Never move, recreate, force-update, or delete `production-benchmark-v6`.
- Never move, recreate, force-update, or delete `production-benchmark-v7`.
- Never move, recreate, force-update, or delete `production-benchmark-v8`.
- Never move, recreate, force-update, or delete `production-benchmark-v9`.
- Preserve historical benchmark tags, including `production-benchmark-v2.0.636` and `production-benchmark-v2.0.647`; they remain immutable recovery references but no longer represent the latest user-approved complete state.
- Experimental branches may diverge from it without changing its meaning.
- Before promoting experimental work, compare behavior and scope against this baseline and preserve unrelated accepted behavior.
- If the user rejects an experiment or asks to return to the approved version, use this tag as the recovery reference; do not guess from branch names or recent commits.
- When a newer complete version is explicitly approved, create a new immutable tag and update this file in the same task. Preserve the historical tag.

## Current status

`production-benchmark-v9` is the preserved PWA approved complete source baseline. It records
the full repository state on `main`, retained assets, deterministic coverage,
native delivery evidence and the exact physical-test limits documented in its
benchmark record. Later experiments must preserve this tag and be compared
against it before promotion.
