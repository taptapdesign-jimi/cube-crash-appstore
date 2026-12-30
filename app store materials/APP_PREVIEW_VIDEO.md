# Stack to Six · App Preview video

## Approved iPhone master

Use [Stack to Six - App Store Promo - iPhone - FINAL.mp4](app-preview/Stack%20to%20Six%20-%20App%20Store%20Promo%20-%20iPhone%20-%20FINAL.mp4) for the iPhone App Preview. The user approved revision 37 and the packaged master is a byte-for-byte copy. The separate [final stereo mix](app-preview/Stack%20to%20Six%20-%20App%20Store%20Promo%20-%20iPhone%20-%20FINAL%20Mix.m4a) contains the same AAC audio. See [SHA-256 checksums](app-preview/SHA256SUMS).

The master is 26 seconds, 886 × 1920 at 30 fps, with 48 kHz stereo AAC. Measured audio is −17.3 LUFS and −2.0 dBTP. The video bitrate is below Apple's 10–12 Mbps target. Confirm ingest in App Store Connect and select the poster frame at upload time. This package was saved locally and has not been uploaded.

## Approved iPad master

Use [Stack to Six - App Store Promo - iPad - FINAL.mp4](app-preview/Stack%20to%20Six%20-%20App%20Store%20Promo%20-%20iPad%20-%20FINAL.mp4) for the iPad App Preview. The master is a byte-for-byte copy of the approved revision 7, with the original Journey idle footage at the end. It runs 27.03 seconds at 1200 × 1600 and 30 fps with 48 kHz stereo AAC.

## Earlier storyboard

Capture session planned for Thursday, 31 December 2026. Working cut target **29.5 seconds**. The first shot shows a real move so the viewer understands what they can do before seeing the special effects.

## Primary edit

| Time | Show | English overlay |
| --- | --- | --- |
| 0:00–0:03.5 | Start on an already playable Forest board. Visibly drag a Wood **2** across several cells onto a non-adjacent **2**. Hold just long enough to read the resulting **4**. | **DRAG TO STACK** |
| 0:03.5–0:07.5 | Continue the same board. Take the new **4** to a different **2** and show the merge to six. Frame the board so one plausible alternative is visible before the move. The two consecutive moves make the strategy claim concrete. | **CREATE YOUR OWN STRATEGY** |
| 0:07.5–0:11.5 | Cut to Area 55. Show the real Spaceship activation from the trigger through the blue beam and the Wood dice lifting. Use a frame with enough separation to read the beam and targets. | **PUT SPECIAL DICE TO WORK** |
| 0:11.5–0:15.5 | Show a Beach Juice activation, then Forest Wee Bee. Keep one visible result per clip. Juice adds dice to the board. Wee Bee's payoff should be visible before the cut. | Continue the Special Dice overlay across the cuts. |
| 0:15.5–0:19.5 | Show the Journey hub with Forest, Beach, and Area 55, then open a world far enough to see the playable stages. | **EXPLORE THREE WORLDS** |
| 0:19.5–0:25.5 | Return to a near-clear board. Let the last legal pair merge to six and hold through the authentic **CLEARED!** moment. | **CLEAR THE BOARD** |
| 0:25.5–0:29.5 | End on the original Legendary reveal from a genuinely earned three-star result. Let the card settle enough to read it. | **UNLOCK LEGENDARY CARDS** |

**Copy rule.** A legal pair can span the board. The Native resolver checks whether both dice are playable and the values qualify, with no adjacency requirement. Use **DRAG ACROSS THE BOARD** if we want explicit distance in the overlay. If we use **MERGE ANYWHERE**, show an actual non-adjacent legal pair in the same shot so it never implies dropping onto an empty cell or merging every combination. [Native drop rules](../native/gameplay-core/Sources/StackToSixGameplay/NativeGameplayResolver.swift#L25)

**Optional second preview.** If the first cut is already readable at 29.5 seconds, give Arcade its own 15–20 second cut. Show the real mode selector, one strong scored run or combo, and the high-score result. The actual modes are Endurance, One Lucky Drop, and Slow Burn. Keep stage replay and the Backpack as pickup shots for a Journey-focused cut.

## Capture and edit

- Film each gameplay beat with a little room before the input and after the payoff. Capture from the intended standalone Native release and use an isolated gameplay profile if a staged board is needed.
- Log the device, build, world/stage, source file, and time range for each shot. Capture iPhone and 13-inch iPad separately so board layout, title positions, and safe areas fit each device.
- Use the existing [iPhone and iPad WOOMBUU recordings](../game%20design/output/2026-12-29-woombuu-wood-dice/) as timing and composition references for the Area 55 pickup. They come from an earlier mounted fixture. Recheck the beam, moving Wood dice and current footer layering in the release capture.
- Use the carousel’s Baloo 2 typography and warm cream/accent colors for short overlaid captions. Place captions away from the destination die, HUD, and winning reaction. Let a small touch indicator explain the cross-board drag if the movement is hard to follow. Read the cut once muted, at store browse size.
- Choose a poster frame with a clear dice move or a readable six payoff. Review the poster and the first screenshot together because previews display ahead of screenshots.

## Apple export limits checked 30 December 2026

| Setting | Delivery |
| --- | --- |
| Length | **15–30 seconds per preview** |
| Number | Up to **3 per supported device size and language** |
| File size | **500 MB maximum** |
| Encoding | H.264 in MP4 or MOV, progressive, **30 fps max**, Apple’s target video bitrate 10–12 Mbps |
| Face ID / Dynamic Island iPhone portrait | **886 × 1920** |
| 13-inch iPad portrait | **1200 × 1600** |

Apple’s App Review Guideline 2.3.4 calls for genuine screen capture of the app, with explanatory narration or overlays permitted. The separate decorative product-page header is a different asset from the gameplay preview. [Apple App Preview specifications](https://developer.apple.com/help/app-store-connect/reference/app-information/app-preview-specifications/) · [App Review Guidelines](https://developer.apple.com/app-store/review/guidelines/#accurate-metadata)
