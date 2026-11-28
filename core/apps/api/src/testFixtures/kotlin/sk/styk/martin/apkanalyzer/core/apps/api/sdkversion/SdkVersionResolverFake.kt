package sk.styk.martin.apkanalyzer.core.apps.api.sdkversion

class SdkVersionResolverFake : SdkVersionResolver {
    override fun resolveVersion(sdkVersion: Int?): String? = null
}
