package sk.styk.martin.apkanalyzer.core.apps.api.signing

import sk.styk.martin.apkanalyzer.core.common.model.AppReference

class SigningSchemeRepositoryFake(
    private val schemes: SigningSchemes? = SigningSchemes(
        versions = emptyList(),
        sourceStamp = SourceStamp.Absent,
        hybridSignerCertificateHashesSha256 = emptySet(),
    ),
) : SigningSchemeRepository {
    override suspend fun signingSchemes(reference: AppReference): Result<SigningSchemes?> = Result.success(schemes)
}
