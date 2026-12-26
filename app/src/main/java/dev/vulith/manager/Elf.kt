package dev.vulith.manager

import java.io.File
import java.io.IOException
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** The parts of ELF64 VULITH needs: is this an arm64 Vulkan HAL, and what does a library link against. */
object Elf {
    private const val SHT_DYNSYM = 11
    private const val PT_LOAD = 1
    private const val PT_DYNAMIC = 2
    private const val MAX_TABLE = 32L * 1024 * 1024

    private fun RandomAccessFile.bytesAt(offset: Long, size: Int): ByteBuffer {
        require(offset >= 0 && size >= 0 && offset + size <= length()) { "truncated ELF file" }
        val bytes = ByteArray(size)
        seek(offset)
        readFully(bytes)
        return ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
    }

    private fun header(file: RandomAccessFile): ByteBuffer {
        val h = file.bytesAt(0, 64)
        require(h.getInt(0) == 0x464c457f) { "not an ELF file" }
        require(h.get(4).toInt() == 2 && h.get(5).toInt() == 1) { "not a 64-bit little-endian library" }
        return h
    }

    private fun text(table: ByteBuffer, start: Int): String {
        if (start < 0 || start >= table.capacity()) return ""
        var end = start
        while (end < table.capacity() && table.get(end) != 0.toByte()) end++
        return String(table.array(), start, end - start, Charsets.US_ASCII)
    }

    /** Null when Android's Vulkan loader can use the file as a driver, otherwise the reason it cannot. */
    fun checkHalDriver(library: File): String? = try {
        RandomAccessFile(library, "r").use { file ->
            val h = header(file)
            require(h.getShort(16).toInt() == 3) { "not a shared library" }
            require(h.getShort(18).toInt() == 183) { "not built for arm64" }
            val offset = h.getLong(40)
            val entrySize = h.getShort(58).toInt()
            val count = h.getShort(60).toInt() and 0xffff
            require(offset > 0 && entrySize >= 64 && count > 0) { "section headers are missing" }
            val sections = (0 until count).map { file.bytesAt(offset + it.toLong() * entrySize, 64) }
            val symbols = requireNotNull(sections.firstOrNull { it.getInt(4) == SHT_DYNSYM }) { "no dynamic symbol table" }
            val link = symbols.getInt(40)
            require(link in 0 until count) { "bad string table" }
            val strings = sections[link]
            require(symbols.getLong(32) in 0..MAX_TABLE && strings.getLong(32) in 0..MAX_TABLE) { "symbol table too large" }
            val table = file.bytesAt(symbols.getLong(24), symbols.getLong(32).toInt())
            val names = file.bytesAt(strings.getLong(24), strings.getLong(32).toInt())
            val exportsHal = (0 until table.capacity() / 24).any {
                table.getShort(it * 24 + 6).toInt() != 0 && text(names, table.getInt(it * 24)) == "HMI"
            }
            if (exportsHal) null else "no HMI symbol, so Android's Vulkan loader cannot use it"
        }
    } catch (e: IllegalArgumentException) {
        e.message ?: "invalid ELF file"
    } catch (e: IOException) {
        "unreadable: ${e.message}"
    }

    /** DT_NEEDED entries; empty when the file cannot be parsed. */
    fun needed(library: File): List<String> = runCatching {
        RandomAccessFile(library, "r").use { file ->
            val h = header(file)
            val offset = h.getLong(32)
            val entrySize = h.getShort(54).toInt()
            val segments = (0 until (h.getShort(56).toInt() and 0xffff)).map { file.bytesAt(offset + it.toLong() * entrySize, 56) }
            val dynamic = segments.first { it.getInt(0) == PT_DYNAMIC }
            val entries = file.bytesAt(dynamic.getLong(8), dynamic.getLong(32).toInt())
            val wanted = mutableListOf<Long>()
            var strings = 0L
            var size = 0L
            for (i in 0 until entries.capacity() / 16) {
                val tag = entries.getLong(i * 16)
                val value = entries.getLong(i * 16 + 8)
                if (tag == 0L) break
                when (tag) {
                    1L -> wanted += value
                    5L -> strings = value
                    10L -> size = value
                }
            }
            val load = segments.first {
                it.getInt(0) == PT_LOAD && strings >= it.getLong(16) && strings < it.getLong(16) + it.getLong(32)
            }
            require(size in 1..MAX_TABLE)
            val table = file.bytesAt(strings - load.getLong(16) + load.getLong(8), size.toInt())
            wanted.map { text(table, it.toInt()) }
        }
    }.getOrDefault(emptyList())
}
