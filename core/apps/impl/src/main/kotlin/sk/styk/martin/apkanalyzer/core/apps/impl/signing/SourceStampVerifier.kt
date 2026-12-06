package sk.styk.martin.apkanalyzer.core.apps.impl.signing

import sk.styk.martin.apkanalyzer.core.apps.api.signing.SigningSchemeVersion
import sk.styk.martin.apkanalyzer.core.apps.api.signing.SourceStamp
import sk.styk.martin.apkanalyzer.core.common.digest.DigestManager
import sk.styk.martin.apkanalyzer.core.common.logger.Logger
import sk.styk.martin.apkanalyzer.core.common.model.AppSize
import sk.styk.martin.apkanalyzer.core.common.model.bytes
import sk.styk.martin.apkanalyzer.core.common.model.megabytes
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.GeneralSecurityException
import java.security.MessageDigest
import java.security.cert.CertificateFactory
import java.security.cert.X509Certificate
import java.util.zip.ZipFile
import javax.inject.Inject

private const val TAG = "SourceStampVerifier"
private const val STAMP_CERTIFICATE_DIGEST_ENTRY = "stamp-cert-sha256"
private const val JAR_MANIFEST_ENTRY = "META-INF/MANIFEST.MF"
private const val GOOGLE_PLAY_STAMP_CERTIFICATE_SHA256 = "3257d599a49d2c961a471ca9843f59d341a405884583fc087df4237b733bbd6d"
private val MAX_STAMP_CERTIFICATE_DIGEST_SIZE = 32.bytes
private val MAX_JAR_MANIFEST_SIZE = 8.megabytes

private const val SCHEME_JAR = 1
private const val SCHEME_V2 = 2
private const val SCHEME_V3 = 3
private const val CONTENT_DIGEST_SHA256 = 4

private class StampEntries(val certificateDigest: ByteArray?, val jarManifest: ByteArray?)

private class StampCertificate(val encoded: ByteArray, val certificate: X509Certificate)

internal class SourceStampVerifier @Inject constructor(private val signatureChecker: ApkSignatureChecker, private val digestManager: DigestManager) {

    fun verify(apkPath: String, signingBlock: ApkSigningBlockContents): SourceStamp {
        val stampBlock = signingBlock.sourceStampBlock ?: return SourceStamp.Absent
        val entries = try {
            ZipFile(apkPath).use { zip ->
                StampEntries(
                    zip.bytesOf(STAMP_CERTIFICATE_DIGEST_ENTRY, MAX_STAMP_CERTIFICATE_DIGEST_SIZE),
                    zip.bytesOf(JAR_MANIFEST_ENTRY, MAX_JAR_MANIFEST_SIZE),
                )
            }
        } catch (exception: IOException) {
            Logger.w(TAG, exception, "Source stamp entries could not be read")
            return SourceStamp.Mismatch
        }
        val expectedCertificateDigest = entries.certificateDigest ?: return SourceStamp.Absent
        val stampCertificate = try {
            signedSchemeDigests(signingBlock, entries.jarManifest)?.let { schemeDigests ->
                verifiedStampCertificate(stampBlock.asLittleEndianBuffer(), expectedCertificateDigest, schemeDigests)
            }
        } catch (exception: GeneralSecurityException) {
            Logger.w(TAG, exception, "Source stamp signature could not be checked")
            null
        }
        return when {
            stampCertificate == null -> SourceStamp.Mismatch
            digestManager.sha256Digest(stampCertificate.encoded) == GOOGLE_PLAY_STAMP_CERTIFICATE_SHA256 -> SourceStamp.GooglePlay
            else -> SourceStamp.Unrecognized(stampCertificate.certificate.subjectX500Principal.toCertificatePrincipal())
        }
    }

