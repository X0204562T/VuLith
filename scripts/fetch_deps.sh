#!/usr/bin/env bash
# Fetches the pinned third-party sources, and the PanVK release the control-test plugin ships.
set -euo pipefail
cd "$(dirname "$0")/.."

ADRENOTOOLS_COMMIT=8fae8ce          # bylaws/libadrenotools (BSD-2-Clause), with liblinkernsbypass
ZYGISK_COMMIT=e35925d520b5fab3acc96c1f137f951edca06760   # topjohnwu/Magisk: Zygisk API v5 header
PANVK_TAG=v1.7.0                    # JimVulkan/mali-panvk, package r11
PANVK_ZIP=mali-panvk-27.0.0-devel-r11.zip
PANVK_SHA256=fb2ddaa2456988e458fc39ece5ede507729c22f138477f481e185d38596b8dc3

third=native/third_party
libs=plugin/src/main/jniLibs/arm64-v8a
mkdir -p "$third/zygisk" build/downloads "$libs" plugin/src/main/assets

[ -d "$third/libadrenotools/.git" ] || git clone https://github.com/bylaws/libadrenotools.git "$third/libadrenotools"
git -C "$third/libadrenotools" checkout --quiet "$ADRENOTOOLS_COMMIT"
git -C "$third/libadrenotools" submodule update --init --recursive

curl -fsSL --retry 3 \
  "https://raw.githubusercontent.com/topjohnwu/Magisk/$ZYGISK_COMMIT/native/src/core/zygisk/api.hpp" \
  -o "$third/zygisk/zygisk.hpp"

curl -fsSL --retry 3 "https://github.com/JimVulkan/mali-panvk/releases/download/$PANVK_TAG/$PANVK_ZIP" \
  -o "build/downloads/$PANVK_ZIP"
echo "$PANVK_SHA256  build/downloads/$PANVK_ZIP" | sha256sum -c -
unzip -o -j "build/downloads/$PANVK_ZIP" libvulkan_panfrost.so -d "$libs"
unzip -o -j "build/downloads/$PANVK_ZIP" NOTICE.txt -d plugin/src/main/assets || echo "no NOTICE.txt in the package"
