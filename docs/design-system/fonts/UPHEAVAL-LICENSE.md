# Upheaval TT (BRK): provenance and licence

`app/src/main/res/font/upheaval.ttf` is a byte-for-byte copy of the iOS app's
`StardewValleyGuide/StardewValleyGuide/Fonts/upheavtt.ttf` at commit `034ccf35`
(sha256 `60ddb78d3a285da2bb7cab2edb27bcf49a5b78180f5e36666fbf7b378dbce29c`), copied by ASV-003.

## What the font says about itself

The font's own name table (read from the file, 2026-11-29):

| Name ID | Value |
|---|---|
| 0, copyright | `ÆNIGMA FONTS   [e-mail]  kentpw@norwich.net` |
| 1, family | `Upheaval TT (BRK)` |
| 4, full name | `Upheaval TT -BRK-` |
| 5, version | `Version 2.09` |
| 6, PostScript name | `UpheavalTT-BRK-` |

It is one of Brian Kent's Ænigma fonts, which Ænigma distributed as freeware.

## Licence file

The iOS repository at `034ccf35` ships **no licence or readme file for this font**: its `Fonts/`
folder holds only the three font files, and no path in its tree contains `licen` or `upheav`
other than the `.ttf` itself (`git ls-tree -r --name-only 034ccf35 | grep -iE 'Fonts/|licen|upheav'`).
So there was no licence file to copy. The Android app uses the font on the same terms the
iOS app does (the stance decision D6 takes for the iOS art). The font's own copyright record is
quoted above; recovering Ænigma's original readme is a follow-up for the owner, recorded in
ASV-003's close-out.
