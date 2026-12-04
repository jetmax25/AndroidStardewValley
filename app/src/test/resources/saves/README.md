# Save fixtures

Synthetic Stardew Valley save files for the save-import tests (sprint 6b, README decision 3). Copied byte for byte
by ASV-474 from the iOS repo `StardewValleyGuide` at commit `034ccf35`, folder
`StardewValleyGuide/StardewValleyGuideTests/Fixtures/Saves/` (added by iOS SVG-406 `71439a0d`, extended by SVG-407
`8546d7da`). Tests read only this folder, never the iOS repo.

Every value is invented (farmer "Mira", farm "Willow", the multiplayer id, money, progress): these are not a real
player's save. iOS ships them as they are. Each file's leading XML comment says what it exercises.

| File | Bytes | git blob (iOS and here) | sha256 |
|---|---:|---|---|
| `meadowlands16.farm.xml` | 1290 | `9480abf0652192209e414a8e9aabee1e358fc9fc` | `c41125617e6942c0ab253e0bb5e03d39ed3ab7247195ec243a1fd9f929c78165` |
| `mobile16.SaveGameInfo.xml` | 665 | `66218f3f4303cdbd73a59a77e5147cced779046a` | `b12971598b74576b88df6b9c2d24705939d0b77ba7b9b71629bbcde9add3dfe0` |
| `mobile16.farm.xml` | 8858 | `494a96abca2c6c59c31f774a7bf72a9481307413` | `fbecedf2cc349a5c66216ab18cb5386bce139d1fbc7abdb431fa991ac224ab77` |
| `pc16.SaveGameInfo.xml` | 724 | `16a97a5fe5a84fcde83662fc557b12861d16fccb` | `573ca0d41be0fd77c2002ac88a62d4bc88e9ee516774f66ce8d242b250ff4842` |
| `pc16.farm.xml` | 8405 | `b4a5b32dd339573649bfd6ac692b4a78cde40b48` | `fc341a3964f132fe4a446e729aeb44a37adcea116c55f4876cc5ff6bab9e2512` |
| `v14.farm.xml` | 1134 | `42f5a5bda432d1c2e491bebcb0160430ba1dff33` | `9cbf0171b26414c1c354c77499371ff22e4808285dc4d9da9b15a23c0f37247f` |
| `v15.farm.xml` | 6963 | `42625236df39f21872bfa4ed91457536cb8ee94e` | `883a5edb781aa58e741630d6e0cb1a130df8bc25ee291c33e9e183aa9bda73f8` |

Check: `wc -c app/src/test/resources/saves/*.xml` and `shasum -a 256 app/src/test/resources/saves/*.xml`.
