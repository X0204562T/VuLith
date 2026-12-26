package dev.vulith.manager

import android.content.Context
import android.os.Build
import org.json.JSONObject
import java.io.File
import java.io.InputStream
import java.security.MessageDigest
import java.util.zip.ZipInputStream

data class Driver(
    val id: String,
    val name: String,
    val version: String,
    val library: String,
    val sha256: String,
    val source: String,
    val dir: File,
) {
    val libraryFile: File get() = File(dir, library)
}

class DriverError(message: String) : Exception(message)

/** AdrenoTools-format zip (meta.json and the driver .so at the root). Anything else is refused. */
object DriverPackage {
    private const val MAX_FILES = 32
    private const val MAX_BYTES = 256L * 1024 * 1024
    private val LIBRARY = Regex("[A-Za-z0-9._-]+\\.so")
    private val RESERVED = setOf(
        "libvulith_loader.so", "libmain_hook.so", "libhook_impl.so",
        "libfile_redirect_hook.so", "libgsl_alloc_hook.so",
    )

    fun unpack(input: InputStream, into: File) {
        var total = 0L
        var files = 0
        ZipInputStream(input).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                val name = entry.name
                if (entry.isDirectory || name.contains('/') || name.contains('\\') || name == "." || name == "..") {
                    throw DriverError("The zip must hold files at its root only (found \"$name\").")
                }
                if (++files > MAX_FILES) throw DriverError("The zip has too many files.")
                File(into, name).outputStream().use { out ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        val count = zip.read(buffer)
                        if (count < 0) break
                        total += count
                        if (total > MAX_BYTES) throw DriverError("The zip unpacks to more than 256 MB.")
                        out.write(buffer, 0, count)
                    }
                }
            }
        }
    }

    fun validate(dir: File): JSONObject {
        val file = File(dir, "meta.json")
        if (!file.isFile) throw DriverError("No meta.json: this is not a driver package.")
        val meta = runCatching { JSONObject(file.readText()) }.getOrNull() ?: throw DriverError("meta.json is not valid JSON.")
        val library = meta.optString("libraryName")
        if (!LIBRARY.matches(library) || library in RESERVED) throw DriverError("meta.json has no usable libraryName.")
        val driver = File(dir, library)
        if (!driver.isFile) throw DriverError("$library is named in meta.json but missing from the zip.")
        Elf.checkHalDriver(driver)?.let { throw DriverError("$library: $it.") }
        return meta
    }
}

/** Each package lives in its own folder named after its hash, so switching never overwrites a driver. */
class DriverStore(context: Context) {
    private val root = File(context.filesDir, "drivers").apply { mkdirs() }
    private val cache = context.cacheDir
    private val preferences = context.getSharedPreferences("vulith", Context.MODE_PRIVATE)

    val selectedId: String? get() = preferences.getString("selected", null)
    val previousId: String? get() = preferences.getString("previous", null)

    fun list(): List<Driver> =
        root.listFiles().orEmpty().mapNotNull { read(it) }.sortedByDescending { it.dir.lastModified() }

    fun selected(): Driver? = list().firstOrNull { it.id == selectedId }

    private fun read(dir: File): Driver? = runCatching {
        val meta = JSONObject(File(dir, "meta.json").readText())
        val info = JSONObject(File(dir, "vulith.json").readText())
        Driver(
            dir.name, meta.optString("name", dir.name), meta.optString("driverVersion", "unknown"),
            meta.getString("libraryName"), info.getString("sha256"), info.getString("source"), dir,
        )
    }.getOrNull()

    /** Copies, hashes, unpacks and validates a package. Leaves nothing behind when it throws. */
    fun add(input: InputStream, source: String, expectedSha256: String? = null): Driver {
        val zip = File.createTempFile("driver", ".zip", cache)
        val staging = File(root, ".staging")
        staging.deleteRecursively()
        staging.mkdirs()
        try {
            val digest = MessageDigest.getInstance("SHA-256")
            zip.outputStream().use { out ->
                val buffer = ByteArray(64 * 1024)
                var total = 0L
                while (true) {
                    val count = input.read(buffer)
                    if (count < 0) break
                    total += count
                    if (total > 256L * 1024 * 1024) throw DriverError("The file is larger than 256 MB.")
                    digest.update(buffer, 0, count)
                    out.write(buffer, 0, count)
                }
            }
            val sha = digest.digest().joinToString("") { "%02x".format(it) }
            if (expectedSha256 != null && !sha.equals(expectedSha256, ignoreCase = true)) {
                throw DriverError("Checksum mismatch: the download is damaged or was altered.")
            }
            zip.inputStream().use { DriverPackage.unpack(it, staging) }
            val meta = DriverPackage.validate(staging)
            val minimum = meta.optInt("minApi", 0)
            if (minimum > Build.VERSION.SDK_INT) throw DriverError("This driver needs Android API $minimum or newer.")
            File(staging, "vulith.json").writeText(JSONObject().put("sha256", sha).put("source", source).toString())
            val target = File(root, sha.take(16))
            target.deleteRecursively()
            if (!staging.renameTo(target)) throw DriverError("Could not save the driver.")
            return read(target) ?: throw DriverError("Could not read the saved driver.")
        } finally {
            zip.delete()
            staging.deleteRecursively()
        }
    }

    fun select(id: String) {
        val old = selectedId
        val edit = preferences.edit().putString("selected", id)
        if (old != null && old != id) edit.putString("previous", old)
        edit.apply()
    }

    fun delete(driver: Driver) {
        driver.dir.deleteRecursively()
        if (selectedId == driver.id) preferences.edit().remove("selected").apply()
        if (previousId == driver.id) preferences.edit().remove("previous").apply()
    }
}
