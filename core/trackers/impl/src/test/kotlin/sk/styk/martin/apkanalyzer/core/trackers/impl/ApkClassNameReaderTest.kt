package sk.styk.martin.apkanalyzer.core.trackers.impl

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

private const val HEADER_SIZE = 0x70
private const val CLASS_DEF_SIZE = 32

class ApkClassNameReaderTest {

    @get:Rule
    val temporaryFolder = TemporaryFolder()

    private val reader = ApkClassNameReader()

    @Test
    fun `Given an APK with two DEX files When reading class names Then classes of both are listed by Java name`() = runTest {
        val apk = temporaryFolder.anApk(
            "classes.dex" to aDex("Lcom/facebook/ads/AdView;"),
            "classes2.dex" to aDex("Lcom/example/app/MainActivity;"),
        )
        val classNames = mutableListOf<String>()

        reader.forEachClassName(apk.path) { classNames += it }

        classNames shouldBe listOf("com.facebook.ads.AdView", "com.example.app.MainActivity")
    }

    @Test
    fun `Given class names outside ASCII When reading class names Then they decode intact`() = runTest {
        val apk = temporaryFolder.anApk("classes.dex" to aDex("La/Ünïcode;", "Lb/日本;"))
        val classNames = mutableListOf<String>()

        reader.forEachClassName(apk.path) { classNames += it }

        classNames shouldBe listOf("a.Ünïcode", "b.日本")
    }

    @Test
    fun `Given a DEX in the experimental container format When reading class names Then reading fails instead of listing nothing`() = runTest {
        val apk = temporaryFolder.anApk("classes.dex" to aDex("La/B;", version = "041"))

        shouldThrow<IllegalArgumentException> { reader.forEachClassName(apk.path) {} }
    }

    @Test
    fun `Given many classes pointing at one long name When reading class names Then reading fails instead of decoding it for each class`() = runTest {
        val longName = "L" + "a".repeat(1_000) + ";"
        val apk = temporaryFolder.anApk("classes.dex" to aDex(longName, classDefTypes = List(100) { 0 }))

        shouldThrow<IllegalArgumentException> { reader.forEachClassName(apk.path) {} }
    }
}

private fun TemporaryFolder.anApk(vararg entries: Pair<String, ByteArray>): File = newFile("app.apk").also { file ->
    ZipOutputStream(file.outputStream()).use { zip ->
        entries.forEach { (name, content) ->
            zip.putNextEntry(ZipEntry(name))
            zip.write(content)
            zip.closeEntry()
        }
    }
}

private fun aDex(
    vararg descriptors: String,
    version: String = "035",
    classDefTypes: List<Int> = descriptors.indices.toList(),
): ByteArray {
    val count = descriptors.size
    val stringIdsOffset = HEADER_SIZE
    val typeIdsOffset = stringIdsOffset + Int.SIZE_BYTES * count
    val classDefsOffset = typeIdsOffset + Int.SIZE_BYTES * count
    val dataOffset = classDefsOffset + CLASS_DEF_SIZE * classDefTypes.size
    val data = ByteArrayOutputStream()
    val stringOffsets = descriptors.map { descriptor ->
        val offset = dataOffset + data.size()
        data.writeUleb128(descriptor.length)
        data.write(descriptor.toModifiedUtf8())
        data.write(0)
        offset
    }
    val dex = ByteBuffer.allocate(dataOffset + data.size()).order(ByteOrder.LITTLE_ENDIAN)
    dex.put("dex\n$version\u0000".toByteArray(Charsets.ISO_8859_1))
    dex.putInt(0x28, 0x12345678)
    dex.putInt(0x38, count).putInt(0x3C, stringIdsOffset)
    dex.putInt(0x40, count).putInt(0x44, typeIdsOffset)
    dex.putInt(0x60, classDefTypes.size).putInt(0x64, classDefsOffset)
    stringOffsets.forEachIndexed { index, stringOffset ->
        dex.putInt(stringIdsOffset + Int.SIZE_BYTES * index, stringOffset)
        dex.putInt(typeIdsOffset + Int.SIZE_BYTES * index, index)
    }
    classDefTypes.forEachIndexed { index, typeIndex ->
        dex.putInt(classDefsOffset + CLASS_DEF_SIZE * index, typeIndex)
    }
    dex.position(dataOffset)
    dex.put(data.toByteArray())
    return dex.array()
}

private fun ByteArrayOutputStream.writeUleb128(value: Int) {
    var remaining = value
    while (remaining >= 0x80) {
        write(remaining and 0x7F or 0x80)
        remaining = remaining ushr 7
    }
    write(remaining)
}

private fun String.toModifiedUtf8(): ByteArray {
    val bytes = ByteArrayOutputStream()
    DataOutputStream(bytes).use { it.writeUTF(this) }
    return bytes.toByteArray().copyOfRange(Short.SIZE_BYTES, bytes.size())
}
