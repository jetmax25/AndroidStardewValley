# ASV-303: Build the Monsters root and the Kill goals list

| Status | Layer | Depends on |
|--------|-------|------------|
| todo | ui | ASV-300, ASV-302 |

**Parity row:** `docs/parity/MATRIX.md` → Monsters + eradication
**iOS reference (at `034ccf35`):** `Packages/MonstersFeature/Sources/MonstersFeature/MonstersFeature.swift:68-76, 112-131` (root "Monsters": rows **Kill goals**, **Monster list**), 168-173 (reload); `MonstersViews.swift:19-38` (root), 103-120 (goal row: box "Reward claimed", name, members, bar, status), 130-155 (row is one accessibility stop; ±1 adjustable; "Mark done"/"Mark not done"), 156-168 ("Set kills" alert: "Kills" field prefilled, **Set** / **Cancel**), 180-202 (chips −10, −1, +1, +10, **Set kills**; reward chip); tests `MonstersScreenTests.swift` (root rows push, rendered goals act, one-stop row, controls are buttons).

## Scope

- `ui/monsters/MonstersRootScreen.kt`: bar "Monsters" + farm line, two rows pushing `monsters/goals` and `monsters/list`.
- `ui/monsters/KillGoalsScreen.kt`: `StardewListScreen` with the saved sort menu and search; a goal card per row: "Reward claimed" box, name, "Monsters: …", progress bar, status text, a chip row (−10, −1, +1, +10, Set kills) and the reward chip (opens `deps.openItem`) or reward text; the Set kills dialog (number field prefilled with the kills, **Set**, **Cancel**). Every action stays on the screen (no `rememberToggleThenGoBack`); writes through `launchEdit` (A13); search text `rememberSaveable`; loads keyed on farm id.
- `ui/monsters/MonstersRoutes.kt` (ASV-300's): `monsters` and `monsters/goals` render these; the group's `MonstersSourceHolder` ViewModel lives in a nested graph entry and is remembered once per screen (`rememberMonstersSource`, as `rememberQuestsSource`, A14). Accessibility: the row is one semantic node with custom actions "Mark done"/"Mark not done" and the chips' actions.

## Out of scope

- Monster list and page (ASV-304, same route file, after this). A shared chip-row component in `ui/design` (feature-local here, README decisions).

## Acceptance criteria

- [ ] `KillGoalsScreenTest` (`RoomTestDb`, waits on the screen): root rows push `monsters/goals` / `monsters/list` (`currentRoute()`); +10 twice then Set kills `1000` on Slimes shows "1000 / 1000 · Reward ready at the Guild"; ticking "Reward claimed" then Hide completed hides the row; Back from `monsters/list` keeps the goals' search text; a double tap on +1 under load stores exactly 2 (A14 source lock).
- [ ] Goldens `monsters_root_light`, `monsters_goals_{light,dark}`, `monsters_set_kills_light`; render the same on Mac and Linux CI (no smoothed sprite scaling).
- [ ] Validate command green.

## Decisions taken by agents

| Decision | Why |
|---|---|
| | |

## Close-out

(Implementer fills.) Files: `…/ui/monsters/{MonstersRootScreen,KillGoalsScreen}.kt` (new), `…/ui/monsters/MonstersRoutes.kt`; tests `test/…/ui/monsters/{KillGoalsScreenTest,MonstersScreenshotTest}.kt`, goldens. About 450 lines.
