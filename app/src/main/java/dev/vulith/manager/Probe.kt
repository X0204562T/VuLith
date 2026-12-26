package dev.vulith.manager

import android.app.ActivityManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.IBinder
import android.os.Process
import kotlinx.coroutines.delay
import org.json.JSONObject
import java.io.File

/** Only ever touched from the ":probe" process, so a bad driver cannot reach the UI process. */
object NativeProbe {
    init {
        System.loadLibrary("vulith_probe")
    }

    external fun custom(hookDir: String, driverDir: String, driverName: String): String
    external fun system(): String
}

class ProbeService : Service() {
    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val dir = intent?.getStringExtra(EXTRA_DIR)
        val library = intent?.getStringExtra(EXTRA_LIBRARY)
        Thread {
            val report = JSONObject().put("system", JSONObject(NativeProbe.system()))
            write(report) // keep the stock result even if the selected driver crashes
            if (dir != null && library != null) {
                val hooks = applicationInfo.nativeLibraryDir + "/"
                report.put("custom", JSONObject(NativeProbe.custom(hooks, "$dir/", library)))
            }
            write(report.put("done", true))
            Process.killProcess(Process.myPid()) // drivers cannot be unloaded cleanly
        }.start()
        return START_NOT_STICKY
    }

    private fun write(report: JSONObject) {
        val partial = File(filesDir, "probe.json.tmp")
        partial.writeText(report.toString())
        partial.renameTo(result(this))
    }

    companion object {
        const val EXTRA_DIR = "dir"
        const val EXTRA_LIBRARY = "library"
        fun result(context: Context) = File(context.filesDir, "probe.json")
    }
}

/** The report has no "done" field if the probe process crashed or hung. */
suspend fun runProbe(context: Context, driver: Driver?): JSONObject {
    val file = ProbeService.result(context)
    file.delete()
    val intent = Intent(context, ProbeService::class.java)
    if (driver != null) {
        intent.putExtra(ProbeService.EXTRA_DIR, driver.dir.absolutePath)
        intent.putExtra(ProbeService.EXTRA_LIBRARY, driver.library)
    }
    context.startService(intent)
    repeat(40) {
        delay(500)
        if (file.exists()) {
            val report = JSONObject(file.readText())
            if (report.optBoolean("done")) return report
        }
    }
    context.getSystemService(ActivityManager::class.java).runningAppProcesses
        ?.filter { it.processName.endsWith(":probe") }
        ?.forEach { Process.killProcess(it.pid) }
    return if (file.exists()) JSONObject(file.readText()) else JSONObject()
}
