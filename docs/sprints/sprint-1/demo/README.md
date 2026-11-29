# Sprint 1 exit demo

**Result: PASS.** A DB v3 install upgraded through the sprint-start app (3 -> 4) and then the sprint-end app (4 -> 5) keeps every seeded checklist id: 331 seeded keys, 331 `tracker_progress` rows, 0 missing, 0 extra, `legacy_unmapped` empty. No defect found.

Run 29 November 2026 on the emulator `Medium_Phone_API_35` (1080x2400, API 35), under the PROCESS emulator lock (taken, then released; emulator stopped). Screenshots are halved to 540x1200.

## Builds

| APK | Source | Command |
|---|---|---|
| Old (debug) | tag `asv-sprint-1-start` (`f562338`), scratch worktree `git worktree add --detach <scratch>/s1start asv-sprint-1-start` (removed afterwards) | `ANDROID_HOME=$HOME/Library/Android/sdk JAVA_HOME=/Library/Java/JavaVirtualMachines/jdk-21.jdk/Contents/Home ./gradlew assembleDebug` |
| New (debug) | branch `claude/sprint-1-close` from `origin/master` `33b07fd` | same |

Both are `com.pickledgames.stardewvalleyguide.debug`, so the new APK installs over the old one.

## Seed

`app/src/test/resources/migration/seed.v3.db` (written by `tools/build_v4_id_map.py`, ASV-006): `user_version` 3, farm 1 "Every id" (every id a real v3 install can hold, comma ids fragmented, 322 keys), farm 2 "Small farm" (pre-3->4 spellings, 9 keys). The v3 seed is used instead of the README's v4 seed because released installs (6.1.2) are on DB v3; it exercises both the old app's 3 -> 4 and the new app's 4 -> 5 migration.

## Commands

```sh
A=$HOME/Library/Android/sdk/platform-tools/adb
P=com.pickledgames.stardewvalleyguide.debug
# 1. old APK, seed pushed into its databases folder
$A install old.apk
$A push app/src/test/resources/migration/seed.v3.db /data/local/tmp/seed.v3.db
$A shell chmod 644 /data/local/tmp/seed.v3.db
$A shell run-as $P mkdir -p databases
$A shell run-as $P cp /data/local/tmp/seed.v3.db databases/STARDEW
# 2. launch the old app once, open Checklists (Room opens the DB: 3 -> 4), screenshots
$A shell am start -W -n $P/com.pickledgames.stardewvalleyguide.activities.SplashActivity
$A shell am force-stop $P
$A exec-out run-as $P cat databases/STARDEW > old-v4.db      # user_version 4
# 3. new APK over it (no uninstall), old app launched explicitly (debug has two launcher entries)
$A install -r new.apk
$A shell am start -W -n $P/com.pickledgames.stardewvalleyguide.activities.SplashActivity
$A shell am force-stop $P
$A exec-out run-as $P cat databases/STARDEW > new-v5.db      # user_version 5 (-wal was empty)
# 4. "Try the new app"
$A shell am start -W -a android.intent.action.MAIN -c android.intent.category.LAUNCHER -n $P/com.pickledgames.stardewvalleyguide.ui.shell.ShellActivity
# 5. compare on the Mac
python3 docs/sprints/sprint-1/demo/compare.py app/src/test/resources/migration/seed.v3.db new-v5.db
```

`compare.py` splits each seeded column, re-joins comma ids (longest run of pieces that is a key of `assets/migration/v4_id_map.json`, then the ASV-008 unique-piece rule for fragmented ones), maps each id to its `(domain, entityId)` and compares with the pulled `tracker_progress` (`completed = 1`, `playerId = ''`) and `legacy_unmapped`.

## Counts

| | Farm 1 "Every id" | Farm 2 "Small farm" |
|---|---|---|
| Seeded ids (after re-joining comma ids) | 351 | 9 |
| Distinct `(domain, entityId)` keys they map to | 322 | 9 |
| `tracker_progress` rows after 4 -> 5 | 322 | 9 |
| Missing / extra | 0 / 0 | 0 / 0 |

```
farm 1 (Every id): 351 seeded ids -> 322 distinct (domain, entityId) keys; tracker_progress rows 322; missing 0; extra 0
farm 2 (Small farm): 9 seeded ids -> 9 distinct (domain, entityId) keys; tracker_progress rows 9; missing 0; extra 0
legacy_unmapped rows: 0 (expected 0)
PASS
```

- Same result when the old app's own v4 file (`old-v4.db`, after its 3 -> 4) is used as the "seeded" side.
- `tracker_progress`: 331 rows, 331 distinct `uuid`s, all `completed = 1`, all `playerId = ''`; domains `ccStandard` 139, `museum` 119, `fish` 73.
- `legacy_unmapped`: 0 rows (`SELECT * FROM legacy_unmapped` returned nothing).
- `Farm`: ids 1 and 2 keep their names and types (`Standard`, `Riverland`); context columns are the iOS defaults (day 1, spring, year 1, `communityCenter`, 1 player).

## Screenshots

| Screen | Old APK (after 3 -> 4) | New APK (after 4 -> 5) |
|---|---|---|
| Checklists: Community Center, farm 1 | `old-1-community-center.png` | `new-1-community-center.png` |
| Checklists: Fishing, farm 1 (every fish done, list empty) | `old-2-fishing.png` | `new-2-fishing.png` |
| Checklists: Museum, farm 1 | `old-3-museum.png` | `new-3-museum.png` |

| "Try the new app" shell | File |
|---|---|
| Today tab: header shows the current farm, "Every id Farm" | `shell-1-today.png` |
| Checklists hub | `shell-2-checklists.png` |

## Differences seen (not defects)

- **Museum, Lost Books:** the old app shows `23/21` with "The Fisherman, Act I" and "Act II" unchecked; the new app shows `21/21`, both checked. The seed holds both books, but their ids contain a comma, so the old comma-joined column stores them fragmented and the old app cannot read them back (and counts duplicate old spellings). The migration re-joins them (ASV-008/ASV-006), so the new screen shows what the player had checked. Nothing becomes unchecked (D10).
- **Fishing:** both show no unchecked fish; the new screen draws an empty translucent panel under the filters where the old one draws nothing. Cause (PR #46 review): the list dividers of the 71 completed fish rows, which the adapter collapses to zero size; the same bands appear under hidden Museum rows at sprint start, so it is not a sprint-1 regression.
- Both builds draw the Checklists header (farm name, section tabs) under the action bar on API 35; it exists at `asv-sprint-1-start` too.
- The shell's status-bar icons are dark on its dark background (already in `docs/sprints/BACKLOG.md`).
