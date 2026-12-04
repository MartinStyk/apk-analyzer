package sk.styk.martin.apkanalyzer.feature.appdetail.phone.permissions

import app.cash.turbine.test
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import sk.styk.martin.apkanalyzer.core.apppermissions.api.detail.GrantState
import sk.styk.martin.apkanalyzer.core.apppermissions.api.detail.PermissionItem
import sk.styk.martin.apkanalyzer.core.apppermissions.api.detail.PermissionItemMapperFake
import sk.styk.martin.apkanalyzer.core.apppermissions.api.detail.PermissionScope
import sk.styk.martin.apkanalyzer.core.apps.api.model.Detail.WhatsApp
import sk.styk.martin.apkanalyzer.core.apps.api.model.packageName
import sk.styk.martin.apkanalyzer.core.apps.api.permissions.ProtectionLevel
import sk.styk.martin.apkanalyzer.core.common.clipboard.ClipboardManagerFake
import sk.styk.martin.apkanalyzer.core.common.coroutines.TestDispatcherProvider
import sk.styk.martin.apkanalyzer.feature.appdetail.api.AppDetailInput
import sk.styk.martin.apkanalyzer.feature.appdetail.domain.AppDetailSectionRepositoryFake

class PermissionsViewModelTest {

    @get:Rule
    val dispatcherProvider = TestDispatcherProvider(StandardTestDispatcher())

    private val viewModel = PermissionsViewModel(
        appDetailInput = AppDetailInput.InstalledPackage(WhatsApp.packageName),
        sectionRepository = AppDetailSectionRepositoryFake(WhatsApp),
        dispatcherProvider = dispatcherProvider,
        clipboardManager = ClipboardManagerFake(),
        permissionItemMapper = PermissionItemMapperFake(
            requested = listOf(
                aPermission("android.permission.CAMERA", ProtectionLevel.Dangerous, GrantState.NotGranted),
                aPermission("android.permission.INTERNET", ProtectionLevel.Normal, GrantState.Granted),
            ),
            defined = listOf(
                aPermission("com.whatsapp.permission.MAPS_RECEIVE", ProtectionLevel.Signature, grantState = null),
            ),
        ),
    )

    @Test
    fun `Given a protection level filter When switching to a scope without that level Then the filter hides nothing`() = runTest {
        viewModel.onAction(PermissionsAction.ToggleProtectionLevel(ProtectionLevel.Dangerous))

        viewModel.onAction(PermissionsAction.SelectScope(PermissionScope.Defined))

        viewModel.state.test {
            awaitItem() shouldBe PermissionsState.Loading
            val loaded = awaitItem() as PermissionsState.Loaded
            loaded.selectedProtectionLevels shouldBe emptySet()
            loaded.sections.flatMap { section -> section.permissions.map { it.name } } shouldBe listOf("com.whatsapp.permission.MAPS_RECEIVE")
        }
    }

    @Test
    fun `Given permissions without a grant state When viewing defined permissions Then no grant filter is offered`() = runTest {
        viewModel.onAction(PermissionsAction.SelectScope(PermissionScope.Defined))

        viewModel.state.test {
            awaitItem() shouldBe PermissionsState.Loading
            (awaitItem() as PermissionsState.Loaded).grantStateOptions shouldBe emptyList()
        }
    }
}

private fun aPermission(
    name: String,
    protectionLevel: ProtectionLevel,
    grantState: GrantState?,
) = PermissionItem(
    name = name,
    label = name.substringAfterLast('.'),
    description = null,
    groupName = null,
    protectionLevel = protectionLevel,
    protectionFlags = emptyList(),
    grantState = grantState,
    declaringPackage = null,
    isSelfDeclared = false,
)
