package sk.styk.martin.apkanalyzer.core.apps.impl.signing

import java.io.File

internal object TestApks {
    val HybridSignedStamped: String
        get() = File(checkNotNull(TestApks::class.java.classLoader?.getResource("signing/hybrid-signed-stamped.apk")).toURI()).path
}
