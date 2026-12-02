#!/bin/bash
# Sprint 3 exit demo, step 8: kill and relaunch the app, copy its Room database out with the
# -wal and -shm files (Room uses WAL; sqlite3 replays the WAL on open), and list the Sprint 3 rows.
# Run from the repo root: docs/sprints/sprint-3/demo/step8-query.sh <scratch dir>
set -eu
A=${A:-$HOME/Library/Android/sdk/platform-tools/adb}
P=com.pickledgames.stardewvalleyguide.debug
D=${1:?scratch dir for the database copy}
mkdir -p "$D"

$A shell am force-stop $P
$A shell am start -W -n $P/com.pickledgames.stardewvalleyguide.ui.shell.ShellActivity >/dev/null
sleep 5
echo "== app pid after relaunch: $($A shell pidof $P)"

for f in STARDEW STARDEW-wal STARDEW-shm; do
  $A exec-out run-as $P cat databases/$f > "$D/$f"
done

echo "== Farm (id|name|day|season|year)"
sqlite3 "$D/STARDEW" "select id, name, day, season, year from Farm order by id"
echo "== tracker_progress, Sprint 3 domains (farmId|domain|entityId|completed|intValue|textValue|playerId)"
sqlite3 "$D/STARDEW" "select farmId, domain, entityId, completed, intValue, textValue, playerId
  from tracker_progress
  where domain in ('friendshipHearts','spouse','friendshipTalked','friendshipGifts','friendshipDating','villagerEventIds')
  order by domain, entityId"
