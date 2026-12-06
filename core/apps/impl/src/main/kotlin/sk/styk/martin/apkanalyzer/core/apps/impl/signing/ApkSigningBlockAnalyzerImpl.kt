package sk.styk.martin.apkanalyzer.core.apps.impl.signing

import sk.styk.martin.apkanalyzer.core.apps.api.signing.SigningSchemeVersion
import sk.styk.martin.apkanalyzer.core.apps.api.signing.SigningSchemes
import sk.styk.martin.apkanalyzer.core.common.digest.DigestManager
import sk.styk.martin.apkanalyzer.core.common.logger.Logger
import java.util.jar.JarFile
import javax.inject.Inject

private const val TAG = "ApkSigningBlockAnalyzerImpl"
private const val ANDROID_MANIFEST_ENTRY = "AndroidManifest.xml"

internal class ApkSigningBlockAnalyzerImpl @Inject constructor(
    private val signingBlockParser: ApkSigningBlockParser,
    private val sourceStampVerifier: SourceStampVerifier,
    private val signatureChecker: ApkSignatureChecker,
    private val digestManager: DigestManager,
) : ApkSigningBlockAnalyzer {

    override fun detectSigningSchemes(apkPath: String): SigningSchemes? = runCatching {
        val signingBlock = signingBlockParser.parse(apkPath) ?: return null
        val versions = buildSet {
            if (hasVerifiedJarSignature(apkPath)) add(SigningSchemeVersion.V1)
            addAll(signingBlock.schemeVersions)
        }
            .takeIf { it.isNotEmpty() }
            ?.sorted()
            ?: return null
        SigningSchemes(
            versions = versions,
            sourceStamp = sourceStampVerifier.verify(apkPath, signingBlock),
            hybridSignerCertificateHashesSha256 = verifiedHybridSignerHashes(signingBlock),
        )
    }.onFailure {
        Logger.w(TAG, it, "Could not determine APK signing schemes")
    }.getOrNull()

    private fun verifiedHybridSignerHashes(signingBlock: ApkSigningBlockContents): Set<String> {
        val hybridBlock = signingBlock.schemeBlocks[SigningSchemeVersion.V3_2] ?: return emptySet()
        val contentDigests = signatureChecker.agreedContentDigests(signingBlock.schemeBlocks.values) ?: return emptySet()
        return signatureChecker.verifiedSignerCertificates(hybridBlock, contentDigests).mapTo(mutableSetOf(), digestManager::sha256Digest)
    }

    private fun hasVerifiedJarSignature(apkPath: String): Boolean = JarFile(apkPath, true).use { jarFile ->
        val manifestEntry = jarFile.getJarEntry(ANDROID_MANIFEST_ENTRY) ?: return@use false
        jarFile.getInputStream(manifestEntry).use { input ->
            val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
            var readCount: Int
            do {
                readCount = input.read(buffer)
            } while (readCount != -1)
        }
        manifestEntry.certificates?.isNotEmpty() == true
    }
}
