# Stack to Six · App Store art direction

The carousel should show what the player can do in Stack to Six. Each portrait pairs a recognizable Native screen with one short English benefit and an existing Jimbo or Nala pose. The [Rumble Stars Football reference](https://apps.apple.com/hr/app/rumble-stars-football/id1348299880) shows how a gameplay scene, a mascot across the transition, and a short benefit can share a portrait. Our paper, sculpted wood, character shapes, type, color and world silhouettes carry the identity.

## What to preserve from the game

| Family | Distinctive look | What to show |
| --- | --- | --- |
| Home and onboarding | Cream paper and soft clouds. Stacked biscuit-like logo with Nala’s ears. Small wooden nav objects and a large orange tactile primary button. | For a title or entry image, use the actual hero and logo. For a merge slide, lead with the board and use Home art only as supporting character imagery. |
| Board, HUD and results | Five-column pale board in the cited iPhone captures. Rounded square dice, authored pips, shallow well shadows and restrained HUD. Coins, stars and expressive authored effects mark payoffs. | Show an actual merge to six, an identifiable Special Die in use, or a genuine score moment. Preserve enough surrounding grid to explain the action. |
| Journey | Floating miniatures with soft rounded undersides. Forest pairs a spring-green canopy with oak and camp props. Beach pairs warm sand with turquoise water. Area 55 pairs sandstone with a small teal-glowing saucer. | Preserve world silhouettes and recognizable props. The hub shows breadth, the world map shows stages, and a stage detail can show the reward and Play control. |
| Backpack, Arcade Box and cards | Cream collection tiles, warm count accents and clear locked states. Cards have physical rims, authored backs and rounded corners. Legendary artwork uses foil and gold. | Use the collection UI for Special Dice and the world or reward UI for cards. A hero card can sit in a clearly separate editorial layer. Keep each reward type associated with its real source. |
| Arcade and scores | Same paper and wood family with distinctive Jimbo and Nala scenes per mode. Real modes are Endurance, One Lucky Drop and Slow Burn. | The selector proves the mode choices. An actual board or score modal proves the high-score challenge. Source any numeric result from a capture and record whether it was a fixture. |
| Settings and Creator Story | Warm paper, wooden affordances, Baloo 2 typography and intimate creator imagery. | Use these for brand and character research. A store slide about the people behind the game needs its own story brief. |

Native has a shared navigation row geometry and warm text tokens. See [JimiV9Artwork.swift](../native/jimi-2026/JimiV9Artwork.swift), [JimiV9HomeView.swift](../native/jimi-2026/JimiV9HomeView.swift), and [JimiV9HubView.swift](../native/jimi-2026/JimiV9HubView.swift). Shared brown is `#CF9373` and accent orange is `#E77449`. Native descriptive copy uses Baloo 2 Medium, 18pt with 23.4pt leading. The Home primary CTA has a thick, softly bevelled orange body, cream lettering, broad corner radii and a darker lower edge. White secondary actions and warm shadow in results create a quieter layer. Retain the native shapes, labels and hierarchy in captures. The promotional caption is type on artwork and should read as a headline.

## Character and asset source of truth

Open the [approved Journey render master](style-masters/journey-approved-20261028.png) and read the [identity corrections](APPROVED_RENDER_MASTER.md) before choosing or generating any pose. Use the [Endurance body reference](style-masters/jimbo-body-endurance-20261029.png) for proportions and the original [Journey artwork](../assets/journey%403x.png) for Jimbo’s face. The render guide identifies the unchanged Studio copy as `journey-face-source-20261029.png`. Jimbo has a softly oval skull, restrained cheeks, his established glasses, short hair and beard, a natural jaw and rounded teeth. His slim adult silhouette has long arms and legs, a narrow torso and tapering wrists and ankles. Keep the approved skull and face proportions when changing expression. Nala has warm brown-and-cream markings, an expressive eye line, a broad dark warm-brown nose, ears with the approved upright or occasional folded pose, and a softly rounded muzzle that projects forward into a continuous playful smile.

The artwork is smooth, warm, volumetric stylized 3D with creamy highlights and gentle shadows. Character edges come from light and form. Preserve the difference between skin, short hair and fur, paper, pale wood, sand, metal and water. Keep texture quiet on skin and paper. Give each world its own accent while retaining this shared rendering.

| Source family | Reuse |
| --- | --- |
| `assets/tutorial/{clear board,special dice,ekipa backpack,hi five}@3x.png` | Existing alpha duo poses for merge, Specials, collection and Arcade. Inspect the individual file crop and left/right character order. |
| `assets/journey@3x.png` | Exact Journey hero with Jimbo and Nala in motion. Preserve the floating island and visual grouping. |
| `assets/logo-stacktosix@3x.png`, `assets/paper-bg@3x.png`, `assets/fonts/Baloo2-*.ttf` | Authored mark, game paper and display typography. |
| `assets/arcade/`, `assets/journey assets/`, `assets/shop/`, `assets/colelctibles/` | Mode poses, world props, Special Dice, and reward art. Preserve original historical spellings in paths. |
| [Visual reference index](REFERENCE_INDEX.md) and [manifest](reference-manifest.json) | Browse original visual families by role. Open the relevant art at working resolution before reuse. |

For a new pose where existing alpha art does not fit the brief, use the approved master and the original face/body and relevant prop references together. Compare the result close up against both characters before using it. Use the original game asset when a new pose features a specific in-game prop. For the interim card, use `assets/colelctibles/interim@2x.png` and preserve its question mark, engraved dice and original border. For the five concepts here, use existing cutouts so character likeness is exact to the source assets.

## Portrait composition

- Give the UI most of the portrait. For the pale wood and cloud direction, keep the low footer to approximately the bottom fifth. Prefer edge-to-edge for a board. Fit high-information menus in a lightly framed paper window where appropriate. Scale each capture uniformly and leave material UI details legible. Keep board rows, score, cards and mode choices free of artwork overlap when they support the message.
- Let one readable character silhouette cross the seam or enter from a lower corner. Vary the side and let selected poses lean into the crest. Crop at the portrait edge with faces, key props and the headline clear. Use the gaze or gesture to lead toward the benefit. For a playful carousel, create a slide-specific reaction or visual gag using the approved identities. Keep the gesture, prop and expressions tied to the action in the screenshot.
- Build the lower band from pale wood, biscuit beige and cream game paper. Use the original Journey clouds around the seam. Shape the top edge as a low rounded hill rising at the center, with a warm shallow bevel and enough contrast for a brown headline. Keep labels and decorative dividers out of the way when the headline already carries the message.
- Use Baloo 2 ExtraBold for the headline and SemiBold for an optional clarifying line. Keep the headline to one idea and one or two lines, with copy short enough to read at App Store browse size. Use a mode label only where it gives the image useful context.
- Vary the screen, pose, crop, band and subject across the carousel. Start with the game’s verb and then move from action to progression, collecting and replay.

## Selected Special Dice direction

Use the revised Special Dice concept as the reference for this carousel. Keep the matte Arcade orange wave low, around 16% of the portrait on average, with cream Baloo 2 type and enough room for the gameplay. Place the original character artwork so hands and paws overlap the left seam. Use a scene-specific game object near the right edge. Add a soft warm highlight on the promotional layers and preserve the Native gameplay capture.

## Five concept beats

1. **Make a Six** — An actual board as dice come together. “Match numbers that add to six.”
2. **Change Up the Board** — Area 55 Spaceship pulling dice on a real board. “Put Special Dice to work.”
3. **Explore Three Worlds** — The Journey hub showing Forest, Beach and Area 55 on one screen.
4. **Hunt for Legendaries** — A real Backpack view plus the original Peekaboo card displayed as a promotional foreground asset. The Backpack shows Special Dice. Legendary cards come from Journey progression.
5. **Beat Your High Score** — Real Arcade mode selector with the high-five duo. “Three modes. How far can you go?” For a release variant, capture a real score moment or present it in a separate slide.

## Review and handoff

Inspect the running standalone Native app and the relevant art families. Record which screens were visited live, which were inspected through screenshots and which were traced in source. Capture honest states in the retained Native Simulator without resetting the save. For concept work, historical captures can demonstrate gameplay that would otherwise require replay. List each source path, provenance, source build or capture date when known, and editorial crop or overlay. Keep composite promotional layers distinct from native screens.

Present five individual opaque RGB portrait PNGs and a side-by-side preview for selection. This set uses 1320 × 2868. Check the preview and each PNG at full resolution for crop, readable English, clean alpha edges and proportion. Confirm current Apple requirements and recapture against the intended release when preparing submission. Keep previews in `game design/output/` under the development-only [packaging boundary](PACKAGING.md).

The December 29 review covered live Home, Journey hub, Forest stage map, Backpack and Arcade. Beach, Area 55, gameplay, results and Special Die moments were inspected from existing Native captures. The source and reference index supplied the Settings, Creator Story and supporting asset families. The older reference manifest has drift from the current asset tree, so the delivered concepts record and hash the exact artwork and captures used.
