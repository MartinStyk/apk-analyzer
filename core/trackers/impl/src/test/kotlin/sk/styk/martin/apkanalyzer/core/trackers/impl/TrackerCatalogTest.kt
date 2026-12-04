package sk.styk.martin.apkanalyzer.core.trackers.impl

import io.kotest.matchers.collections.shouldNotBeEmpty
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class TrackerCatalogTest {

    private val catalog = TrackerCatalog(RuntimeEnvironment.getApplication())

    @Test
    fun `Given the bundled tracker list When reading it Then the app understands every entry`() {
        val trackers = catalog.trackers

        trackers.shouldNotBeEmpty()
    }
}
