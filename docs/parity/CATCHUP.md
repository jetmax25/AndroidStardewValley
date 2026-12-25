# iOS catch-up: `master` after the pin

ASV-692. What iOS `StardewValleyGuide` `master` gained after the parity pin `034ccf35` (DECISIONS D1), and what Android does about it.

Range `034ccf35..origin/master`, `origin/master` = `cf0083c8`, checked on 2026-12-25. The pin does not move.

**Result: no Android change.** Neither commit changes a feature, game data, a sprite or a translated string that Android copies.

## Commits, oldest first

| Commit | Files | What it does | Android |
|---|---|---|---|
| `63170182` | `InfoPlist.xcstrings` | Adds English catalog entries for the display name and the bundle name | No change. Both values repeat what the app's `Info.plist` already held at the pin, so an iOS player sees the same name. `tools/sync_ios_strings.py` skips this catalog. Android keeps its own name, "SV Guide" |
| `cf0083c8` | `project.pbxproj` | Sets the iOS app and widgets to version 10.0.0, build 2 | No change. Android sets its own version (ASV-683) |
| `cf0083c8` | `PrivacyInfo.xcprivacy` | Declares the ad SDK's tracking domains in the iOS privacy manifest; on iOS 17 and later the system blocks them until the player allows tracking | No change. The manifest and the tracking prompt are Apple-only; Android asks for ad consent through UMP (DECISIONS D8). The Play Data safety form is the owner's and is not covered here |

## What the Android build copies from iOS

| Tool | What it reads | Changed in this range |
|---|---|---|
| `tools/sync_ios_content.py` | The game data tables and packs | No |
| `tools/sync_ios_strings.py` | Every string catalog except `InfoPlist` and `AppShortcuts` | No: the one changed catalog is skipped |
| `tools/export_ios_sprites.py` | The sprite sets and the item table | No |
| `tools/sync_ios_knowledge.py` (assistant corpus) | The built knowledge bundle | No |

## Checking again

In the iOS repo, after `git fetch` (read commands only):

```
git log --oneline cf0083c8..origin/master
```

Anything it prints is newer than this pass.
