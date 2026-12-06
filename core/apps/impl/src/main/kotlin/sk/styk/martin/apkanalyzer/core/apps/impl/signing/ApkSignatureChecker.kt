package sk.styk.martin.apkanalyzer.core.apps.impl.signing

import sk.styk.martin.apkanalyzer.core.common.logger.Logger
import java.io.ByteArrayInputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.GeneralSecurityException
import java.security.PublicKey
import java.security.Signature
import java.security.cert.CertificateFactory
import java.security.cert.X509Certificate
import java.security.spec.AlgorithmParameterSpec
import java.security.spec.MGF1ParameterSpec
import java.security.spec.PSSParameterSpec
import javax.inject.Inject

private const val TAG = "ApkSignatureChecker"

private const val CONTENT_DIGEST_CHUNKED_SHA256 = 1
private const val CONTENT_DIGEST_CHUNKED_SHA512 = 2
private const val CONTENT_DIGEST_VERITY_CHUNKED_SHA256 = 3

private val contentDigestsByStrength = listOf(CONTENT_DIGEST_CHUNKED_SHA256, CONTENT_DIGEST_VERITY_CHUNKED_SHA256, CONTENT_DIGEST_CHUNKED_SHA512)

private class SignatureAlgorithm(
    val contentDigest: Int,
    val jcaName: String,
    val parameters: AlgorithmParameterSpec? = null,
) {
    val strength: Int
        get() = contentDigestsByStrength.indexOf(contentDigest)
}

private val signatureAlgorithms = mapOf(
    0x0101 to SignatureAlgorithm(
        CONTENT_DIGEST_CHUNKED_SHA256,
        "SHA256withRSA/PSS",
        PSSParameterSpec("SHA-256", "MGF1", MGF1ParameterSpec.SHA256, 256 / 8, 1),
    ),
    0x0102 to SignatureAlgorithm(
        CONTENT_DIGEST_CHUNKED_SHA512,
        "SHA512withRSA/PSS",
        PSSParameterSpec("SHA-512", "MGF1", MGF1ParameterSpec.SHA512, 512 / 8, 1),
    ),
    0x0103 to SignatureAlgorithm(CONTENT_DIGEST_CHUNKED_SHA256, "SHA256withRSA"),
    0x0104 to SignatureAlgorithm(CONTENT_DIGEST_CHUNKED_SHA512, "SHA512withRSA"),
    0x0201 to SignatureAlgorithm(CONTENT_DIGEST_CHUNKED_SHA256, "SHA256withECDSA"),
    0x0202 to SignatureAlgorithm(CONTENT_DIGEST_CHUNKED_SHA512, "SHA512withECDSA"),
    0x0301 to SignatureAlgorithm(CONTENT_DIGEST_CHUNKED_SHA256, "SHA256withDSA"),
    0x0421 to SignatureAlgorithm(CONTENT_DIGEST_VERITY_CHUNKED_SHA256, "SHA256withRSA"),
    0x0423 to SignatureAlgorithm(CONTENT_DIGEST_VERITY_CHUNKED_SHA256, "SHA256withECDSA"),
    0x0425 to SignatureAlgorithm(CONTENT_DIGEST_VERITY_CHUNKED_SHA256, "SHA256withDSA"),
)

private class DigestRecord(val contentDigest: Int?, val digest: ByteArray)

internal class ApkSignatureChecker @Inject constructor() {

    fun declaredContentDigests(schemeBlock: ByteArray): Map<Int, ByteArray>? {
        val records = readDigestRecords(schemeBlock) ?: return null
        return if (records.any { it.contentDigest == null }) null else records.agreedDigests()
    }

    fun agreedContentDigests(schemeBlocks: Collection<ByteArray>): Map<Int, ByteArray>? {
        val records = schemeBlocks.flatMap { readDigestRecords(it) ?: return null }
        return records.agreedDigests()
    }

    fun verifiedSignerCertificates(schemeBlock: ByteArray, contentDigests: Map<Int, ByteArray>): List<ByteArray> {
        val signers = schemeBlock.asLittleEndianBuffer().readLengthPrefixed() ?: return emptyList()
        val certificates = mutableListOf<ByteArray>()
        while (signers.hasRemaining()) {
            val signer = signers.readLengthPrefixed() ?: return emptyList()
            verifiedSignerCertificate(signer, contentDigests)?.let(certificates::add)
        }
        return certificates
    }

