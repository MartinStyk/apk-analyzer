package sk.styk.martin.apkanalyzer

import groovy.json.JsonOutput
import groovy.json.JsonSlurper
import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.Internal
import org.gradle.api.tasks.TaskAction
import org.gradle.api.tasks.UntrackedTask
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Duration

private const val HTTP_OK = 200
private const val MINIMUM_RETAINED_FRACTION = 0.9
private const val ATTRIBUTION = "Tracker data by Exodus Privacy, https://exodus-privacy.eu.org"
private const val LICENSE =
    "Open Database License 1.0 (https://opendatacommons.org/licenses/odbl/1-0/); " +
        "contents under Database Contents License 1.0 (https://opendatacommons.org/licenses/dbcl/1-0/)"
private val requestTimeout = Duration.ofMinutes(2)
private val literalSignature = Regex("""[A-Za-z0-9_.$-]+""")

@UntrackedTask(because = "The Exodus Privacy tracker list changes independently of the build.")
abstract class UpdateTrackerSignaturesTask : DefaultTask() {

    @get:Input
    abstract val sourceUrl: Property<String>

    @get:Internal
    abstract val signaturesFile: RegularFileProperty

    init {
        group = "apkanalyzer"
        description = "Downloads the Exodus Privacy tracker list and rewrites the bundled tracker signatures."
    }

    @TaskAction
    fun update() {
        val url = sourceUrl.get()
        val trackers = parseTrackers(download(url))
        val file = signaturesFile.get().asFile
        val bundledCount = if (file.isFile) countTrackers(file.readText()) else 0
        if (trackers.size < bundledCount * MINIMUM_RETAINED_FRACTION) {
            throw GradleException(
                "$url lists ${trackers.size} trackers with code signatures, far fewer than the $bundledCount bundled ones. " +
                    "Delete ${file.name} and run the task again to accept the shorter list.",
            )
        }
        file.parentFile.mkdirs()
        file.writeText(render(url, trackers))
        logger.lifecycle("Wrote ${trackers.size} tracker signatures to $file")
    }
}

private class TrackerSignatures(
    val id: Int,
    val name: String,
    val website: String,
    val categories: List<String>,
    val codeSignatures: List<String>,
)

private fun download(url: String): String = HttpClient.newBuilder()
    .connectTimeout(requestTimeout)
    .followRedirects(HttpClient.Redirect.NORMAL)
    .build()
    .use { client ->
        val request = HttpRequest.newBuilder(URI(url)).timeout(requestTimeout).header("Accept", "application/json").GET().build()
        val response = client.send(request, HttpResponse.BodyHandlers.ofString())
        if (response.statusCode() != HTTP_OK) throw GradleException("Downloading $url failed with HTTP ${response.statusCode()}")
        response.body()
    }

private fun parseTrackers(response: String): List<TrackerSignatures> {
    val trackers = ((JsonSlurper().parseText(response) as? Map<*, *>)?.get("trackers") as? Map<*, *>)
        ?: invalidResponse("has no trackers object")
    return trackers.values
        .mapNotNull { tracker -> (tracker as? Map<*, *> ?: invalidResponse("has a tracker that is not an object")).toTrackerSignatures() }
        .sortedBy { it.id }
        .ifEmpty { invalidResponse("has no trackers with code signatures") }
}

private fun Map<*, *>.toTrackerSignatures(): TrackerSignatures? {
    val id = get("id") as? Int ?: invalidResponse("has a tracker without a numeric id")
    val codeSignatures = (get("code_signature") as? String ?: invalidTracker(id, "has no code_signature"))
        .split('|')
        .map(String::trim)
        .filter(String::isNotEmpty)
        .distinct()
    codeSignatures.firstOrNull { !literalSignature.matches(it) }?.let {
        invalidTracker(id, "has signature '$it', which uses pattern syntax the app does not support")
    }
    if (codeSignatures.isEmpty()) return null
    return TrackerSignatures(
        id = id,
        name = (get("name") as? String)?.takeIf(String::isNotBlank) ?: invalidTracker(id, "has no name"),
        website = (get("website") as? String)?.takeIf(String::isNotBlank) ?: invalidTracker(id, "has no website"),
        categories = (get("categories") as? List<*>)?.map { it as? String ?: invalidTracker(id, "has a non-text category") }
            ?: invalidTracker(id, "has no categories"),
        codeSignatures = codeSignatures,
    )
}

private fun invalidResponse(problem: String): Nothing = throw GradleException("The Exodus tracker list $problem")

private fun invalidTracker(id: Int, problem: String): Nothing = invalidResponse("has tracker $id, which $problem")

private fun countTrackers(bundled: String): Int = ((JsonSlurper().parseText(bundled) as? Map<*, *>)?.get("trackers") as? List<*>)?.size ?: 0

private fun render(url: String, trackers: List<TrackerSignatures>): String {
    val header = linkedMapOf("source" to url, "attribution" to ATTRIBUTION, "license" to LICENSE)
        .entries
        .joinToString("") { (key, value) -> "  ${JsonOutput.toJson(key)}: ${JsonOutput.toJson(value)},\n" }
    val entries = trackers.joinToString(",\n") { tracker ->
        val fields = linkedMapOf(
            "id" to tracker.id,
            "name" to tracker.name,
            "website" to tracker.website,
            "categories" to tracker.categories.sorted(),
            "codeSignatures" to tracker.codeSignatures,
        )
        "    ${JsonOutput.toJson(fields)}"
    }
    return "{\n$header  \"trackers\": [\n$entries\n  ]\n}\n"
}
