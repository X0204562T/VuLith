#!/bin/sh
# Exercises the control script against a throwaway fake filesystem.
set -u
here=$(cd "$(dirname "$0")/.." && pwd)
work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT
export VULITH_TEST_ROOT="$work"
mod="$work/data/adb/modules/vulith"
mkdir -p "$mod/payload" "$work/data/data/dev.vulith.manager/files/drivers/abc" "$work/data/adb/modules/zygisksu"
cp "$here/module/module.prop" "$here/module/vulithctl.sh" "$mod/"
: > "$mod/payload/libvulith_loader.so"
driver="$work/data/data/dev.vulith.manager/files/drivers/abc/libvulkan_panfrost.so"
echo driver > "$driver"
pkg=com.movtery.zalithlauncher.v2
ctl() { sh "$mod/vulithctl.sh" "$@"; }
fails=0
expect() { # description, expected line, command...
  what=$1; line=$2; shift 2
  out=$("$@" 2>&1)
  if printf '%s\n' "$out" | grep -qF -- "$line"; then echo "ok   $what"; else echo "FAIL $what: $out"; fails=1; fi
}
expect "rejects other packages" "not a VULITH target" ctl status com.android.settings
expect "needs launcher data" "open the launcher once" ctl apply $pkg "$driver"
mkdir -p "$work/data/data/$pkg/files"
expect "rejects foreign driver path" "driver store" ctl apply $pkg /sdcard/evil.so
expect "rejects traversal" "invalid path" ctl apply $pkg "$work/data/data/dev.vulith.manager/files/drivers/../x.so"
expect "applies" "applied=libvulkan_panfrost.so" ctl apply $pkg "$driver"
expect "reports staged" "staged=1" ctl status $pkg
expect "reports provider" "zygisk=zygisksu" ctl status $pkg
expect "disables" "enabled=0" ctl disable $pkg
expect "stays disabled" "enabled=0" ctl status $pkg
expect "keeps driver name" "driver=libvulkan_panfrost.so" ctl status $pkg
: > "$work/data/data/$pkg/files/vulith/loading"
expect "sees crash flag" "crash_flag=1" ctl status $pkg
expect "clears crash flag" "crash_flag=0" ctl clear-crash $pkg
echo "1 VERIFIED $pkg:game[9] panvk ok" >> "$work/data/data/$pkg/files/vulith/status.log"
expect "relays the log" "log=1 VERIFIED" ctl status $pkg
expect "removes" "staged=0" ctl remove $pkg
exit $fails
