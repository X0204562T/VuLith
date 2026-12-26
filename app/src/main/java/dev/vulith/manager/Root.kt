package dev.vulith.manager

import java.util.concurrent.TimeUnit

data class ShellResult(val code: Int, val out: String) {
    val ok: Boolean get() = code == 0
}

/** Runs commands as root. Code -1 means su could not start or did not answer in time. */
object Root {
    fun run(command: String, timeoutSeconds: Long = 20): ShellResult = try {
        val process = ProcessBuilder("su", "-c", command).redirectErrorStream(true).start()
        var output = ""
        val reader = Thread { output = runCatching { process.inputStream.bufferedReader().readText() }.getOrDefault("") }
        reader.start()
        if (!process.waitFor(timeoutSeconds, TimeUnit.SECONDS)) {
            process.destroyForcibly()
            ShellResult(-1, "timed out")
        } else {
            reader.join(2000)
            ShellResult(process.exitValue(), output.trim())
        }
    } catch (e: Exception) {
        ShellResult(-1, e.message ?: "su is not available")
    }

    fun quote(value: String): String = "'" + value.replace("'", "'\\''") + "'"

    fun granted(): Boolean = run("id -u").let { it.ok && it.out == "0" }
}
