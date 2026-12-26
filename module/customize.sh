#!/system/bin/sh
[ "$ARCH" = "arm64" ] || abort "! VULITH supports arm64 only (this device: $ARCH)"
[ "$API" -ge 31 ] || abort "! VULITH needs Android 12 or newer"

if [ "$KSU" = "true" ]; then ui_print "- Root: KernelSU family"
elif [ "$APATCH" = "true" ]; then ui_print "- Root: APatch (untested)"
else ui_print "- Root: Magisk (untested; turn Zygisk on in Magisk settings)"; fi

if [ "$KSU" = "true" ] || [ "$APATCH" = "true" ]; then
  provider=""
  for id in zygisksu rezygisk zygisk_next neozygisk; do
    [ -d "/data/adb/modules/$id" ] && provider="$id"
  done
  if [ -n "$provider" ]; then ui_print "- Zygisk provider: $provider"
  else ui_print "! No Zygisk provider found. Install ZygiskNext or ReZygisk, or VULITH does nothing."; fi
fi

set_perm "$MODPATH/vulithctl.sh" 0 0 0755
ui_print "- Nothing is injected until you apply a driver in the VULITH app"
