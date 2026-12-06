package sk.styk.martin.apkanalyzer.core.apps.impl.signing

import sk.styk.martin.apkanalyzer.core.apps.api.signing.SigningSchemes

internal interface ApkSigningBlockAnalyzer {
    fun detectSigningSchemes(apkPath: String): SigningSchemes?
}
