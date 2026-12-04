package sk.styk.martin.apkanalyzer.core.trackers.impl

import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import sk.styk.martin.apkanalyzer.core.common.model.bytes
import sk.styk.martin.apkanalyzer.core.common.model.megabytes
import java.io.DataInputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import javax.inject.Inject

private val dexEntryName = Regex("""classes\d*\.dex""")
private val supportedDexVersions = 35..40
private val maxDexSize = 64.megabytes
private const val DEX_MAGIC_PREFIX = "dex\n"
private const val DEX_MAGIC_SIZE = 8
private const val DEX_HEADER_SIZE = 0x70
private const val ENDIAN_TAG_OFFSET = 0x28
private const val LITTLE_ENDIAN_TAG = 0x12345678
private const val STRING_IDS_OFFSET = 0x38
private const val TYPE_IDS_OFFSET = 0x40
private const val CLASS_DEFS_OFFSET = 0x60
private const val ID_ITEM_SIZE = 4
private const val CLASS_DEF_ITEM_SIZE = 32
private const val UNSIGNED_INT_MASK = 0xFFFFFFFFL
private const val BYTE_MASK = 0xFF
private const val ULEB128_CONTINUATION = 0x80
private const val MUTF8_SINGLE_BYTE_LIMIT = 0x80
private const val MUTF8_TWO_BYTE_MASK = 0xE0
private const val MUTF8_TWO_BYTE_LEAD = 0xC0
private const val MUTF8_THREE_BYTE_MASK = 0xF0
private const val MUTF8_THREE_BYTE_LEAD = 0xE0
private const val MUTF8_CONTINUATION_MASK = 0xC0
private const val MUTF8_CONTINUATION_LEAD = 0x80
private const val MUTF8_PAYLOAD_MASK = 0x3F
private const val MUTF8_TWO_BYTE_PAYLOAD = 0x1F
private const val MUTF8_THREE_BYTE_PAYLOAD = 0x0F
private const val MUTF8_PAYLOAD_BITS = 6

internal class ApkClassNameReader @Inject constructor() {

    suspend fun forEachClassName(apkPath: String, action: (String) -> Unit) {
        ZipFile(apkPath).use { zip ->
            zip.entries().asSequence()
                .filter { dexEntryName.matches(it.name) }
                .forEach { entry ->
                    currentCoroutineContext().ensureActive()
                    DexFile(zip.readDex(entry)).forEachClassName(action)
                }
        }
    }
}

private fun ZipFile.readDex(entry: ZipEntry): ByteArray {
    val size = entry.size.bytes
    require(size >= DEX_HEADER_SIZE.bytes && size <= maxDexSize) { "${entry.name} has an unexpected size of $size" }
    val dex = ByteArray(size.bytes.toInt())
    DataInputStream(getInputStream(entry)).use { it.readFully(dex) }
    return dex
}

private class DexFile(bytes: ByteArray) {

    private val buffer = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)

    init {
        val version = requireNotNull(bytes.dexVersion()) { "Not a DEX file" }
        require(version in supportedDexVersions) { "Unsupported DEX version $version" }
        require(buffer.getInt(ENDIAN_TAG_OFFSET) == LITTLE_ENDIAN_TAG) { "Unsupported DEX byte order" }
    }

    private val stringIds = table(STRING_IDS_OFFSET, ID_ITEM_SIZE)
    private val typeIds = table(TYPE_IDS_OFFSET, ID_ITEM_SIZE)
    private val classDefs = table(CLASS_DEFS_OFFSET, CLASS_DEF_ITEM_SIZE)

    suspend fun forEachClassName(action: (String) -> Unit) {
        var decodedLength = 0L
        for (classIndex in 0 until classDefs.count) {
            currentCoroutineContext().ensureActive()
            val typeIndex = buffer.unsignedInt(classDefs.itemOffset(classIndex))
            val stringIndex = buffer.unsignedInt(typeIds.itemOffset(typeIndex))
            val descriptor = readString(buffer.unsignedInt(stringIds.itemOffset(stringIndex)))
            decodedLength += descriptor.length
            require(decodedLength <= buffer.limit()) { "DEX class names are longer in total than the file, so they repeat" }
            action(descriptor.toClassName())
        }
    }

    private fun table(headerOffset: Int, itemSize: Int): DexTable {
        val count = buffer.unsignedInt(headerOffset)
        val offset = buffer.unsignedInt(headerOffset + Int.SIZE_BYTES)
        require(offset + count * itemSize <= buffer.limit()) { "DEX table at $offset with $count items exceeds the file" }
        return DexTable(offset, count, itemSize)
    }

    private fun readString(dataOffset: Long): String {
        require(dataOffset < buffer.limit()) { "DEX string at $dataOffset is outside the file" }
        var position = buffer.skipUleb128(dataOffset.toInt())
        val text = StringBuilder()
        var lead = buffer.byteAt(position++)
        while (lead != 0) {
            val char = when {
                lead < MUTF8_SINGLE_BYTE_LIMIT -> lead

                lead and MUTF8_TWO_BYTE_MASK == MUTF8_TWO_BYTE_LEAD -> {
                    val last = buffer.payloadAt(position++)
                    (lead and MUTF8_TWO_BYTE_PAYLOAD) shl MUTF8_PAYLOAD_BITS or last
                }

                lead and MUTF8_THREE_BYTE_MASK == MUTF8_THREE_BYTE_LEAD -> {
                    val middle = buffer.payloadAt(position++)
                    val last = buffer.payloadAt(position++)
                    (lead and MUTF8_THREE_BYTE_PAYLOAD) shl (2 * MUTF8_PAYLOAD_BITS) or (middle shl MUTF8_PAYLOAD_BITS) or last
                }

                else -> error("Invalid MUTF-8 in DEX string at $dataOffset")
            }
            text.append(char.toChar())
            lead = buffer.byteAt(position++)
        }
        return text.toString()
    }
}

private class DexTable(
    private val offset: Long,
    val count: Long,
    private val itemSize: Int,
) {
    fun itemOffset(index: Long): Int {
        require(index in 0 until count) { "DEX index $index is outside a table of $count items" }
        return (offset + index * itemSize).toInt()
    }
}

private fun ByteArray.dexVersion(): Int? {
    if (size < DEX_HEADER_SIZE) return null
    val magic = String(this, 0, DEX_MAGIC_SIZE, Charsets.ISO_8859_1)
    if (!magic.startsWith(DEX_MAGIC_PREFIX) || magic.last() != Char(0)) return null
    return magic.substring(DEX_MAGIC_PREFIX.length, DEX_MAGIC_SIZE - 1).toIntOrNull()
}

private fun ByteBuffer.unsignedInt(position: Int): Long = getInt(position).toLong() and UNSIGNED_INT_MASK

private fun ByteBuffer.byteAt(position: Int): Int = get(position).toInt() and BYTE_MASK

private fun ByteBuffer.skipUleb128(start: Int): Int {
    var position = start
    while (byteAt(position) and ULEB128_CONTINUATION != 0) position++
    return position + 1
}

private fun ByteBuffer.payloadAt(position: Int): Int {
    val byte = byteAt(position)
    require(byte and MUTF8_CONTINUATION_MASK == MUTF8_CONTINUATION_LEAD) { "Invalid MUTF-8 continuation byte at $position" }
    return byte and MUTF8_PAYLOAD_MASK
}

private fun String.toClassName(): String {
    require(length > 2 && first() == 'L' && last() == ';') { "Unexpected class descriptor $this" }
    return substring(1, length - 1).replace('/', '.')
}
