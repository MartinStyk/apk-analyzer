package sk.styk.martin.apkanalyzer.core.apps.impl.signing

import io.kotest.matchers.collections.shouldBeEmpty
import org.junit.Test
import sk.styk.martin.apkanalyzer.core.apps.api.signing.SigningSchemeVersion
import sk.styk.martin.apkanalyzer.core.apps.impl.signing.TestApks.HybridSignedStamped

private const val CHUNKED_SHA256 = 1
private const val CONTENT_DIGEST = "386bfd3f8dd0234054a0b9f416f201157f3260bb8dd61ed06dda3d43b761950c"
private const val OTHER_CONTENT_DIGEST = "0000000000000000000000000000000000000000000000000000000000000000"
private const val CLASSICAL_SIGNER_SIGNED_MIN_SDK = 869

class ApkSignatureCheckerTest {

    private val checker = ApkSignatureChecker()
    private val hybridBlock = checkNotNull(ApkSigningBlockParserImpl().parse(HybridSignedStamped)?.schemeBlocks?.get(SigningSchemeVersion.V3_2))

    @Test
    fun `Given a hybrid signer whose signed data was altered When confirming signers Then no signer is confirmed`() {
        val alteredBlock = hybridBlock.copyOf().also { it[CLASSICAL_SIGNER_SIGNED_MIN_SDK] = 24 }

        val signers = checker.verifiedSignerCertificates(alteredBlock, mapOf(CHUNKED_SHA256 to CONTENT_DIGEST.hexToByteArray()))

        signers.shouldBeEmpty()
    }

    @Test
    fun `Given content other than the one the hybrid signers declare When confirming signers Then no signer is confirmed`() {
        val signers = checker.verifiedSignerCertificates(hybridBlock, mapOf(CHUNKED_SHA256 to OTHER_CONTENT_DIGEST.hexToByteArray()))

        signers.shouldBeEmpty()
    }
}
