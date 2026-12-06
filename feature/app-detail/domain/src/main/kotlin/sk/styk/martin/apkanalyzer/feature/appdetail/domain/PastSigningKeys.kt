package sk.styk.martin.apkanalyzer.feature.appdetail.domain

import sk.styk.martin.apkanalyzer.core.apps.api.signing.AppSigning
import sk.styk.martin.apkanalyzer.core.apps.api.signing.Certificate
import sk.styk.martin.apkanalyzer.core.apps.api.signing.SigningSchemeVersion
import sk.styk.martin.apkanalyzer.core.apps.api.signing.SigningSchemes

class PastSigningKeys(val hybridClassicalCertificates: List<Certificate>, val history: List<Certificate>)

fun AppSigning.pastSigningKeys(signingSchemes: SigningSchemes?): PastSigningKeys {
    val (hybridClassicalCertificates, history) = pastCertificates.reversed().partition { signingSchemes?.isHybridSigner(it) == true }
    return PastSigningKeys(hybridClassicalCertificates = hybridClassicalCertificates, history = history)
}

val List<SigningSchemeVersion>?.hasHybridSignature: Boolean
    get() = this?.contains(SigningSchemeVersion.V3_2) == true
