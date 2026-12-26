![Banner](docs/banner.jpg)

# VULITH
*Unveiling the Power of Graphics.* A PanVK driver for Zalith Launcher 2 only, on rooted Mali phones.

> **Status:** source complete; not yet built by CI or run on a device. Read [the research findings](docs/RESEARCH.md) first: a recent ZL2 fix may make the root module unnecessary.

## What is here
- **VULITH.apk:** driver library, no-root driver probe, module control, diagnostics.
- **VULITH_Module.zip:** Zygisk module that hands ZL2 a verified PanVK loader.
- **VULITH_PanVK_Plugin.apk:** the same driver as a normal plugin, to test without root.
- GitHub Actions builds all three plus `VULITH_Source.zip`, a manifest and checksums.

No screenshots yet: the app has not run.

## Requirements
arm64, Android 12 or newer. The module also needs root and Zygisk.

| Root manager | Status |
|---|---|
| KernelSU Next + ZygiskNext or ReZygisk | Target, untested |
| KernelSU, APatch (same providers) | Untested |
| Magisk with Zygisk on | Untested |

## Start
[Install, test order and recovery](docs/INSTALL_AND_RECOVERY.md) · [Architecture](docs/ARCHITECTURE.md) · [Testing](docs/TESTING.md) · [Assets](docs/ASSETS.md)

## Layout
`app/` manager · `native/` module, helper, verification · `module/` module scripts · `plugin/` plugin APK · `scripts/` dependencies, packaging, artwork · `tests/` host tests

## Known limitations
- mali-panvk lists the Mali-G610 as untested.
- One target app (ZL2); English and dark theme only.
- No shader or pipeline timing, thermal or memory monitoring, GPU compatibility database, or third-party driver sources beyond mali-panvk and manual import.
- libadrenotools does not work on Android 17 yet.
- Module updates are manual: flash the new ZIP.

## Credits and licence
Mesa PanVK, ported to kbase by [JimVulkan/mali-panvk](https://github.com/JimVulkan/mali-panvk); [libadrenotools](https://github.com/bylaws/libadrenotools) (BSD-2-Clause); the Zygisk API header by topjohnwu; Inter and Poppins fonts (SIL OFL). Not affiliated with Khronos, Mojang, Zalith Launcher or Mesa; Vulkan and Minecraft are their owners' trademarks.

No licence file is included for VULITH itself. Choose one before publishing.
