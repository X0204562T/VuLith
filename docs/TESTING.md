# Testing

## Checked before delivery (no Android SDK, NDK or device available)
- GOT patcher: real test on a RELRO, BIND_NOW library.
- `vulithctl.sh`: 14 checks against a fake filesystem.
- `package.sh`: dry run with stand-in build outputs.
- Loader, Zygisk module and probe JNI: type-checked against stub headers, not the real ones.
- Artwork: composites inspected by eye. Workflow: YAML parsed.
- Interface: checked through HTML renders that mirror the Compose layout. They are not device screenshots.

**Not checked:** Kotlin compilation and unit tests, `vk_verify.cpp` compilation (no Vulkan headers), NDK and Gradle builds, anything on a phone. Expect to fix something on the first CI run.

## On the phone (Infinix GT 20 Pro, Android 16)
| Test | Pass when |
|---|---|
| Probe, stock | GPU and Vulkan version shown |
| Probe, PanVK | Selected driver answers; clear and read back passed |
| Module install | No errors; Integrate shows the Zygisk provider |
| Injection | HOOKED → OPENED → VERIFIED → SUBSTITUTED |
| Isolation | `su -c "grep -l libvulith /proc/[0-9]*/maps"` lists only ZL2 processes |
| Bad driver | ZL2 still starts, or starts on the second try with SKIPPED |
| Turn off, uninstall | ZL2 uses the stock driver; `files/vulith` gone after uninstall |

## Performance
Record ZL2 build, Minecraft version, renderer, driver version. Run the same 60-second route on stock and PanVK; note average FPS, 1% low, crashes, artifacts and heat. No benchmark has been run yet.