    fun verifyStrongestSignature(
        signatures: ByteBuffer,
        data: ByteArray,
        publicKey: PublicKey,
    ): Boolean {
        val (algorithm, signature) = signatures.strongestSignature() ?: return false
        return Signature.getInstance(algorithm.jcaName).run {
            initVerify(publicKey)
            algorithm.parameters?.let(::setParameter)
            update(data)
            verify(signature)
        }
    }

    private fun verifiedSignerCertificate(signer: ByteBuffer, contentDigests: Map<Int, ByteArray>): ByteArray? {
        val signedData = signer.readLengthPrefixed() ?: return null
        val signedBytes = signedData.duplicate().remainingBytes()
        val declaredDigests = signedData.readLengthPrefixed()?.readDigestList() ?: return null
        val certificate = signedData.readLengthPrefixed()?.readLengthPrefixed()?.remainingBytes() ?: return null
        if (signer.remaining() < 2 * Int.SIZE_BYTES) return null
        signer.position(signer.position() + 2 * Int.SIZE_BYTES)
        val signatures = signer.readLengthPrefixed() ?: return null
        val matchesContent = declaredDigests.any { it.contentDigest != null } &&
            declaredDigests.all { record -> record.contentDigest == null || contentDigests[record.contentDigest]?.contentEquals(record.digest) == true }
        return certificate.takeIf { matchesContent && isSignedBy(certificate, signatures, signedBytes) }
    }

    private fun isSignedBy(
        certificate: ByteArray,
        signatures: ByteBuffer,
        signedBytes: ByteArray,
    ): Boolean = try {
        val publicKey = (CertificateFactory.getInstance("X.509").generateCertificate(ByteArrayInputStream(certificate)) as? X509Certificate)?.publicKey
        publicKey != null && verifyStrongestSignature(signatures, signedBytes, publicKey)
    } catch (exception: GeneralSecurityException) {
        Logger.w(TAG, exception, "Signer signature could not be checked")
        false
    }

    private fun ByteBuffer.strongestSignature(): Pair<SignatureAlgorithm, ByteArray>? {
        var strongest: Pair<SignatureAlgorithm, ByteArray>? = null
        while (hasRemaining()) {
            val record = readLengthPrefixed()?.takeIf { it.remaining() >= 2 * Int.SIZE_BYTES } ?: return null
            val algorithm = signatureAlgorithms[record.int] ?: continue
            if (strongest == null || algorithm.strength > strongest.first.strength) {
                strongest = algorithm to (record.readLengthPrefixed()?.remainingBytes() ?: return null)
            }
        }
        return strongest
    }

    private fun readDigestRecords(schemeBlock: ByteArray): List<DigestRecord>? {
        val signers = schemeBlock.asLittleEndianBuffer().readLengthPrefixed() ?: return null
        val records = mutableListOf<DigestRecord>()
        while (signers.hasRemaining()) {
            records += signers.readLengthPrefixed()?.readLengthPrefixed()?.readLengthPrefixed()?.readDigestList() ?: return null
        }
        return records
    }

    private fun ByteBuffer.readDigestList(): List<DigestRecord>? {
        val records = mutableListOf<DigestRecord>()
        while (hasRemaining()) {
            val record = readLengthPrefixed()?.takeIf { it.remaining() >= Int.SIZE_BYTES } ?: return null
            val contentDigest = signatureAlgorithms[record.int]?.contentDigest
            records += DigestRecord(contentDigest, record.readLengthPrefixed()?.remainingBytes() ?: return null)
        }
        return records
    }

    private fun List<DigestRecord>.agreedDigests(): Map<Int, ByteArray>? {
        val agreed = mutableMapOf<Int, ByteArray>()
        for (record in this) {
            val contentDigest = record.contentDigest ?: continue
            val previous = agreed.putIfAbsent(contentDigest, record.digest)
            if (previous != null && !previous.contentEquals(record.digest)) return null
        }
        return agreed
    }

    private fun ByteArray.asLittleEndianBuffer(): ByteBuffer = ByteBuffer.wrap(this).order(ByteOrder.LITTLE_ENDIAN)
}
