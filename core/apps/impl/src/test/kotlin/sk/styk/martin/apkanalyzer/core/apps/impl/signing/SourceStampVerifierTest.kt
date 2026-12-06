package sk.styk.martin.apkanalyzer.core.apps.impl.signing

import io.kotest.matchers.shouldBe
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import sk.styk.martin.apkanalyzer.core.apps.api.signing.CertificatePrincipal
import sk.styk.martin.apkanalyzer.core.apps.api.signing.SigningSchemeVersion
import sk.styk.martin.apkanalyzer.core.apps.api.signing.SourceStamp
import sk.styk.martin.apkanalyzer.core.apps.impl.signing.TestApks.HybridSignedStamped
import sk.styk.martin.apkanalyzer.core.common.digest.DigestManager
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream

private const val CONTENT_DIGEST = "386bfd3f8dd0234054a0b9f416f201157f3260bb8dd61ed06dda3d43b761950c"
private const val OTHER_CONTENT_DIGEST = "0000000000000000000000000000000000000000000000000000000000000000"
private const val STAMP_CERTIFICATE_DIGEST_ENTRY = "stamp-cert-sha256"

class SourceStampVerifierTest {

    @get:Rule
    val temporaryFolder = TemporaryFolder()

    private val verifier = SourceStampVerifier(ApkSignatureChecker(), DigestManager())
    private val signingBlock = checkNotNull(ApkSigningBlockParserImpl().parse(HybridSignedStamped))

    @Test
    fun `Given a stamp made with a key other than Google Play's When verifying Then stamp names its certificate signer`() {
        val stamp = verifier.verify(HybridSignedStamped, signingBlock)

        stamp shouldBe SourceStamp.Unrecognized(CertificatePrincipal(name = "Hybrid test stamp", organization = "Apk Analyzer test"))
    }

    @Test
    fun `Given every APK signature changed after stamping When verifying Then stamp is a mismatch`() {
        val resignedBlock = signingBlock.withSchemeBlocks(signingBlock.schemeBlocks.mapValues { (_, block) -> block.withOtherContentDigest() })

        val stamp = verifier.verify(HybridSignedStamped, resignedBlock)

        stamp shouldBe SourceStamp.Mismatch
    }

    @Test
    fun `Given a key rotation signature for other content When verifying Then stamp is a mismatch`() {
        val rotationBlock = checkNotNull(signingBlock.schemeBlocks[SigningSchemeVersion.V3]).withOtherContentDigest()
        val blockWithRotation = signingBlock.withSchemeBlocks(signingBlock.schemeBlocks + (SigningSchemeVersion.V3_1 to rotationBlock))

        val stamp = verifier.verify(HybridSignedStamped, blockWithRotation)

        stamp shouldBe SourceStamp.Mismatch
    }

    @Test
    fun `Given only the hybrid signature is kept When verifying Then stamp is a mismatch`() {
        val hybridOnlyBlock = signingBlock.withSchemeBlocks(signingBlock.schemeBlocks.filterKeys { it == SigningSchemeVersion.V3_2 })

        val stamp = verifier.verify(HybridSignedStamped, hybridOnlyBlock)

        stamp shouldBe SourceStamp.Mismatch
    }

    @Test
    fun `Given a stamp that covers none of the APK signatures When verifying Then stamp is a mismatch`() {
        val apkWithoutCoveredSignatures = aZip(STAMP_CERTIFICATE_DIGEST_ENTRY to HybridSignedStamped.entryBytes(STAMP_CERTIFICATE_DIGEST_ENTRY))

        val stamp = verifier.verify(apkWithoutCoveredSignatures, signingBlock.withSchemeBlocks(emptyMap()))

        stamp shouldBe SourceStamp.Mismatch
    }

    private fun aZip(vararg entries: Pair<String, ByteArray>): String = temporaryFolder.newFile().also { file ->
        ZipOutputStream(file.outputStream()).use { zip ->
            entries.forEach { (name, content) ->
                zip.putNextEntry(ZipEntry(name))
                zip.write(content)
                zip.closeEntry()
            }
        }
    }.path
}

private fun ApkSigningBlockContents.withSchemeBlocks(schemeBlocks: Map<SigningSchemeVersion, ByteArray>) =
    ApkSigningBlockContents(schemeBlocks = schemeBlocks, sourceStampBlock = sourceStampBlock)

private fun String.entryBytes(name: String): ByteArray = ZipFile(this).use { zip -> zip.getInputStream(zip.getEntry(name)).readBytes() }

private fun ByteArray.withOtherContentDigest(): ByteArray {
    val target = CONTENT_DIGEST.hexToByteArray()
    val replacement = OTHER_CONTENT_DIGEST.hexToByteArray()
    val bytes = copyOf()
    for (start in 0..bytes.size - target.size) {
        if (bytes.copyOfRange(start, start + target.size).contentEquals(target)) replacement.copyInto(bytes, start)
    }
    return bytes
}
