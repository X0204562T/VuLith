# Install and recovery

## Build it on GitHub
Create an empty repository, then push this folder. From Termux:

```sh
pkg install git unzip
unzip VULITH_Source.zip -d vulith && cd vulith
git init && git add -A && git commit -m "VULITH 0.1.0"
git branch -M main
git remote add origin https://github.com/YOUR_NAME/vulith.git
git push -u origin main        # password = a GitHub access token with repo and workflow scopes
```

Open Actions → build → the run → Artifacts → **VULITH**. If the run fails, download **build-logs**.

## Test in this order
**1. Probe the driver (no root needed).** Install `VULITH.apk`, open Drivers → Get mali-panvk → Download → Select → Probe. You want "Answered by: the selected driver" and "Clear and read back: passed". If it fails or crashes, stop here: injection cannot fix a driver that does not run.

**2. Plugin route (no root).** Use a ZL2 build that contains pull request #2441. Install `VULITH_PanVK_Plugin.apk`, choose it as the driver in ZL2, and turn off "use system Vulkan driver" for the version. Pick a Zink renderer or Minecraft's Vulkan backend, then look for "PanVK" in the F3 screen or the game log.

**3. Module route (root).**
1. In KernelSU Next, install ZygiskNext or ReZygisk and reboot.
2. Flash `VULITH_Module.zip` and reboot.
3. In VULITH: Drivers → Select, then Integrate → Apply selected driver. Allow root when asked.
4. Start ZL2 and a Vulkan renderer. Integrate should show HOOKED → OPENED → VERIFIED → SUBSTITUTED.

## Recovery
- Integrate → **Turn off** or **Remove**; Settings → **Emergency disable**.
- After a crashed load, VULITH skips the driver on its own until you clear the crash flag.
- Without the app: disable VULITH in the root manager, or run `su -c 'touch /data/adb/modules/vulith/disable'` and reboot.
- Boot loop or worse: use the root manager's safe mode (normally volume-down during boot), which disables all modules.
- Uninstalling the module also deletes its files from ZL2. Your stock driver was never modified.
