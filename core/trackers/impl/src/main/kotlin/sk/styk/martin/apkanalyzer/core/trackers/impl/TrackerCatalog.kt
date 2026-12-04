package sk.styk.martin.apkanalyzer.core.trackers.impl

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import sk.styk.martin.apkanalyzer.core.trackers.api.TrackerCategory
import javax.inject.Inject
import javax.inject.Singleton

private const val SIGNATURES_ASSET = "trackers/exodus-trackers.json"

private val signaturesJson = Json { ignoreUnknownKeys = true }

@Singleton
internal class TrackerCatalog @Inject constructor(@ApplicationContext private val context: Context) {

    val trackers: List<TrackerDefinition> by lazy {
        context.assets.open(SIGNATURES_ASSET).bufferedReader().use { reader ->
            signaturesJson.decodeFromString<TrackerSignaturesAsset>(reader.readText()).trackers
        }
    }

    val matcher: SignatureMatcher by lazy { SignatureMatcher(trackers.flatMap { it.codeSignatures }) }
}

@Serializable
internal data class TrackerDefinition(
    val id: Int,
    val name: String,
    val website: String,
    val categories: List<TrackerCategory>,
    val codeSignatures: List<String>,
)

@Serializable
private data class TrackerSignaturesAsset(val trackers: List<TrackerDefinition>)
