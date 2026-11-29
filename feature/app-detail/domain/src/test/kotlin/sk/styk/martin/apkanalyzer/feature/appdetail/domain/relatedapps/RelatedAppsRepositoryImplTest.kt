package sk.styk.martin.apkanalyzer.feature.appdetail.domain.relatedapps

import io.kotest.matchers.shouldBe
import kotlinx.coroutines.async
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import sk.styk.martin.apkanalyzer.core.appindex.api.AppIndexRepositoryFake
import sk.styk.martin.apkanalyzer.core.appindex.api.model.AppAttributeIndex
import sk.styk.martin.apkanalyzer.core.appindex.api.model.AppIndexStatus
import sk.styk.martin.apkanalyzer.core.apps.api.InstalledAppsRepositoryFake
import sk.styk.martin.apkanalyzer.core.apps.api.model.Detail.WhatsApp
import sk.styk.martin.apkanalyzer.core.apps.api.model.anApp
import sk.styk.martin.apkanalyzer.core.apps.api.signing.AppSigning
import sk.styk.martin.apkanalyzer.core.apps.api.signing.WhatsAppCertificate
import sk.styk.martin.apkanalyzer.core.common.coroutines.TestDispatcherProvider
import sk.styk.martin.apkanalyzer.core.common.model.PackageName
import sk.styk.martin.apkanalyzer.feature.appdetail.api.AppDetailInput
import java.time.Instant

class RelatedAppsRepositoryImplTest {
    @get:Rule
    val dispatcherProvider = TestDispatcherProvider()

    private val index = AppIndexRepositoryFake(AppIndexStatus.Loading)
    private val apps = InstalledAppsRepositoryFake()
    private val repository = RelatedAppsRepositoryImpl(index, apps, dispatcherProvider)

    @Test
    fun `Given shared identity peers When resolving Then self duplicates and missing apps are excluded`() = runTest {
        apps += anApp("Zulu", "com.example.zulu")
        apps += anApp("Alpha", "com.example.alpha")
        apps += anApp("Self", WhatsApp.info.packageName.value)
        index += AppAttributeIndex(
            sharedUserId = mapOf(
                "shared.identity" to listOf(
                    WhatsApp.info.packageName,
                    PackageName("com.example.zulu"),
                    PackageName("com.example.alpha"),
                    PackageName("com.example.alpha"),
                    PackageName("com.example.removed"),
                ),
            ),
        )
        val detail = WhatsApp.copy(info = WhatsApp.info.copy(sharedUserId = "shared.identity"))

        val related = repository.relatedApps(AppDetailInput.InstalledPackage(WhatsApp.info.packageName.value), detail)

        related.getOrThrow() shouldBe RelatedApps(
            sharedUserIdApps = listOf(
                RelatedApp(PackageName("com.example.alpha"), "Alpha"),
                RelatedApp(PackageName("com.example.zulu"), "Zulu"),
            ),
            certificateApps = mapOf(WhatsAppCertificate.certificateHashSha256 to emptyList()),
        )
    }

    @Test
    fun `Given multiple current signers When resolving Then peers stay under their exact certificate`() = runTest {
        apps += anApp("First", "com.example.first")
        apps += anApp("Second", "com.example.second")
        apps += anApp("Past", "com.example.past")
        index += AppAttributeIndex(
            certificateSha256 = mapOf(
                "first-hash" to listOf(PackageName("com.example.first")),
                "second-hash" to listOf(PackageName("com.example.second")),
                "past-hash" to listOf(PackageName("com.example.past")),
            ),
            certificateOrganization = mapOf("Same publisher" to listOf(PackageName("com.example.past"))),
        )
        val detail = WhatsApp.copy(
            signing = AppSigning(
                currentCertificates = listOf(
                    WhatsAppCertificate.copy(certificateHashSha256 = "first-hash"),
                    WhatsAppCertificate.copy(certificateHashSha256 = "second-hash"),
                ),
                pastCertificates = listOf(WhatsAppCertificate.copy(certificateHashSha256 = "past-hash")),
            ),
        )

        val related = repository.relatedApps(AppDetailInput.ApkFile("example.apk"), detail)

        related.getOrThrow() shouldBe RelatedApps(
            certificateApps = mapOf(
                "first-hash" to listOf(RelatedApp(PackageName("com.example.first"), "First")),
                "second-hash" to listOf(RelatedApp(PackageName("com.example.second"), "Second")),
            ),
        )
    }

    @Test
    fun `Given a historical snapshot When resolving Then current device peers are not shown`() = runTest {
        apps += anApp("Peer", "com.example.peer")
        index += AppAttributeIndex(certificateSha256 = mapOf(WhatsAppCertificate.certificateHashSha256 to listOf(PackageName("com.example.peer"))))
        val input = AppDetailInput.Historical(WhatsApp.info.packageName.value, 1, Instant.EPOCH)

        val related = repository.relatedApps(input, WhatsApp)

        related.getOrThrow() shouldBe RelatedApps()
    }

    @Test
    fun `Given the index is still building When resolving Then peers come from the finished index`() = runTest {
        apps += anApp("Peer", "com.example.peer")
        val detail = WhatsApp.copy(info = WhatsApp.info.copy(sharedUserId = "shared.identity"), signing = AppSigning())
        val related = async { repository.relatedApps(AppDetailInput.ApkFile("example.apk"), detail) }
        runCurrent()

        index += AppAttributeIndex(sharedUserId = mapOf("shared.identity" to listOf(PackageName("com.example.peer"))))

        related.await().getOrThrow() shouldBe RelatedApps(sharedUserIdApps = listOf(RelatedApp(PackageName("com.example.peer"), "Peer")))
    }
}
