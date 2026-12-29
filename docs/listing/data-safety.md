# Play Console: Data safety changes

**Draft: Play Console is unchanged.** The form must be true of every version on Google Play, so submit it with the version that has the feedback form. Google's rules: [Data safety form](https://support.google.com/googleplay/android-developer/answer/10787469).

## From the ads library (all versions)

Source: [Google's ads disclosure](https://developers.google.com/admob/android/privacy/play-data-disclosure). All collected **and shared**, for advertising, analytics and fraud prevention. Required, not optional: the free version cannot switch it off.

| Data type | What |
|---|---|
| Location → Approximate location | Estimated from the IP address |
| App activity → App interactions | App launches, taps, video views |
| App info and performance → Crash logs, Diagnostics | Launch time, hangs, energy use |
| Device or other IDs | Advertising ID, app set ID |

## From feedback (new)

Collected, **not shared**: the player sends it on purpose, and Google and Anthropic handle it for us as service providers. Optional: nothing goes unless the player taps **Send**. Purposes: app functionality, analytics; for the email address, developer communications.

| Data type | What |
|---|---|
| Personal info → Email address | Only if added |
| Personal info → Name | Co-op player names and farm names, which may be real names |
| Personal info → User IDs | The player numbers the game assigned, from a save import |
| Messages → Other in-app messages | The message |
| App activity → App interactions | Feature tracking, unless off |
| App activity → Other user-generated content | Farm progress, notes, to-dos |
| App info and performance → Diagnostics | App version, Android version, device model |
| Device or other IDs | Play Integrity's proof that the app and device are genuine |

## The other answers

| Question | Answer |
|---|---|
| Is all collected data encrypted in transit? | Yes |
| Can users ask for their data to be deleted? | Yes: by email, with the feedback's reference |
| Target age | 13 and over, matching the policy |
| Privacy policy address | The page that carries the new text |

## For The Developer to confirm

- That Anthropic counts as a service provider under the plan used to read the feedback. If it does not, feedback is **shared** as well.
- The iPhone app's store answers use the same facts; keep the two alike.
