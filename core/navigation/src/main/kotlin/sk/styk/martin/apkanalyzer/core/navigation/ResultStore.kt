package sk.styk.martin.apkanalyzer.core.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import kotlin.reflect.KClass

@Stable
class ResultStore {

    private val results = mutableStateMapOf<KClass<*>, Any>()

    fun <T : Any> setResult(type: KClass<T>, result: T) {
        results[type] = result
    }

    fun <T : Any> result(type: KClass<T>): T? = results[type]?.let(type.javaObjectType::cast)

    fun <T : Any> removeResult(type: KClass<T>) {
        results.remove(type)
    }
}

@Composable
fun rememberResultStore(): ResultStore = remember { ResultStore() }

val LocalResultStore = staticCompositionLocalOf<ResultStore> { error("No ResultStore provided") }