    private fun verifiedStampCertificate(
        stampBlock: ByteBuffer,
        expectedCertificateDigest: ByteArray,
        schemeDigests: Map<Int, ByteArray>,
    ): StampCertificate? {
        val stampData = stampBlock.readLengthPrefixed() ?: return null
        val encoded = stampData.readLengthPrefixed()?.remainingBytes() ?: return null
        if (!sha256(encoded).contentEquals(expectedCertificateDigest)) return null
        val certificate = CertificateFactory.getInstance("X.509").generateCertificate(ByteArrayInputStream(encoded)) as? X509Certificate ?: return null
        val signaturesByScheme = stampData.readLengthPrefixed()?.readSignaturesByScheme() ?: return null
        val areSchemesSigned = schemeDigests.isNotEmpty() &&
            schemeDigests.all { (scheme, digests) ->
                signaturesByScheme[scheme]?.let { signatureChecker.verifyStrongestSignature(it, digests, certificate.publicKey) } == true
            }
        val areAttributesSigned = !stampData.hasRemaining() || verifyAttributes(stampData, certificate)
        return StampCertificate(encoded, certificate).takeIf { areSchemesSigned && areAttributesSigned }
    }

    private fun ByteBuffer.readSignaturesByScheme(): Map<Int, ByteBuffer>? {
        val signaturesByScheme = mutableMapOf<Int, ByteBuffer>()
        while (hasRemaining()) {
            val scheme = readLengthPrefixed()?.takeIf { it.remaining() >= Int.SIZE_BYTES } ?: return null
            val schemeId = scheme.int
            signaturesByScheme[schemeId] = scheme.readLengthPrefixed() ?: return null
        }
        return signaturesByScheme
    }

    private fun verifyAttributes(stampData: ByteBuffer, certificate: X509Certificate): Boolean {
        val attributes = stampData.readLengthPrefixed()?.remainingBytes()
        val signatures = stampData.readLengthPrefixed()
        return attributes != null && signatures != null && signatureChecker.verifyStrongestSignature(signatures, attributes, certificate.publicKey)
    }

    private fun signedSchemeDigests(signingBlock: ApkSigningBlockContents, jarManifest: ByteArray?): Map<Int, ByteArray>? {
        signatureChecker.agreedContentDigests(signingBlock.schemeBlocks.values) ?: return null
        val v3Digests = signingBlock.schemeBlocks[SigningSchemeVersion.V3]?.let { signatureChecker.declaredContentDigests(it) ?: return null }
        val v2Digests = signingBlock.schemeBlocks[SigningSchemeVersion.V2]?.let { signatureChecker.declaredContentDigests(it) ?: return null }
        val isAnchoredToContent = v3Digests != null || v2Digests != null || signingBlock.schemeBlocks.isEmpty()
        val jarDigests = jarManifest?.let { mapOf(CONTENT_DIGEST_SHA256 to sha256(it)) }
        return listOfNotNull(
            v3Digests?.let { SCHEME_V3 to it },
            v2Digests?.let { SCHEME_V2 to it },
            jarDigests?.let { SCHEME_JAR to it },
        ).associate { (scheme, digests) -> scheme to encode(digests) }.takeIf { isAnchoredToContent }
    }

    private fun encode(digestsByAlgorithm: Map<Int, ByteArray>): ByteArray {
        val sorted = digestsByAlgorithm.toSortedMap()
        val encoded = ByteBuffer.allocate(sorted.values.sumOf { 3 * Int.SIZE_BYTES + it.size }).order(ByteOrder.LITTLE_ENDIAN)
        sorted.forEach { (algorithm, digest) ->
            encoded.putInt(2 * Int.SIZE_BYTES + digest.size).putInt(algorithm).putInt(digest.size).put(digest)
        }
        return encoded.array()
    }

    private fun sha256(input: ByteArray): ByteArray = MessageDigest.getInstance("SHA-256").digest(input)

    private fun ByteArray.asLittleEndianBuffer(): ByteBuffer = ByteBuffer.wrap(this).order(ByteOrder.LITTLE_ENDIAN)

    private fun ZipFile.bytesOf(entryName: String, maxSize: AppSize): ByteArray? = getEntry(entryName)?.let { entry ->
        getInputStream(entry).use { input ->
            val output = ByteArrayOutputStream()
            val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
            var read = input.read(buffer)
            while (read != -1) {
                if (output.size() + read > maxSize.bytes) throw IOException("$entryName is larger than ${maxSize.bytes} bytes")
                output.write(buffer, 0, read)
                read = input.read(buffer)
            }
            output.toByteArray()
        }
    }
}
