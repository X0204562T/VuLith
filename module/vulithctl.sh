#!/system/bin/sh
# VULITH control script, run as root by the manager app (or by hand).
# Prints key=value lines. Exit code 0 means the action really happened.
#
#   vulithctl.sh status      [package]
#   vulithctl.sh apply       <package> <driver.so>
#   vulithctl.sh enable      [package]
#   vulithctl.sh disable     [package]   stop injecting, keep the files
#   vulithctl.sh clear-crash [package]
#   vulithctl.sh remove      [package]   delete the staged files
#   vulithctl.sh restart     [package]   force-stop the launcher

R="${VULITH_TEST_ROOT:-}"   # only set by tests
MODDIR="${0%/*}"
MANAGER=dev.vulith.manager

die() { echo "error=$*"; exit 1; }

cmd="$1"
pkg="${2:-com.movtery.zalithlauncher.v2}"
case "$pkg" in
  com.movtery.zalithlauncher.v2|com.movtery.zalithlauncher.v2.debug) ;;
  *) die "$pkg is not a VULITH target" ;;
esac
files="$R/data/data/$pkg/files"
dir="$files/vulith"

cfg() { sed -n "s/^$1=//p" "$dir/config" 2>/dev/null | head -n 1; }

# Rewrites in place: a new file would lose the launcher's ownership and SELinux label.
set_enabled() {
  [ -f "$dir/config" ] || die "nothing applied yet"
  updated=$(sed "s/^enabled=.*/enabled=$1/" "$dir/config")
  printf '%s\n' "$updated" > "$dir/config" || die "cannot write the config"
  echo "enabled=$1"
}

case "$cmd" in
status)
  echo "module_version=$(sed -n 's/^version=//p' "$MODDIR/module.prop" 2>/dev/null)"
  if [ -f "$MODDIR/disable" ]; then echo module_disabled=1; else echo module_disabled=0; fi
  zygisk=""
  for id in zygisksu rezygisk zygisk_next neozygisk; do
    if [ -d "$R/data/adb/modules/$id" ] && [ ! -f "$R/data/adb/modules/$id/disable" ]; then zygisk=$id; fi
  done
  if [ -z "$zygisk" ] && [ -d "$R/data/adb/magisk" ]; then zygisk="magisk (check that Zygisk is on)"; fi
  echo "zygisk=$zygisk"
  if [ -d "$files" ]; then echo launcher_data=1; else echo launcher_data=0; fi
  if [ -f "$dir/config" ]; then echo staged=1; else echo staged=0; fi
  echo "enabled=$(cfg enabled)"
  echo "driver=$(cfg driver)"
  if [ -f "$dir/loading" ]; then echo crash_flag=1; else echo crash_flag=0; fi
  if [ -f "$dir/status.log" ]; then tail -n 40 "$dir/status.log" | sed 's/^/log=/'; fi
  ;;
apply)
  src="$3"
  case "$src" in
    "$R/data/data/$MANAGER/files/drivers/"*|"$R/data/user/0/$MANAGER/files/drivers/"*) ;;
    *) die "the driver must come from VULITH's own driver store" ;;
  esac
  case "$src" in *..*) die "invalid path" ;; esac
  name="${src##*/}"
  echo "$name" | grep -Eq '^[A-Za-z0-9._-]+\.so$' || die "invalid library name"
  case "$name" in
    libvulith_loader.so|libmain_hook.so|libhook_impl.so|libfile_redirect_hook.so|libgsl_alloc_hook.so)
      die "reserved library name" ;;
  esac
  [ -f "$src" ] || die "driver file not found"
  [ -f "$MODDIR/payload/libvulith_loader.so" ] || die "module payload missing; flash the module again"
  [ -d "$files" ] || die "open the launcher once so it creates its data folder"
  rm -rf "$dir" && mkdir -p "$dir" || die "cannot create $dir"
  cp "$MODDIR"/payload/*.so "$dir/" && cp "$src" "$dir/$name" || die "copy failed"
  printf 'enabled=1\ndriver=%s\n' "$name" > "$dir/config"
  : > "$dir/status.log"
  if [ -z "$R" ]; then
    owner=$(stat -c %u:%g "$files") || die "cannot read the launcher's owner"
    context=$(ls -Zd "$files" | awk '{print $1}')
    chown -R "$owner" "$dir" && chmod 700 "$dir" && chmod 600 "$dir"/* || die "cannot set permissions"
    chcon -R "$context" "$dir" || die "cannot set the SELinux label"
    am force-stop "$pkg" >/dev/null 2>&1
  fi
  echo "applied=$name"
  ;;
enable) set_enabled 1 ;;
disable) set_enabled 0 ;;
clear-crash) rm -f "$dir/loading" && echo crash_flag=0 ;;
remove) rm -rf "$dir" && echo staged=0 ;;
restart) am force-stop "$pkg" && echo restarted=1 ;;
*) die "unknown command '$cmd'" ;;
esac
