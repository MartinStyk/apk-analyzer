package sk.styk.martin.apkanalyzer.core.apps.impl.signing

import java.nio.ByteBuffer
import java.nio.ByteOrder

private const val LENGTH_PREFIX_SIZE = 4

internal fun ByteBuffer.readLengthPrefixed(): ByteBuffer? {
    if (remaining() < LENGTH_PREFIX_SIZE) return null
    val length = int
    if (length !in 0..remaining()) return null
    val content = slice().order(ByteOrder.LITTLE_ENDIAN)
    content.limit(length)
    position(position() + length)
    return content
}

internal fun ByteBuffer.remainingBytes(): ByteArray = ByteArray(remaining()).also { get(it) }
