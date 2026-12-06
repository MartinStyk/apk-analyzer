package sk.styk.martin.apkanalyzer.core.apps.impl.signing

import io.kotest.matchers.shouldBe
import org.junit.Test
import sk.styk.martin.apkanalyzer.core.apps.api.signing.CertificatePrincipal
import sk.styk.martin.apkanalyzer.core.apps.api.signing.SigningSchemeVersion
import sk.styk.martin.apkanalyzer.core.apps.api.signing.SigningSchemes
import sk.styk.martin.apkanalyzer.core.apps.api.signing.SourceStamp
import sk.styk.martin.apkanalyzer.core.apps.impl.signing.TestApks.HybridSignedStamped
import sk.styk.martin.apkanalyzer.core.common.digest.DigestManager

class ApkSigningBlockAnalyzerImplTest {

    private val digestManager = DigestManager()
    private val analyzer: ApkSigningBlockAnalyzer = ApkSigningBlockAnalyzerImpl(
        ApkSigningBlockParserImpl(),
        SourceStampVerifier(ApkSignatureChecker(), digestManager),
        ApkSignatureChecker(),
        digestManager,
    )

    @Test
    fun `Given an APK with a hybrid signature and a source stamp When detecting Then schemes stamp and confirmed classical hybrid signer are found`() {
        val schemes = analyzer.detectSigningSchemes(HybridSignedStamped)

        schemes shouldBe SigningSchemes(
            versions = listOf(SigningSchemeVersion.V1, SigningSchemeVersion.V2, SigningSchemeVersion.V3, SigningSchemeVersion.V3_2),
            sourceStamp = SourceStamp.Unrecognized(CertificatePrincipal(name = "Hybrid test stamp", organization = "Apk Analyzer test")),
            hybridSignerCertificateHashesSha256 = setOf("e5f2cbcfd921c68a65c78f9ac0fbfa54ac1af1d3102b1c0c6df15d4b82f15777"),
        )
    }
}
