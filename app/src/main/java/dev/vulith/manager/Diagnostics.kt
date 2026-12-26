package dev.vulith.manager

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class Finding(val label: String, val value: String, val state: String)

/** Read-only checks. Each finding says how much it can be trusted. */
object Diagnostics {
    private const val VERIFIED = "Verified"
    private const val INFERRED = "Inferred"
    private const val UNAVAILABLE = "Unavailable"

    /** Loader dependencies found only under /system_ext: ZL2 builds older than 19 Dec 2026 miss those. */
    private fun systemExtOnly(): List<String> {
        val seen = mutableSetOf<String>()
        val queue = ArrayDeque(listOf("libvulkan.so"))
        val found = mutableListOf<String>()
        while (queue.isNotEmpty() && seen.size < 200) {
            val name = queue.removeFirst()
            if (!seen.add(name)) continue
            val system = File("/system/lib64/$name")
            val extension = File("/system_ext/lib64/$name")
            if (system.exists()) {
                queue.addAll(Elf.needed(system))
            } else if (extension.exists()) {
                found.add(name)
                queue.addAll(Elf.needed(extension))
            }
        }
        return found
    }

    fun collect(context: Context): List<Finding> {
        val findings = mutableListOf<Finding>()
        fun add(label: String, value: String, state: String = VERIFIED) {
            findings.add(Finding(label, value, state))
        }
        add("Device", "${Build.MANUFACTURER} ${Build.MODEL} (${Build.DEVICE})")
        add("SoC", "${Build.SOC_MANUFACTURER} ${Build.SOC_MODEL}")
        add("Android", "${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT}), ${Build.SUPPORTED_ABIS.first()}")
        val vulkan = context.packageManager.systemAvailableFeatures
            .firstOrNull { it.name == PackageManager.FEATURE_VULKAN_HARDWARE_VERSION }?.version
        if (vulkan == null) add("Stock Vulkan (declared)", "not declared", UNAVAILABLE)
        else add("Stock Vulkan (declared)", "${vulkan shr 22}.${(vulkan shr 12) and 0x3ff}")
        val launcher = Module.installedLauncher(context)
        if (launcher == null) add("Zalith Launcher 2", "not installed", UNAVAILABLE)
        else add("Zalith Launcher 2", "${launcher.second} (${launcher.first})")
        val extensionOnly = systemExtOnly()
        add(
            "Loader dependencies only in /system_ext",
            if (extensionOnly.isEmpty()) "none found" else extensionOnly.joinToString() +
                "\nZalith builds without pull request #2441 cannot load custom drivers on this phone.",
            INFERRED,
        )

        if (!Root.granted()) {
            add("Root", "not granted; root checks skipped", UNAVAILABLE)
            return findings
        }
        fun shell(label: String, command: String) {
            val result = Root.run(command)
            add(label, result.out.ifBlank { "nothing found" }, if (result.ok && result.out.isNotBlank()) VERIFIED else UNAVAILABLE)
        }
        shell("Kernel", "uname -r")
        shell("Mali kbase device", "ls -l /dev/mali0")
        shell("GPU (kbase sysfs)", "cat /sys/class/misc/mali0/device/gpuinfo")
        shell("DRM nodes (display)", "ls /dev/dri")
        shell("Vulkan HAL name", "getprop ro.hardware.vulkan")
        shell("Root manager files", "ls -d /data/adb/ksud /data/adb/apd /data/adb/magisk 2>/dev/null")
        shell("Module", "sh ${Module.DIR}/vulithctl.sh status ${launcher?.first ?: Module.LAUNCHERS.first()}")
        shell(
            "Recent Vulkan log lines",
            "logcat -d -t 4000 | grep -iE 'vulith|custom driver|falling back|hook_impl|adrenotools|panvk' | tail -n 40",
        )
        return findings
    }

    fun toJson(findings: List<Finding>): String {
        val array = JSONArray()
        findings.forEach { array.put(JSONObject().put("label", it.label).put("value", it.value).put("state", it.state)) }
        return array.toString(2)
    }
}
