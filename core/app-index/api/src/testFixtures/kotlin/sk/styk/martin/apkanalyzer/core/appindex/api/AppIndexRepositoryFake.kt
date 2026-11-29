package sk.styk.martin.apkanalyzer.core.appindex.api

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import sk.styk.martin.apkanalyzer.core.appindex.api.model.AppAttributeIndex
import sk.styk.martin.apkanalyzer.core.appindex.api.model.AppIndexStatus

class AppIndexRepositoryFake(status: AppIndexStatus = AppIndexStatus.Data(AppAttributeIndex())) : AppIndexRepository {
    private val status = MutableStateFlow(status)

    operator fun plusAssign(index: AppAttributeIndex) {
        status.value = AppIndexStatus.Data(index)
    }

    override fun index(): Flow<AppIndexStatus> = status
}
