package sk.styk.martin.apkanalyzer.core.common.util

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.IntentCompat
import androidx.core.net.toUri
import io.kotest.matchers.shouldBe
import io.mockk.Runs
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.slot
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class AppOperationsTest {

    private val context = mockk<Context>()
    private val chooser = slot<Intent>()
    private val uri = "content://sk.styk.martin.apkanalyzer/cache/inventory.csv".toUri()

    @Test
    fun `Given a file When sharing Then recipients can read its URI`() {
        every { context.startActivity(capture(chooser)) } just Runs

        val result = context.shareFile(uri, "text/csv")

        result.isSuccess shouldBe true
        chooser.captured.action shouldBe Intent.ACTION_CHOOSER
        val intent = requireNotNull(IntentCompat.getParcelableExtra(chooser.captured, Intent.EXTRA_INTENT, Intent::class.java))
        intent.action shouldBe Intent.ACTION_SEND
        intent.type shouldBe "text/csv"
        IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java) shouldBe uri
        intent.clipData?.getItemAt(0)?.uri shouldBe uri
        intent.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION shouldBe Intent.FLAG_GRANT_READ_URI_PERMISSION
    }

    @Test
    fun `Given no share sheet When sharing Then failure is returned`() {
        val failure = ActivityNotFoundException()
        every { context.startActivity(any()) } throws failure

        val result = context.shareFile(uri, "text/xml")

        result.exceptionOrNull() shouldBe failure
    }
}
