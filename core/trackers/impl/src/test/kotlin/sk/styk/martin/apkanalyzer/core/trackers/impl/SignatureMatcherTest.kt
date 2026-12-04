package sk.styk.martin.apkanalyzer.core.trackers.impl

import io.kotest.matchers.shouldBe
import org.junit.Test

class SignatureMatcherTest {

    private val matcher = SignatureMatcher(listOf(".tealium.", "com.mixpanel.android.", ".mixpanel.", "com.facebook.ads"))

    @Test
    fun `Given a signature in the middle of a class name When collecting matches Then it matches`() {
        val matches = mutableSetOf<String>()

        matcher.collectMatches("com.tealium.library.Tealium", matches)

        matches shouldBe setOf(".tealium.")
    }

    @Test
    fun `Given a signature that ends inside a longer one When collecting matches Then both match`() {
        val matches = mutableSetOf<String>()

        matcher.collectMatches("com.mixpanel.android.mpmetrics.MixpanelAPI", matches)

        matches shouldBe setOf("com.mixpanel.android.", ".mixpanel.")
    }
}
