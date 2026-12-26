package dev.vulith.manager

import android.content.Context

data class LogLine(val time: Long, val code: String, val process: String, val message: String)

data class ModuleStatus(val values: Map<String, String>, val log: List<LogLine>) {
    fun flag(key: String) = values[key] == "1"

    val active: Boolean get() = !flag("module_disabled") && flag("staged") && values["enabled"] == "1"

    /** Lines of the launcher process that most recently did something. */
    val session: List<LogLine>
        get() {
            val latest = log.lastOrNull { it.code != "HOOKED" } ?: log.lastOrNull() ?: return emptyList()
            return log.filter { it.process == latest.process }
        }
}

/** Talks to the root module through its control script. Nothing counts as done unless the script says so. */
object Module {
    const val DIR = "/data/adb/modules/vulith"
    val LAUNCHERS = listOf("com.movtery.zalithlauncher.v2", "com.movtery.zalithlauncher.v2.debug")

    fun installedLauncher(context: Context): Pair<String, String>? = LAUNCHERS.firstNotNullOfOrNull { name ->
        runCatching { name to (context.packageManager.getPackageInfo(name, 0).versionName ?: "?") }.getOrNull()
    }

    fun ctl(vararg args: String): ShellResult =
        Root.run("sh $DIR/vulithctl.sh " + args.joinToString(" ") { Root.quote(it) })

    fun status(launcher: String): ModuleStatus? {
        val result = ctl("status", launcher)
        if (!result.ok) return null
        val values = mutableMapOf<String, String>()
        val log = mutableListOf<LogLine>()
        for (line in result.out.lines()) {
            val equals = line.indexOf('=')
            if (equals < 0) continue
            val key = line.substring(0, equals)
            val value = line.substring(equals + 1)
            if (key == "log") {
                val parts = value.split(" ", limit = 4)
                if (parts.size == 4) log += LogLine(parts[0].toLongOrNull() ?: 0, parts[1], parts[2], parts[3])
            } else {
                values[key] = value
            }
        }
        return ModuleStatus(values, log)
    }
}
