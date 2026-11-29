# ASV-005 old-screen size check (review round 1)

Emulator `Medium_Phone_API_35` (1080x2400, 420 dpi), debug builds, 29 November 2026. Screenshots are halved to 540x1200.

- `before-*`: `origin/master` at `f562338`.
- `after-*`: this branch with the round-1 fixes (fixed dp sizes on the villager/gift list images, 48x32dp season icons).

| Screen | Before | After |
|---|---|---|
| Villagers grid | `before-1-villagers-grid.png` | `after-1-villagers-grid.png` |
| Villager page (Abigail: gift reactions) | `before-2-villager-page.png` | `after-2-villager-page.png` |
| Gifts grid | `before-3-gifts-grid.png` | `after-3-gifts-grid.png` |
| Gift page (Duck Egg: villager reactions) | `before-4-gift-page.png` | `after-4-gift-page.png` |
| Birthdays (season header at the top, partly under the action bar in both builds) | `before-5-birthdays.png` | `after-5-birthdays.png` |

Sprites render at the same size in both builds; the art itself is the iOS export after the change.
