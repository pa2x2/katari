# Pon

Katari's mascot: a tanuki with a leaf on its head, drawn in ink line with a tanuki-brown coat.

## Files

| Folder | Cut | Use at | Files |
|---|---|---|---|
| `full/` | Whole Pon | 120 dp and up: full-screen empty states and errors | `<pose>-<variant>.svg` |
| `bust/` | Head and shoulders, fading out below the chin | 48–96 dp: sheets and short panes | `<pose>-<variant>.svg` |
| `head/` | Head with a face | 48 dp and up, any small spot | `<face>.svg`, `<face>-grey.svg` |
| `icon/` | Simplified head: no mouth, plain eyes, wider outline | 29–48 dp (`pon-40`), 28 dp and under (`pon-24`) | `pon-40.svg`, `pon-24.svg` and `-grey` |

Variants: `light` and `dark` are for the background Pon sits on. `grey-light` and `grey-dark` are for the Monochrome
theme. On a dark background the symbols (?, z, motion lines) are light grey, the smoke is darker, and there is no ground
shadow.

## Poses

| Pose | Where | Full | Bust |
|---|---|---|---|
| `read` | Any empty screen without its own pose | ![](full/read-light.svg) | ![](bust/read-light.svg) |
| `empty` | Library empty: shows its blank book | ![](full/empty-light.svg) | ![](bust/empty-light.svg) |
| `asleep` | Nothing read or watched recently | ![](full/asleep-light.svg) | ![](bust/asleep-light.svg) |
| `search` | No results found | ![](full/search-light.svg) | ![](bust/search-light.svg) |
| `error` | A source that can't be reached: the disguise bursts in smoke, the leaf pops off | ![](full/error-light.svg) | ![](bust/error-light.svg) |
| `hello` | Greeting | ![](full/hello-light.svg) | ![](bust/hello-light.svg) |

## Faces

| | | | |
|---|---|---|---|
| ![](head/reading.svg) reading | ![](head/hello.svg) hello | ![](head/delighted.svg) delighted | ![](head/surprised.svg) surprised |
| ![](head/puzzled.svg) puzzled | ![](head/looking-hard.svg) looking-hard | ![](head/worried.svg) worried | ![](head/teary.svg) teary |
| ![](head/dizzy.svg) dizzy | ![](head/asleep.svg) asleep | ![](head/pleased-with-itself.svg) pleased-with-itself | ![](head/straining.svg) straining |

## Using the files

- Each file's mask and clip ids start with its own name, so several files can be inlined on one page.
- The outline is the ink colour `#141b2e` everywhere; on dark backgrounds it sits close to the background and the shapes
  carry the silhouette.

## Motion

Motion is gentle: Pon breathes, its tail sways and its leaf stirs. It only plays when the SVG is inlined, since the
animation targets the groups inside the file. Coordinates are in the file's own viewBox units
(`transform-box: view-box`).

| Group | Movement | Origin | Period |
|---|---|---|---|
| `.pon-all` | breathing: scale 1.012 × 1.025 at the peak | 100, 192 | 3.2 s |
| `.pon-tail` | sway to 5° and back | 130, 172 | 3.2 s |
| `.pon-leaf` | sway to −7° and back | 98, 33 | 2.6 s |

All three ease in and out and loop. With reduced motion turned on, Pon stays still.

## Colours

| | | |
|---|---|---|
| Fur `#a07c5c` | Legs, ears, tail tip `#3b2f2a` | Mask `#211a17` |
| Snout, belly `#f6efe2` | Leaf `#7cb562` | Book `#b8432c` |
