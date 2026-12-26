# Research and feasibility (24 December 2026)

Labels: **Verified** = read in the linked source. **Inferred** = follows from verified facts or platform knowledge, not tested. **Not tested** = needs your phone.

## What VULITH is
A root-only manager app plus a Zygisk module that gives Zalith Launcher 2 (ZL2), and nothing else, a PanVK Vulkan driver without changing the phone's own driver.

## Findings that change the plan
1. **The ZL2 failure VULITH was designed around may already be fixed upstream.** Issue [#2461](https://github.com/ZalithLauncher/ZalithLauncher2/issues/2461), "My custom PanVK Driver doesn't get loaded", was reported on an Infinix GT 30 Pro: ZL2 fell back to the system loader. Pull request [#2441](https://github.com/ZalithLauncher/ZalithLauncher2/pull/2441), merged 19 Dec 2026, adds `/system_ext/lib64` to the custom driver's library search path and closes it. **Verified.** The newest release found was 2.9.3 (12 Dec), which is older than the merge ([releases](https://github.com/ZalithLauncher/ZalithLauncher2/releases)). That your GT 20 Pro hits the same bug is **Inferred**; Diagnose → "Loader dependencies only in /system_ext" checks the precondition.
2. **The driver matters more than the injection.** Android phones run Arm's kbase kernel driver (`/dev/mali0`), while upstream Mesa PanVK is built for the mainline panfrost/panthor kernel drivers, so injecting upstream PanVK cannot work. [JimVulkan/mali-panvk](https://github.com/JimVulkan/mali-panvk) ports PanVK to kbase, without root (package r11, Android 12+). Its author lists Mali-G610 as supported but **untested**. **Verified.** Whether it works on your phone is **Not tested** and is the first thing to find out.

So the order is: probe the driver, try the plugin APK on a fixed ZL2 build, and use the root module only if that is not enough.

## Loading mechanism
- Android's Vulkan loader has no ICD JSON manifests. It loads a single `vulkan.*.so` HAL that exports `HMI` ([AOSP](https://source.android.com/docs/core/graphics/implement-vulkan)). **Inferred** from platform design.
- Zygote preloads the stock driver into app processes, so hooking the already loaded loader is too late. A second, private copy of `libvulkan.so` with its HAL load redirected is needed. [libadrenotools](https://github.com/bylaws/libadrenotools) does this; its [hook](https://github.com/bylaws/libadrenotools/blob/master/src/hook/hook_impl.cpp) matches any `vulkan.` library, so it is not limited to Adreno. **Verified** (hook), **Not tested** (on your phone).

## Zalith Launcher 2
| Question | Answer | Label |
|---|---|---|
| Package | `com.movtery.zalithlauncher.v2` ([log in #1550](https://github.com/ZalithLauncher/ZalithLauncher2/issues/1550)) | Verified |
| Driver plugins | FCL-style meta-data with `driver_lib` and `driver_gpu=mali` ([FCL 1.3.4.1](https://github.com/FCL-Team/FoldCraftLauncher/releases/tag/1.3.4.1), #2461) | Verified |
| Per-version "use system Vulkan driver" switch | Added in 2.9; must be off | Verified |
| How the loader reaches Zink and Minecraft | The `VULKAN_PTR` environment variable, as in the PojavLauncher family | Inferred; current ZL2 source not read |
| Which process runs the game | A separate process is expected; its name was not confirmed. VULITH watches all processes of the package and logs the one that asks | Not tested |
| Renderers with no Vulkan (for example MobileGlues without ANGLE) | A Vulkan driver changes nothing for them | Inferred |

## Root managers
KernelSU, KernelSU Next and APatch need a Zygisk provider (ZygiskNext or ReZygisk); Magisk has Zygisk built in. None has been tested with this module.

## Open risks
- mali-panvk may not work on the G610; a GPU hang can even reboot a phone.
- libadrenotools relies on linker internals and [breaks on Android 17](https://github.com/bylaws/libadrenotools/issues/26); an OS update can stop it. **Verified.**
- If ZL2 hands over its loader some other way than `VULKAN_PTR`, the log shows HOOKED and never OPENED.
- ZL2's own Vulkan pre-check does not go through the module, so it can still block a Minecraft Vulkan version. **Inferred.**

## Worth reading
ZL2 `ZalithLauncher/src/main/jni/driver_helper`; mali-panvk; libadrenotools; [Zygisk API header](https://github.com/topjohnwu/Magisk/blob/e35925d520b5fab3acc96c1f137f951edca06760/native/src/core/zygisk/api.hpp); AOSP `frameworks/native/vulkan/libvulkan`; an existing third-party [FCL/Zalith PanVK plugin](https://github.com/codexclai/FCLDriverPlugin); another [kbase port](https://github.com/zenithblue-oss/panvk-kbase-android/wiki).
