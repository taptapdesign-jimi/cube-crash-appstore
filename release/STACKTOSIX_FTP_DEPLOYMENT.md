# Stack to Six static-page FTP deployment

Upload the privacy package as directory contents, preserving its existing `images/` directory:

| Local package | Public directory | Required final URL |
| --- | --- | --- |
| `release/stacktosix-privacy-policy/index.html` | `/stacktosix-privacy-policy/index.html` | `https://taptapdesign.com/stacktosix-privacy-policy/` |
| `release/stacktosix-privacy-policy/support.html` | `/stacktosix-privacy-policy/support.html` | `https://taptapdesign.com/stacktosix-privacy-policy/support.html` |

Upload both HTML files, `style.css`, and `motion.js` beside the existing `images/` directory.
Upload the files under `images/` and both files under `fonts/`, preserving
those relative paths. Publish the stylesheet, motion script, images and font before replacing
the HTML files. Both pages use the same local artwork, stylesheet and font.

After upload, verify the two public pages and their assets:

- `https://taptapdesign.com/stacktosix-privacy-policy/`
- `https://taptapdesign.com/stacktosix-privacy-policy/support.html`
- `https://taptapdesign.com/stacktosix-privacy-policy/style.css`
- `https://taptapdesign.com/stacktosix-privacy-policy/motion.js`
- `https://taptapdesign.com/stacktosix-privacy-policy/images/stack-to-six-logo.png`
- `https://taptapdesign.com/stacktosix-privacy-policy/images/jimbo-and-nala.webp`
- `https://taptapdesign.com/stacktosix-privacy-policy/images/jimbo-armchair.webp`
- `https://taptapdesign.com/stacktosix-privacy-policy/images/app-paper.webp`
- `https://taptapdesign.com/stacktosix-privacy-policy/images/home-cloud.webp`
- `https://taptapdesign.com/stacktosix-privacy-policy/images/cta-orange.webp`
- `https://taptapdesign.com/stacktosix-privacy-policy/images/cta-cream.webp`
- `https://taptapdesign.com/stacktosix-privacy-policy/fonts/baloo-2-latin.woff2`

The local motion script uses pointer coordinates only to animate the current page.
The public pages contain no analytics, tracking, form submission, or cookie-setting code.
Do not upload `.DS_Store` files. A host-level HTTP-to-HTTPS redirect remains recommended.
