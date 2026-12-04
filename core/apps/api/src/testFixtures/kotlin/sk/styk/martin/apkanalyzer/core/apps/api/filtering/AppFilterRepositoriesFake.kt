package sk.styk.martin.apkanalyzer.core.apps.api.filtering

class AppFilterRepositoriesFake : AppFilterRepositories {

    private val repositories = mutableMapOf<AppFilterScope, AppFilterRepository>()

    override fun forScope(scope: AppFilterScope): AppFilterRepository = repositories.getOrPut(scope) { AppFilterRepositoryFake() }
}
