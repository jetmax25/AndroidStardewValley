# Sprint 9 BACKLOG triage

Every `docs/sprints/BACKLOG.md` row tagged S9 (74 rows).

| Bucket | Rows |
|---|---|
| Dies at cut-over | 4 |
| Language/tablet (ASV-660–679) | 25 |
| Fix now | 16 |
| Leave | 29 |

| Row | Bucket | Ticket or reason |
|---|---|---|
| 2.7 | Dies at cut-over | old layouts deleted (ASV-686) |
| 2.11 | Language/tablet (ASV-660–679) | ASV-660 (mechanism, component strings), 661–668 |
| 2.13 | Leave | licence provenance only (A7); no parity effect |
| 3.8 | Language/tablet (ASV-660–679) | ASV-660 |
| 8.2.4 | Language/tablet (ASV-660–679) | ASV-661 |
| 8.3.3 | Language/tablet (ASV-660–679) | ASV-662/665 |
| 8.4.6 | Language/tablet (ASV-660–679) | ASV-661 |
| 8.6.2 | Dies at cut-over | `ImageUtil` and `check_item_images.py` go (ASV-685/686); the hash ban stays |
| 9.1.5 | Language/tablet (ASV-660–679) | ASV-662 |
| 9.1.8 | Leave | iOS data gap (A1); same on iOS |
| 9.3.8 | Language/tablet (ASV-660–679) | ASV-663 |
| 10.5.2 | Language/tablet (ASV-660–679) | ASV-673 |
| 10.5.3 | Fix now | ASV-689 |
| 10.5.4 | Fix now | bubble clearance ASV-682; Schedule columns ASV-672 |
| 11.1.7 | Leave | Greek input only; no Greek language |
| 11.2.1 | Fix now | ASV-687 |
| 11.2.3 | Leave | ASV-673: fallback glyph as on iOS |
| 11.2.4 | Language/tablet (ASV-660–679) | ASV-673 |
| 11.2.5 | Leave | accessibility needing a TalkBack device check; not parity |
| 11.3.2 | Language/tablet (ASV-660–679) | ASV-673 |
| 11.3.3 | Leave | accessibility needing a device check |
| 11.4.2 | Language/tablet (ASV-660–679) | ASV-673 |
| 11.4.3 | Leave | iOS data gap |
| 11.5.3 | Leave | iOS data gap |
| 11.6.2 | Language/tablet (ASV-660–679) | ASV-665 |
| 11.6.3 | Language/tablet (ASV-660–679) | ASV-673 |
| 11.6.4 | Leave | iOS data and copy say both names (D1) |
| 11.7.1 | Language/tablet (ASV-660–679) | ASV-673 |
| 11.8.3 | Language/tablet (ASV-660–679) | ASV-673 |
| 11.8.4 | Language/tablet (ASV-660–679) | ASV-660/662 |
| 11.8.5 | Leave | right to left: no D9 language needs it |
| 11.8.6 | Language/tablet (ASV-660–679) | ASV-673 |
| 11.8.8 | Leave | duplicate goldens; test polish |
| 11.9.13 | Dies at cut-over | old-screen checks; ASV-699 and ASV-683 smoke cover the release |
| 13.1.4 | Fix now | ASV-689 |
| 13.5.6 | Language/tablet (ASV-660–679) | ASV-673 |
| 14.1.5 | Leave | iOS data has the same gap |
| 14.1.6 | Leave | iOS behaves the same |
| 14.1.11 | Language/tablet (ASV-660–679) | ASV-667 |
| 14.1.12 | Language/tablet (ASV-660–679) | ASV-673 |
| 14.3.1 | Leave | iOS data gap |
| 14.3.7 | Leave | duplicate card and Back flash; polish |
| 15.1 | Leave | code duplication; no player effect |
| 15.2 | Leave | test helper polish |
| 15.5 | Leave | design-kit refactor |
| 15.6 | Leave | design-kit refactor; minor adjust-action difference |
| 15.7 | Fix now | ASV-687 |
| 15.14 | Leave | extra golden only |
| 15.15 | Language/tablet (ASV-660–679) | ASV-673 |
| 15.16 | Fix now | ASV-688 |
| 15.27 | Leave | test polish |
| 15.28 | Fix now | ASV-689 |
| 15.31 | Fix now | ASV-687 |
| 15.32 | Fix now | ASV-687 |
| 15.33 | Fix now | ASV-688 |
| 15.34 | Fix now | ASV-688 |
| 15.35 | Language/tablet (ASV-660–679) | ASV-673 |
| 15.36 | Leave | matches iOS; a change would diverge (D1) |
| 16.1.2 | Fix now | ASV-690 |
| 16.1.3 | Fix now | ASV-690 |
| 16.1.4 | Fix now | ASV-687 |
| 16.1.5 | Language/tablet (ASV-660–679) | ASV-673 |
| 16.1.6 | Leave | accessibility needing a device check |
| 16.1.7 | Language/tablet (ASV-660–679) | ASV-672 |
| 16.1.8 | Fix now | ASV-690 |
| 16.1.9 | Fix now | ASV-690 |
| 16.1.10 | Dies at cut-over | Fresco removed (ASV-686) |
| 16.2.2 | Leave | refactor |
| 16.2.3 | Language/tablet (ASV-660–679) | ASV-661/666 (same words, one key); constants merge is polish |
| 16.2.4 | Leave | move when a second user appears |
| 16.3.5 | Leave | test polish |
| 16.3.8 | Leave | test polish |
| 16.3.9 | Leave | test polish |
| 16.3.10 | Leave | test polish |

## Added at the sprint-8 close (not in the 74 above)

| Rows | Bucket | Ticket or reason |
|---|---|---|
| 18.1.1, 18.1.3, 18.1.5 to 18.1.11, 18.2.1 to 18.2.11, 18.3.1 to 18.3.3 (23) | Fix now | ASV-693 |
| 18.1.2 | Fix now | ASV-682 (crop links) |
| 18.1.4 | Dies at cut-over | `managers/AdsManager.kt` deleted (ASV-685) |
| 18.1.12 | Later | Tall Locator widget: polish; iOS has one fixed size |
| 17.1 | Dies at cut-over | the old banner goes with the old screens (ASV-684); the new shell has its own (ASV-605) |

## Not tagged S9, but settled by the cut-over

| Row | Why |
|---|---|
| 2.8 | stale lint baseline regenerated (ASV-686) |
| 5.1 | debug launcher entry removed (ASV-683) |
| 8.1.1–8.1.2, 15.4 | `FarmRepository` deleted (ASV-685) |

## Outcome (sprint-9 close)

The rows above are the plan. Closed rows are listed in `docs/sprints/BACKLOG.md` ("Sprint 9 close"), among them 15.28, 10.5.3 and 13.1.4 (ASV-689). Of the planned rows, 10.5.2 (TalkBack half), 11.8.4 (the import) and 16.2.3 (the constants) stay, narrowed, as do 11.9.13 (a claimed reward after a restart) and 16.1.10 (cold start on a slow device). 16.1.7 was done by ASV-672, 13.5.6 by ASV-673 for the crop page only (the fruit-tree page matches iOS as it was). 18.1.2 stays as iOS: ASV-682's links do not reach a crop page directly.
