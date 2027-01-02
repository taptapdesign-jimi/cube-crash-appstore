# Stack to Six Android audio parity

Compare against the Native iOS action and its playback owner. A packaged clip
is asset evidence. A start receipt confirms admission to the playback transport.
Recorded device output and a matched iOS interaction are needed to judge the mix.
The TSV exporter in `native/android/scripts/export-audio-parity-inventory.py`
lists the original clips, cue IDs, authored gains, rates, delays, stop times and
fade lengths from the review APK. Literal source citations are starting points
for tracing dynamic groups and conditional dispatch.

| Interaction | iOS source owner | Android source owner | Audit work |
| --- | --- | --- | --- |
| Intro, logo and characters | `NativeStudioIntroView`, `NativeGameplayAudioOwner` | `MainActivity`, `AndroidGameAudio.studioIntro` | Compare contact layers and interruption for each character and logo phase. |
| Home slider taps and swipes | `JimiV9HomeView`, `JimiHomeHubController` | `ReleaseHomeView`, `AndroidGameAudio` | Compare tab, accepted swipe, hero voice, CTA, entry, exit and canceled touches. |
| Settings and Developer | `JimiNativeSettingsView`, `NativeGameplayAudioOwner` | `ReleaseSettingsView`, `MainActivity` | Separate Sounds from Music and check contact, preview, switch, close and background recovery. |
| Journey Hub, Worlds and stage card | `JimiV9HubView`, `JimiNativeWorldView`, `NativeJourneyAmbientOwner` | `JourneyHubView`, `ReleaseWorldView`, `AndroidJourneyAmbience` | Check all world contacts and speech, stage open, reverse, flip, Play/Continue, bed fade and Area 55 ship visibility. |
| Arcade modes | `NativeArcadeHubView`, `NativeGameplayAudioOwner` | `JourneyHubView`, `ArcadeModeCard` | Check each mode’s enter, CTA, X, backdrop, drag and Back, with normal and reduced motion. |
| Board HUD X, trophy, combo and Backpack/Box | `NativeBoardScene.handleHUDContact`, `NativeGameplayAudioOwner` | `ForestStageView`, `JourneyHistoryView` | X uses Back/Close at gain .30. Counters and bag use Poping .30 and Wood Click .42. Check both layers, separate sheet cue, accepted dismissals and tutorial lock. |
| Backpack, Box and die details | `NativeBackpackView`, `NativeArcadeBoxView`, `NativeRecordedSceneSpeech` | `ReleaseCollectionView`, `ForestStageView` | Check header and HUD origins, selection, detail voice replay, each close and recorded speech setting. |
| Tutorial | `NativeTutorialOverlay`, `NativeGameplayAudioOwner` | `ForestStageView`, tutorial speech runtime | Check every lesson, delivery, detail visit, recap, hand coach, guide retry and dismissal. |
| Ordinary pickup, return, stack, merge six, combo | `NativeGameplayAudioOwner`, `NativeBoardScene` | `OrdinaryBoardSound`, `ForestStageView` | Compare accepted and rejected drags, contact layers, combo advancement and resets, refill and final merge. |
| Meter, carrier, spawn, coins and bonus impacts | `NativeMeterSelectedAudioCatalog`, `NativeGameplayAudioOwner` | `ForestStageView`, `AndroidGameAudio` | Compare each charge, carrier, drop and coin receipt, including result handoff and concurrent effects. |
| Wee Bee merge six | `NativeGameplayAudioOwner.onGameplayEvent`, `NativeBeeFinalePresentation` | `AndroidWildAudio.merge`, `BoardWildFinale.sampleAudio`, `ForestStageView` | Poof and four ordinary layers with start .45, BEE .42 and brushing .48 at contact. Happy bee .12 at 1.6 s into the finale. Check both motion settings and route cancellation. |
| Star, TNT, Magnet, Juice, Balloon, Fishy, Mushroom, Honey, Flower, Cubero and Kite | `NativeGameplayAudioOwner.specialMoment` and respective UIKit finales | `AndroidWildAudio`, `BoardWildFinale` | Run an accepted merge six for every variant. Verify grab, release, staged animation moments, landing and final-board variants. |
| Area 55 and Beach Specials | `NativeGameplayAudioOwner.specialMoment`, `NativeLaserGunImpactPresentation`, `NativeBloobAudio`, `NativeBloobBallAudio`, Coconut/Bottle/Kanta owners | `AndroidWildAudio`, `BoardWildFinale`, `BoardLaserRelay` | Verify Spaceship, Laser, Robo, Kanta, Bloob, Bloob Ball, Barrel, Bottle, Coconut and Beach Ball. Check repeated impacts, distinct choices, loops and stop points. |
| Board transition, world and results ambience | `NativeJourneyAmbientOwner`, themed transition owners | `AndroidJourneyAmbience`, `ForestStageView` | Compare Forest, Beach, Area 55 and Arcade; check transitions, captions, ambient fades and result handoff. |
| Win, loss, Arcade round and rewards | `NativeResultOwner`, `NativeGameplayAudioOwner.resultMoment` | `JourneyResultView`, `ForestStageView` | Check applause, sax, count, bonus, star, CTA, round, card tap, flip, crumble, voice, collect and return. |
| Focus, Sounds and Music | `NativeAVGameplayAudioTransport`, `NativeSoundtrackRouteOwner`, `NativeJourneyAmbientOwner` | `AndroidGameAudio`, `AndroidGameMusic`, `AndroidJourneyAmbience` | Check independent preferences, background/focus, no replay of stale contacts, loop seams and transitions on the physical phone. |

