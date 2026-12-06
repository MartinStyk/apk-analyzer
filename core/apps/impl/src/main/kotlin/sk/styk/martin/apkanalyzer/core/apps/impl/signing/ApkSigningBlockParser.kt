package sk.styk.martin.apkanalyzer.core.apps.impl.signing

import sk.styk.martin.apkanalyzer.core.apps.api.signing.SigningSchemeVersion

internal interface ApkSigningBlockParser {
    fun parse(apkPath: String): ApkSigningBlockContents?
}

internal class ApkSigningBlockContents(val schemeBlocks: Map<SigningSchemeVersion, ByteArray>, val sourceStampBlock: ByteArray?) {
    val schemeVersions: Set<SigningSchemeVersion>
        get() = schemeBlocks.keys
}
