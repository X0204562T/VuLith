#!/usr/bin/env bash
# Collects the build outputs into dist/, checks what is inside them, and writes checksums.
set -euo pipefail
cd "$(dirname "$0")/.."
version=$(sed -n 's/^vulithVersionName=//p' gradle.properties)
code=$(sed -n 's/^vulithVersionCode=//p' gradle.properties)
rm -rf dist build/module
mkdir -p dist build/module

cp app/build/outputs/apk/release/app-release.apk dist/VULITH.apk
cp plugin/build/outputs/apk/release/plugin-release.apk dist/VULITH_PanVK_Plugin.apk
# grep reads all of its input here: with pipefail, "grep -q" would break the pipe and fail at random.
require_entry() { unzip -l "$1" | grep " $2\$" > /dev/null || { echo "$1 is missing $2"; exit 1; }; }
require_entry dist/VULITH_PanVK_Plugin.apk lib/arm64-v8a/libvulkan_panfrost.so
for so in libvulith_probe.so libmain_hook.so libhook_impl.so; do require_entry dist/VULITH.apk "lib/arm64-v8a/$so"; done

cp -r module/. build/module/
sed -i "s/^version=.*/version=v$version/; s/^versionCode=.*/versionCode=$code/" build/module/module.prop
mkdir -p build/module/zygisk build/module/payload
cp build/native/libvulith_zygisk.so build/module/zygisk/arm64-v8a.so
cp build/native/libvulith_loader.so build/module/payload/
for so in libmain_hook.so libhook_impl.so libfile_redirect_hook.so libgsl_alloc_hook.so; do
  found=$(find build/native -name "$so" -print -quit)
  [ -n "$found" ] || { echo "hook library $so was not built"; exit 1; }
  cp "$found" build/module/payload/
done
readelf -h build/module/zygisk/arm64-v8a.so | grep AArch64 > /dev/null || { echo "module is not arm64"; exit 1; }
readelf --dyn-syms --wide build/module/zygisk/arm64-v8a.so | grep zygisk_module_entry > /dev/null || { echo "no Zygisk entry point"; exit 1; }
readelf --dyn-syms --wide build/module/payload/libvulith_loader.so | grep vulith_start > /dev/null || { echo "helper has no entry point"; exit 1; }
(cd build/module && zip -qr ../../dist/VULITH_Module.zip .)

# Everything needed to rebuild, including the fetched third-party sources.
zip -qr dist/VULITH_Source.zip . -x 'dist/*' 'build/*' '*/build/*' 'build-logs/*' '.git/*' '*/.git/*' '*/.git' \
  '.gradle/*' 'art/source/*' '__pycache__/*' '*/__pycache__/*' 'plugin/src/main/jniLibs/*' 'plugin/src/main/assets/*' '*.jks' '*.keystore'

cat > dist/build-manifest.json <<JSON
{
  "version": "$version",
  "versionCode": $code,
  "commit": "${GITHUB_SHA:-unknown}",
  "builtAt": "$(date -u +%FT%TZ)",
  "ndk": "${NDK_VERSION:-unknown}",
  "libadrenotools": "$(git -C native/third_party/libadrenotools rev-parse HEAD)",
  "zygiskHeaderSha256": "$(sha256sum native/third_party/zygisk/zygisk.hpp | cut -d' ' -f1)",
  "artifacts": [$(cd dist && ls *.apk *.zip | sed 's/.*/"&"/' | paste -sd, -)]
}
JSON
(cd dist && sha256sum VULITH.apk VULITH_PanVK_Plugin.apk VULITH_Module.zip VULITH_Source.zip build-manifest.json > SHA256SUMS)
cat dist/SHA256SUMS
