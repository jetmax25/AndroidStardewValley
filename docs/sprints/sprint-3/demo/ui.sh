#!/bin/bash
# Helpers used to drive the Sprint 3 exit demo on the emulator (sourced: `. ui.sh`).
# Screens are read with `uiautomator dump` and tapped at the centre of a node's bounds.
A=${A:-$HOME/Library/Android/sdk/platform-tools/adb}
P=com.pickledgames.stardewvalleyguide.debug
OUT=${OUT:-$(dirname "${BASH_SOURCE[0]}")}

dump() { $A shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1; $A exec-out cat /sdcard/ui.xml; }
# texts: every text / content-desc on screen, one per line
texts() { dump | tr '>' '\n' | grep -oE '(text|content-desc)="[^"]+"' | sed -E 's/^[a-z-]+="//; s/"$//'; }
# centre of the n-th node ($2, default 1) whose text or content-desc matches the regex $1
centre() {
  dump | tr '>' '\n' | grep -E "(text|content-desc)=\"$1\"" | sed -n "${2:-1}p" \
    | grep -oE 'bounds="\[[0-9]+,[0-9]+\]\[[0-9]+,[0-9]+\]"' \
    | sed -E 's/bounds="\[([0-9]+),([0-9]+)\]\[([0-9]+),([0-9]+)\]"/\1 \2 \3 \4/' \
    | awk '{print int(($1+$3)/2), int(($2+$4)/2)}'
}
tap() { local c; c=$(centre "$1" "$2"); [ -z "$c" ] && { echo "not found: $1" >&2; return 1; }; $A shell input tap $c; sleep "${WAIT:-1.5}"; }
longpress() { local c; c=$(centre "$1" "$2"); [ -z "$c" ] && { echo "not found: $1" >&2; return 1; }; set -- $c; $A shell input swipe $1 $2 $1 $2 900; sleep 1.5; }
swipeup() { $A shell input swipe 540 1800 540 "${1:-900}" 400; sleep 1; }
shot() { $A exec-out screencap -p > "$OUT/$1.png"; sips -Z 1200 "$OUT/$1.png" >/dev/null; }

# Run as `ui.sh <helper> <args>`, e.g. `ui.sh tap 'Villagers'`, `ui.sh shot step-1-hub`.
[ $# -gt 0 ] && "$@"
