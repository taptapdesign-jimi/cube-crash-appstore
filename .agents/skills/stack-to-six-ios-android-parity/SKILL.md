---
name: stack-to-six-ios-android-parity
description: Port or review Stack to Six Android gameplay and UI against the owned iOS release, including input, artwork states, motion, idle cues, lifecycle, audio and haptics.
---

# Stack to Six iOS to Android parity

Use the native iOS release and its current source owners as the reference.
Start with [the Android parity roadmap](../../../native/android/PARITY.md)
and the [current handoff](../../../docs/engineering/CURRENT_HANDOFF.md).
Identify the same route, mode, board, input action, and progression state
before comparing captures. Compare save-driven differences separately from
rendering differences.

## Compare the complete interaction

- **Resting and pressed states.** Compare safe-area positions, artwork and
  variants, text baselines, holder sizes, tint, shadow, hit area, ink order,
  touch-down recoil, release, cancellation, and repeat taps.
- **Before, during, and after entry.** Trace the iOS owner from admission to
  first visible paint, overshoot, contact, and rest. Record each track's
  onset, duration, easing, pivot, amplitude, and ancestor. Include the
  independent background fade, screen or board recoil, icon artwork swaps,
  clouds, and input unlock. Check whether each track is absent by design on
  other routes instead of copying an effect everywhere.
- **Settled idle.** Check the screen long enough for delayed prompts and
  secondary motion. Trace the eligibility predicate, delays, retry and
  repeat rules, and what stops the effect on touch, modal open, background,
  or exit. For gameplay, distinguish an idle nudge from an actual terminal
  prompt. Do not invent a gameplay rule to approximate a visual state.
- **Exit and return.** Compare X, backdrop, swipe, system Back, and action
  buttons where applicable. Trace each fade and transform from the last
  painted pose, plus save, focus, interruption, reduced motion, reopened
  input, returned selection, and whether a contact has a return shake.
- **Assets and feedback.** Verify real iOS state-specific art and the
  attached sound or haptic events. Reuse shared state and existing clocks.
  Follow the project sound-design skill if altering audio.

## Evidence

Trace the producing iOS source and the actual Android consumer. For
animation changes, compare a recording or sampled frames at contact, peak,
and settle instead of accepting a matching resting screenshot. Review the
phone and relevant tablet dimensions and exercise normal and reduced
motion. For missing details, record the owner, expected behavior, observed
behavior, and evidence in the roadmap or handoff. Mark unsupported routes
and unverified visual or physical checks explicitly.

Use [Stack to Six QA](../stack-to-six-qa/SKILL.md) for gates and device
validation. When the user requests independent agents, divide source
comparison and Android verification between them and reconcile the
findings before declaring parity.
