package sk.styk.martin.apkanalyzer.core.apps.impl.signing

import android.content.pm.PackageInfo
import android.content.pm.Signature
import sk.styk.martin.apkanalyzer.core.apps.api.signing.AppSigning
import sk.styk.martin.apkanalyzer.core.apps.api.signing.Certificate
import sk.styk.martin.apkanalyzer.core.apps.api.signing.resolveCertificateTrustLevel
import sk.styk.martin.apkanalyzer.core.common.digest.DigestManager
import sk.styk.martin.apkanalyzer.core.common.logger.Logger
import java.io.ByteArrayInputStream
import java.math.BigInteger
import java.security.GeneralSecurityException
import java.security.cert.CertificateFactory
import java.security.cert.X509Certificate
import java.util.Locale
import javax.inject.Inject

private const val TAG = "CertificateExtractorImpl"

internal class CertificateExtractorImpl @Inject constructor(private val digestManager: DigestManager) : CertificateExtractor {

    override fun getAppSigning(packageInfo: PackageInfo): AppSigning {
        val signingInfo = packageInfo.signingInfo ?: return AppSigning()
        val hasMultipleSigners = signingInfo.hasMultipleSigners()
        val currentSignatures = signingInfo.apkContentsSigners.orEmpty()
        val pastSignatures = if (hasMultipleSigners) {
            emptyList()
        } else {
            val currentSignerSet = currentSignatures.toSet()
            signingInfo.signingCertificateHistory.orEmpty().filterNot(currentSignerSet::contains)
        }

        return AppSigning(
            currentCertificates = currentSignatures.toList().toCertificates(packageInfo.packageName),
            pastCertificates = pastSignatures.toCertificates(packageInfo.packageName),
            hasMultipleSigners = hasMultipleSigners,
        )
    }

    private fun List<Signature>.toCertificates(packageName: String) = mapNotNull { signature ->
        runCatching { signature.toCertificateData() }
            .onFailure { Logger.w(TAG, it, "Could not parse certificate for $packageName") }
            .getOrNull()
    }

    private fun Signature.toCertificateData(): Certificate {
        val certificate = ByteArrayInputStream(toByteArray()).use { stream ->
            CertificateFactory.getInstance("X509").generateCertificate(stream) as X509Certificate
        }
        val publicKey = certificate.publicKey.encoded
        val issuer = certificate.issuerX500Principal.toCertificatePrincipal()

        return Certificate(
            signAlgorithm = certificate.sigAlgName,
            certificateHashMd5 = digestManager.md5Digest(certificate.encoded),
            certificateHashSha1 = digestManager.sha1Digest(certificate.encoded),
            certificateHashSha256 = digestManager.sha256Digest(certificate.encoded),
            publicKeyMd5 = digestManager.md5Digest(publicKey),
            publicKeySha1 = digestManager.sha1Digest(publicKey),
            publicKeySha256 = digestManager.sha256Digest(publicKey),
            validFrom = certificate.notBefore.toInstant(),
            validUntil = certificate.notAfter.toInstant(),
            serialNumber = certificate.serialNumber.toColonSeparatedHex(),
            issuer = issuer,
            subject = certificate.subjectX500Principal.toCertificatePrincipal(),
            trustLevel = resolveCertificateTrustLevel(issuer),
            isSelfSigned = certificate.isSelfSigned(),
        )
    }

    private fun X509Certificate.isSelfSigned(): Boolean {
        if (issuerX500Principal != subjectX500Principal) return false
        return try {
            verify(publicKey)
            true
        } catch (_: GeneralSecurityException) {
            false
        }
    }

    private fun BigInteger.toColonSeparatedHex(): String {
        val hex = toString(16).uppercase(Locale.ROOT).let { if (it.length % 2 == 0) it else "0$it" }
        return hex.chunked(2).joinToString(":")
    }
}
