package sk.styk.martin.apkanalyzer.core.apps.api.signing

import sk.styk.martin.apkanalyzer.core.common.model.AppReference

interface SigningSchemeRepository {
    suspend fun signingSchemes(reference: AppReference): Result<SigningSchemes?>
}

data class SigningSchemes(
    val versions: List<SigningSchemeVersion>,
    val sourceStamp: SourceStamp,
    val hybridSignerCertificateHashesSha256: Set<String>,
) {
    fun isHybridSigner(certificate: Certificate): Boolean = certificate.certificateHashSha256 in hybridSignerCertificateHashesSha256
}

sealed interface SourceStamp {
    data object Absent : SourceStamp

    data object GooglePlay : SourceStamp

    data class Unrecognized(val signer: CertificatePrincipal) : SourceStamp

    data object Mismatch : SourceStamp
}
