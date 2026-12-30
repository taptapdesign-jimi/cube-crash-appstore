# Stack to Six App Store publishing handoff

Saved 30 December 2026. This is the asset and submission workflow for the standalone Native app. Current build, signing and test status live in the [engineering handoff](../docs/engineering/CURRENT_HANDOFF.md).

## Selected listing assets

| Asset | Source | Use at submission |
| --- | --- | --- |
| App icon | [Native app icon](app-icon/AppIcon-512%402x.png) | Verify the icon in the signed release archive and the processed build. |
| Header composition | [Figma banner apple, node 4468:5](https://www.figma.com/design/kXRVChfRf9yl1gIRxBe5yB/3d-character-Jimi-design?node-id=4468-5) and [selected PNG](banner/Stack%20To%20Six%20banner%20-%20Figma%204468-5.png) | The exact 2172 × 724 export is the approved source for the local presentation. Prepare a dedicated Apple-format derivative if we include the optional header placement. |
| iPhone screenshots | [iPhone · Recommended App Store Order](https://www.figma.com/design/kXRVChfRf9yl1gIRxBe5yB/3d-character-Jimi-design?node-id=4467-8320) | Nine editable portrait frames at 1320 × 2868. Refresh or verify the underlying captures against the intended release build before final export. |
| iPad screenshots | [iPad A16 · Recommended App Store Order](https://www.figma.com/design/kXRVChfRf9yl1gIRxBe5yB/3d-character-Jimi-design?node-id=4467-8565) and [A16 exports and provenance](../game%20design/output/2026-12-29-app-store-ipad-a16-recommended/) | The 1640 × 2360 A16 set is the layout reference for the smaller iPad. Adapt the same sequence and composition to actual release captures from the 13-inch iPad layout for the required tablet slot. |
| Presentation | [Packaged local preview](preview/index.html) and [saved Desktop preview](store-preview/index.html) | Use for visual comparison. The Desktop gallery shows the exact nine-slide iPhone order. Ratings, reviews, app size and other sample listing details come from the mockup. |
| Asset identity | [Manifest](manifest.json) | Match the Figma node, dimensions and SHA-256 when exchanging files. |

### Screenshot order

1. Journey Begins
2. Beam Up!
3. Fresh Juice. Fresh Dice.
4. 3 Islands
5. Collect Cards
6. Three Stars. One Legend.
7. Play Again
8. Wee Bee Buzzes In
9. Beat Your Best Score

Use the linked Figma sections for exact text and line breaks. Preserve each slide’s character artwork, footer color and sequence. Pair the copy with authentic Native UI and gameplay from the intended release. In **Beam Up!**, capture the full blue pull with round recessed pips on the actual Wood dice and a readable spread of rising dice and debris. The A16 frame uses a verified staged Native capture. Keep it as a reference for the release recapture.

## Prepare the upload assets

- **iPhone.** The nine [Dynamic Island Medium export frames](https://www.figma.com/design/kXRVChfRf9yl1gIRxBe5yB/3d-character-Jimi-design?node-id=4474-2) are editable and set to export 1206 × 2622 PNGs. The approved 1320 × 2868 source row remains available for the large slot.
- **iPad.** The nine [13-inch export frames](https://www.figma.com/design/kXRVChfRf9yl1gIRxBe5yB/3d-character-Jimi-design?node-id=4474-99) are editable and set to export 2064 × 2752 PNGs. All nine use fresh full-screen 13-inch Native captures without rebuilt navigation. Beam Up, Fresh Juice and Wee Bee use the current 13-inch gameplay HUD. Play Again shows the Native Stage replay card. The 1640 × 2360 A16 set remains available for the 11-inch group. [Apple screenshot specifications](https://developer.apple.com/help/app-store-connect/reference/app-information/screenshot-specifications/)
- Both new sets have [opaque RGB PNGs and capture provenance](../game%20design/output/2026-12-30-app-store-export/). Confirm release-build capture and Media Manager slot acceptance before submission.
- **Optional product-page header.** Prepare an opaque 3840 × 1646 PNG with the focal content inside Apple’s 1646 × 661 safe area. Recompose the selected panorama so Jimbo, Nala and the card fit the template while the forest and trail extend around them. Preserve the final in-game Wee Bee look, clean front-face dice pips, and today’s approved warm, clean [render master](../game%20design/APPROVED_RENDER_MASTER.md). Use App Store Connect’s placement preview before assignment. [Apple creative assets specifications](https://developer.apple.com/help/app-store-connect/reference/app-information/creative-assets-specifications)
- **iPhone App Preview video.** Use the [approved promo master](app-preview/Stack%20to%20Six%20-%20App%20Store%20Promo%20-%20iPhone%20-%20FINAL.mp4) and its [delivery notes](APP_PREVIEW_VIDEO.md). Select the poster frame during upload. Uploaded App Previews appear before screenshots, so review how the gallery opens with the video in place. [Apple App Preview specifications](https://developer.apple.com/help/app-store-connect/reference/app-information/app-preview-specifications/)
- **iPad App Preview video.** Use the [approved iPad promo master](app-preview/Stack%20to%20Six%20-%20App%20Store%20Promo%20-%20iPad%20-%20FINAL.mp4).

## App Store build requirement

Archive the standalone Native app with the Release configuration. In the
signed App Store build, verify on iPhone and iPad that Settings shows no DEV
gear and that the developer panel is unavailable. The compile-time Release
gate already controls both. Use that signed build for any final Settings
screenshots or recordings.

## When we publish

1. Confirm the active standalone project `native/standalone/Stack to Six.xcodeproj`, scheme `Stack to Six`, and bundle ID `com.taptapdesign.stacktosix.native`. Check the actual version, next build number, signing, distribution record and upload history in App Store Connect. Use the [Native readiness audit](../docs/engineering/APP_STORE_NATIVE_READINESS_2026_11_16.md) for historical findings and the [current handoff](../docs/engineering/CURRENT_HANDOFF.md) for current evidence.
2. Run the required repo QA and confirm the signed release candidate on iPhone and iPad. Record tested build and device, fresh install and existing-save behavior, and any physical acceptance still open. Capture and export listing assets against that release candidate.
3. Review the real App Store Connect metadata, privacy answers, age rating, support and privacy URLs, export compliance, availability, pricing, and review notes against the signed build and current product decisions.
4. Attach the processed Native build to the correct app version. Upload the final iPhone and iPad sets in Media Manager. If using the optional header, upload it under **Product Page Information → Header and Search Results → Header**, then preview the placement. Review device crops, metadata and media order in the live App Store Connect preview. [Apple asset management guide](https://developer.apple.com/help/app-store-connect/manage-app-information/manage-your-app-store-assets)
5. Confirm the release option, then submit that version for App Review when authorized. After approval and release, open the real listing on iPhone and iPad and verify the icon, media order and any assigned header.

**Current state.** Selected local presentation assets and Figma order are saved. The editable iPhone and 13-inch iPad export sets are prepared. Release-build capture sign-off, the optional Apple-format header derivative, and App Store Connect and physical-device checks remain release work.