## Review evidence and limits

The audio inventory contains 653 layer or asset rows, including 259 authored
cue groups and 45 recorded speech pools. The APK audit found 418 original
packaged clips and four PCM soundtrack segments matching the project masters.
A cue can have more than one gameplay or UI trigger. The inventory includes
literal source locations where available, including entries without a verified
runtime receipt.

The isolated Android review confirmed both contact layers for each Journey HUD
counter and Backpack, plus the accepted X and its exit-sheet layers. The Arcade
fixture confirmed the same HUD contacts with Box. The review also confirmed
mode-card X, Android Back, backdrop and vertical drag dismissals and the
separate sheet-exit layers for the tested gameplay sheets. Output recordings
and event-marked playback traces are stored with the build. The native iOS
simulator was recorded at process level on the corresponding Endurance close.


The modal Close follow-up routes the Journey stage card click through the
Activity so the original cue survives immediate card retirement. Both
full-screen collection closes use the authored Back click and exit whoosh.
The review captured exactly one Back click for the stage card with animations
on and off, stage history, Arcade mode, Box, dice details, Story and Privacy.
An overlapping emulator review interrupted final in-game Exit, Developer
Close and Sounds OFF receipts.

The trophy contact retains Poping and Wood Click at the original 0.30 and
0.42 gains. The board and stage-card histories now consume the prepared
menu flip at visible entrance. The attached Android probe traced all three
cue starts at 0 ms scheduling lateness and one High Score voice afterwards.

The cold-decoder Wee Bee repro dropped BEE and brushing in Reduce Motion and
could delay or discard its ordinary merge-six layers under load. Keep the
Bee contact package source-selected. The final normal and reduced-motion
Arcade fixture at score 136 produced all ten authored clip starts, verified
at their individual gains and rates. In the logs, happy bee followed the
start clip by 1.671 seconds in normal motion and 1.604 seconds in reduced
motion. Monitor other Specials for the same decode-pressure failure during
their representative merges.

The Android Stage-card and board HUD history sheets now admit one of the
three original recordings for their displayed stat. Clean and Fail results
select the recording for the visible headline, and Fail adds the native Nala
cue. A Beach 01 reward fixture confirmed the opening crumble and puff, the
two layers on the accepted reveal and the max poof when the unlocked artwork
appears. The original captured title variants are staged from the iOS
title-voice maps without altering the source audio. The trophy arrival cue
remains independent from the original TNT coin-batch launch cue.

The remaining detailed audit includes Coconut loops and wall contacts, reward speech queue and companion vocal, Kanta
per-pickup exits, Robo/Bloob Ball phases, tutorial and result speech variants,
all transition timings, and soundtrack/ambience focus and Settings behavior.
Those require separately seeded plays and matched iOS recordings. Phone
speaker loudness, masking and touch-to-audio latency remain open. The
captured iOS route and Android receipts establish neither exact physical
speaker gain nor exhaustive playback coverage.

Evidence directory:
`/Volumes/Stack To Six Android Tooling/build/android-parity-round/audio-parity-audit`.

## Playback lifetime after UI exit

| Cue | Native iOS policy | Android owner |
| --- | --- | --- |
| Backpack and Box detail, collection opening, stage and history narration, Home and Settings narration | Finish on the navigation owner. A new accepted human line may replace it. | Activity navigation speech. Closing the originating paper only retires paper cues. |
| Tutorial narration | Finish the current sentence, then admit the next distinct queued lesson. Optional character speech yields. | One finite navigation voice with a bounded lesson queue. |
| Intro and Arcade mode-paper illustration speech | Stop on explicit preview retirement or replacement. | Initiating view. |
| Arcade Round Won voice and selected island or thumb vocal | Beat-specific finite playback can cross the visual handoff. | Separate bounded round and character tokens. Replacement retires the corresponding token. |
| Arcade victory sax and applause | Continue through accepted round advance. Stop on Arcade exit, restart or a replacement win. | One finite Activity package. The round handoff retains it. |
| Reward reveal and interim/unlock narration | Reveal and the admitted line continue after collect. A quick unlock queues behind interim speech. | Separate finite reveal and reward speech scopes, with one queued unlock line. |
| Regular result heading, counter and music-bed cues, stage-card rotor, board and Special effects | Follow the result or board lifetime. | Initiating mounted view or board receipt. |
| Sounds OFF, audio focus loss, Activity background and disposal | Clear active players and queued work. | Activity hard stop. Foreground return admits only new contacts. |
