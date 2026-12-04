package sk.styk.martin.apkanalyzer.detektrules

import dev.detekt.api.Config
import dev.detekt.api.Finding
import dev.detekt.test.lint
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.string.shouldContain
import org.junit.Test

class NoRawTimeQuantityTest {

    private val rule = NoRawTimeQuantity(Config.empty)

    @Test
    fun `Given raw time in function and constructor signatures When linting Then each is reported`() {
        val code = """
            class Clip(val durationMs: Long)

            fun seek(positionSeconds: Double) = Unit
        """.trimIndent()

        val findings = rule.lint(code)

        findings.reportedNames() shouldContainExactly listOf("durationMs", "positionSeconds")
        findings.first().message shouldContain "kotlin.time.Duration"
    }

    @Test
    fun `Given raw time in properties and constants When linting Then each is reported`() {
        val code = """
            private const val UI_TIMEOUT_MS = 10_000L
            private const val MAX_WAIT_MILLIS = 2 * 60 * 1_000

            class Encoder {
                var frameMicros: Long = 0
            }
        """.trimIndent()

        rule.lint(code).reportedNames() shouldContainExactly listOf("UI_TIMEOUT_MS", "MAX_WAIT_MILLIS", "frameMicros")
    }

    @Test
    fun `Given local conversions overrides and function type parameters When linting Then only the declaring signature is reported`() {
        val code = """
            interface Callback {
                fun onProgress(elapsedMs: Long)
            }

            class Listener(val onSeek: (positionMs: Long) -> Unit) : Callback {
                override fun onProgress(elapsedMs: Long) {
                    val presentationTimeUs = elapsedMs * 1_000
                    println(presentationTimeUs)
                }
            }
        """.trimIndent()

        rule.lint(code).reportedNames() shouldContainExactly listOf("elapsedMs")
    }

    @Test
    fun `Given typed time and names that only resemble units When linting Then nothing is reported`() {
        val code = """
            private val STEP_ANIMATION = 400.milliseconds
            private const val TIMEOUT_MS = "timeout"

            class Waveform(val sampleCount: Int, val status: Int, val focus: Float, val startTimeMs: Instant)
        """.trimIndent()

        rule.lint(code).shouldBeEmpty()
    }

    @Test
    fun `Given App Function schema declarations When linting Then nothing is reported`() {
        val code = """
            @AppFunctionSerializable
            data class AppSummary(val launchTimeMs: Long) {
                val idleSeconds: Long = 0
            }

            abstract class Service {
                @AppFunctionDeclaration
                suspend fun findApps(usedWithinHours: Int? = null): List<AppSummary> = emptyList()
            }
        """.trimIndent()

        rule.lint(code).shouldBeEmpty()
    }
}

class NoRawByteSizeTest {

    private val rule = NoRawByteSize(Config.empty)

    @Test
    fun `Given raw byte sizes in signatures and constants When linting Then each is reported`() {
        val code = """
            private const val MAX_APK_SIZE_BYTES = 2L * 1024L * 1024L * 1024L
            private const val CACHE_LIMIT_MB = 64

            class ApkTooLargeException(val actualBytes: Long, val maxSizeGb: Double)

            fun trim(bytes: Long, quotaKib: Int) = Unit
        """.trimIndent()

        val findings = rule.lint(code)

        findings.reportedNames() shouldContainExactly listOf(
            "MAX_APK_SIZE_BYTES",
            "CACHE_LIMIT_MB",
            "actualBytes",
            "maxSizeGb",
            "bytes",
            "quotaKib",
        )
        findings.first().message shouldContain "AppSize"
    }

    @Test
    fun `Given pixel and buffer sizes byte arrays and locals When linting Then nothing is reported`() {
        val code = """
            private const val SIGNING_BLOCK_MAGIC_SIZE = 16
            private val MAX_APK_SIZE = 2.gigabytes

            class Icon(val iconSize: Int, val bufferSize: Int, val headerBytes: ByteArray)

            fun copy(maxSize: AppSize) {
                var copiedBytes = 0L
                copiedBytes += 1
            }
        """.trimIndent()

        rule.lint(code).shouldBeEmpty()
    }

    @Test
    fun `Given App Function schema declarations When linting Then nothing is reported`() {
        val code = """
            @AppFunctionSerializable
            data class AppSummary(val sizeMb: Double)

            abstract class Service {
                @AppFunctionDeclaration
                suspend fun findApps(minTotalSizeMb: Int? = null): List<AppSummary> = emptyList()
            }
        """.trimIndent()

        rule.lint(code).shouldBeEmpty()
    }
}

private fun List<Finding>.reportedNames(): List<String> = map { it.message.substringAfter('\'').substringBefore('\'') }
