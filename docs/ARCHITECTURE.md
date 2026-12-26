# Architecture

```mermaid
flowchart TD
  A[VULITH app] -->|su| B[vulithctl.sh apply]
  B --> C[Zalith data: files/vulith<br>helper, hooks, driver, config]
  Z[Zygisk module<br>Zalith processes only] --> H[dlopen helper]
  C --> H
  H --> S[watch setenv]
  S -->|VULKAN_PTR| L[private libvulkan + PanVK]
  L --> V{stock driver answered?}
  V -->|no| Y[hand PanVK loader to launcher]
  V -->|yes| N[leave launcher alone]
```

## Parts
- **App** (`app/`): driver library, probe in a `:probe` process, module control through `su`, diagnostics.
- **Zygisk library** (`native/zygisk`): checks the process name, unloads for everything else, loads the helper.
- **Helper** (`native/loader`): hooks `setenv` in `libjavacore.so` and launcher libraries, opens the private loader with libadrenotools, verifies who answers.
- **Control script** (`module/vulithctl.sh`): the only channel between app and module. Exit code 0 means done.

## Isolation
- Zygisk maps a module into every new app process. VULITH's library compares the name against two hardcoded packages and asks to be unloaded for all others before the app runs. It reads no files and installs no hooks there.
- libadrenotools changes linker internals when it loads, so it is kept out of the Zygisk library and loaded only inside Zalith.
- Nothing is written to `/system`, `/vendor` or `/product`; no mounts, no global environment variables, no device-wide driver.

## Verification
"Loaded" is not "working". The helper creates a Vulkan instance through the private loader and reads the driver ID. A proprietary or unknown ID means libadrenotools silently fell back, and the launcher's own value is kept. The app's probe additionally clears an image on the GPU and reads the pixels back.

| Log code | Meaning |
|---|---|
| HOOKED | Helper is inside a launcher process |
| OPENED | Private loader opened |
| VERIFIED | A non-stock driver enumerated the GPU |
| SUBSTITUTED | The launcher received that loader |
| FALLBACK | The stock driver answered; nothing changed |
| FAILED | Loader or Vulkan initialisation failed |
| SKIPPED | A previous load crashed; waiting for you to clear the flag |

## Recovery behaviour
A `loading` marker is written before the driver loads and removed afterwards. If a crash leaves it behind, later launches skip the driver. A module disabled in the root manager is never loaded.

## Input safety
Driver zips must be flat, under 256 MB, with a `meta.json` naming an arm64 library that exports `HMI`. Downloads are checked against GitHub's SHA-256 when it lists one. The control script accepts only two package names and only drivers from the app's private store, and never runs anything from package metadata.

## Build
`.github/workflows/build.yml` runs host tests, fetches pinned dependencies (`scripts/fetch_deps.sh`), builds the module with CMake and the APKs with Gradle, then `scripts/package.sh` checks contents and writes `build-manifest.json` and `SHA256SUMS`. Set the repository secrets `VULITH_KEYSTORE_BASE64`, `VULITH_KEYSTORE_PASSWORD`, `VULITH_KEY_ALIAS` and `VULITH_KEY_PASSWORD` so updates install over older builds. A tag `v*` publishes a release.

`versionName` lives in `gradle.properties`; the module gets the same number, and the app warns when they differ.
