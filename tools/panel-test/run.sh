#!/usr/bin/env bash
set -euo pipefail
here=$(cd "$(dirname "$0")" && pwd); root=$(cd "$here/../.." && pwd)
tmp=$(mktemp -d); trap 'rm -rf "$tmp"' EXIT
cat > "$tmp/cmd" <<'MOCK'
#!/bin/sh
cd "$(dirname "$0")"
[ "$1" = display ] || exit 3
case "$2" in
 help) echo '  power-off DISPLAY_ID'; [ -e no-reset ] || echo '  power-reset DISPLAY_ID';;
 power-off) [ "$3" = 0 ] || exit 9; echo "$2 $3" >> calls; [ ! -e denied ];;
 power-reset) [ "$3" = 0 ] || exit 9; echo "$2 $3" >> calls; [ ! -e deny-reset ];;
 *) exit 4;;
esac
MOCK
chmod 700 "$tmp/cmd"
javac --release 11 -encoding UTF-8 -d "$tmp" "$root/bridge/src/com/extbridge/daemon/PanelLease.java" "$here/PanelLeaseTest.java"
java -cp "$tmp" com.extbridge.daemon.PanelLeaseTest "$tmp/cmd" "$tmp"
javac --release 11 -encoding UTF-8 -d "$tmp" "$root/helper/src/com/extbridge/helper/DesktopIconVisibility.java" "$here/DesktopIconPolicyTest.java"
java -cp "$tmp" com.extbridge.helper.DesktopIconPolicyTest
