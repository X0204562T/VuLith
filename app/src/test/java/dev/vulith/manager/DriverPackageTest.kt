package dev.vulith.manager

import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.file.Files
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class DriverPackageTest {
    private val meta = """{"schemaVersion":1,"name":"test","libraryName":"libvulkan_panfrost.so"}""".toByteArray()

    private fun folder(): File = Files.createTempDirectory("vulith").toFile()

    private fun zip(vararg files: Pair<String, ByteArray>): InputStream {
        val bytes = ByteArrayOutputStream()
        ZipOutputStream(bytes).use { out ->
            files.forEach { (name, data) ->
                out.putNextEntry(ZipEntry(name))
                out.write(data)
                out.closeEntry()
            }
        }
        return ByteArrayInputStream(bytes.toByteArray())
    }

    private fun unpacked(vararg files: Pair<String, ByteArray>): File =
        folder().also { DriverPackage.unpack(zip(*files), it) }

    /** A minimal arm64 shared object whose dynamic symbol table defines one symbol. */
    private fun library(symbol: String): ByteArray {
        val strings = byteArrayOf(0) + symbol.toByteArray() + byteArrayOf(0)
        val symbols = 64
        val names = symbols + 48
        val sections = (names + strings.size + 7) / 8 * 8
        val buffer = ByteBuffer.allocate(sections + 3 * 64).order(ByteOrder.LITTLE_ENDIAN)
        buffer.put(byteArrayOf(0x7f, 'E'.code.toByte(), 'L'.code.toByte(), 'F'.code.toByte(), 2, 1, 1))
        buffer.putShort(16, 3).putShort(18, 183).putLong(40, sections.toLong()).putShort(58, 64).putShort(60, 3)
        buffer.putInt(symbols + 24, 1).putShort(symbols + 30, 1)
        buffer.position(names)
        buffer.put(strings)
        val dynsym = sections + 64
        buffer.putInt(dynsym + 4, 11).putLong(dynsym + 24, symbols.toLong()).putLong(dynsym + 32, 48).putInt(dynsym + 40, 2)
        val dynstr = sections + 128
        buffer.putInt(dynstr + 4, 3).putLong(dynstr + 24, names.toLong()).putLong(dynstr + 32, strings.size.toLong())
        return buffer.array()
    }

    private fun onDisk(data: ByteArray) = File(folder(), "lib.so").apply { writeBytes(data) }

    @Test
    fun refusesPathTraversal() {
        assertThrows(DriverError::class.java) { unpacked("../evil.so" to ByteArray(1)) }
    }

    @Test
    fun refusesPackageWithoutMetadata() {
        val dir = unpacked("libvulkan_panfrost.so" to library("HMI"))
        assertThrows(DriverError::class.java) { DriverPackage.validate(dir) }
    }

    @Test
    fun refusesLibraryThatIsNotElf() {
        val dir = unpacked("meta.json" to meta, "libvulkan_panfrost.so" to ByteArray(128))
        assertThrows(DriverError::class.java) { DriverPackage.validate(dir) }
    }

    @Test
    fun acceptsAnArm64HalDriver() {
        val dir = unpacked("meta.json" to meta, "libvulkan_panfrost.so" to library("HMI"))
        DriverPackage.validate(dir)
        assertNull(Elf.checkHalDriver(onDisk(library("HMI"))))
    }

    @Test
    fun refusesALibraryWithoutTheHalSymbol() {
        assertNotNull(Elf.checkHalDriver(onDisk(library("vk_icdGetInstanceProcAddr"))))
    }
}
