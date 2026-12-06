package sk.styk.martin.apkanalyzer.core.apps.impl.signing

import sk.styk.martin.apkanalyzer.core.apps.api.signing.CertificatePrincipal
import java.util.Locale
import javax.security.auth.x500.X500Principal

private val relativeNameRegex = Regex("""(?:[^\\,]++|\\.)++""")
private val attributeTypeAndValueRegex = Regex("""(?:[^\\+]++|\\.)++""")
private val escapedCharRegex = Regex("""\\(.)""")

internal fun X500Principal.toCertificatePrincipal(): CertificatePrincipal {
    val fields = name.toDistinguishedNameFields()
    return CertificatePrincipal(
        name = fields["CN"],
        organization = fields["O"],
        country = fields["C"],
    )
}

private fun String.toDistinguishedNameFields(): Map<String, String> {
    val fields = mutableMapOf<String, String>()
    for (relativeName in relativeNameRegex.findAll(this)) {
        for (attributeTypeAndValue in attributeTypeAndValueRegex.findAll(relativeName.value)) {
            val (type, value) = attributeTypeAndValue.value.split('=', limit = 2).takeIf { it.size == 2 } ?: continue
            fields.putIfAbsent(type.trim().uppercase(Locale.ROOT), value.unescapeDnValue())
        }
    }
    return fields
}

private fun String.unescapeDnValue(): String = escapedCharRegex.replace(this) { it.groupValues[1] }.trim()
