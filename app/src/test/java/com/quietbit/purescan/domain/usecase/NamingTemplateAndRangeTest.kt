package com.quietbit.purescan.domain.usecase

import com.google.common.truth.Truth.assertThat
import com.quietbit.purescan.domain.model.UserSettings
import com.quietbit.purescan.domain.repository.SettingsRepository
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class NamingTemplateAndRangeTest {

    private val formatter = NamingTemplateFormatter()
    private val rangeParser = PageRangeParser()

    @Test
    fun `naming template replaces date time and sequence tokens deterministically`() {
        val utc = TimeZone.getTimeZone("UTC")
        val cal = Calendar.getInstance(utc).apply {
            set(2026, Calendar.DECEMBER, 25, 14, 35, 0)
            set(Calendar.MILLISECOND, 0)
        }

        val formatted = formatter.formatFileName(
            template = "Fatura_{YYYY-MM-DD}_{HHmm}_{N}.pdf",
            sequenceNumber = 7,
            timestampMillis = cal.timeInMillis,
            timeZone = utc
        )

        assertThat(formatted).isEqualTo("Fatura_2026-12-25_1435_7.pdf")
    }

    @Test
    fun `naming template supports zero padded sequence and sanitizes illegal characters`() {
        val utc = TimeZone.getTimeZone("UTC")
        val cal = Calendar.getInstance(utc).apply {
            set(2026, Calendar.MARCH, 9, 8, 5, 0)
        }

        val title = formatter.formatTitle(
            template = "Contract: {YYYY}/{MM}/{DD}*{NNN}?",
            sequenceNumber = 12,
            timestampMillis = cal.timeInMillis,
            timeZone = utc
        )

        assertThat(title).isEqualTo("Contract_ 2026_03_09_012_")
    }

    @Test
    fun `blank template falls back to default template`() {
        val utc = TimeZone.getTimeZone("UTC")
        val cal = Calendar.getInstance(utc).apply {
            set(2026, Calendar.JANUARY, 2, 10, 0, 0)
        }

        val title = formatter.formatTitle(
            template = "   ",
            sequenceNumber = 3,
            timestampMillis = cal.timeInMillis,
            timeZone = utc
        )

        assertThat(title).isEqualTo("Scan_2026-01-02_3")
    }

    @Test
    fun `GenerateNextTitleUseCase uses custom template only when Pro is unlocked`() = runTest {
        val settingsRepository = mockk<SettingsRepository>()
        every { settingsRepository.settingsFlow } returns flowOf(
            UserSettings(
                namingTemplate = "Makbuz_{YYYY}_{N}",
                isProUnlocked = true
            )
        )
        coEvery { settingsRepository.consumeNextSequenceNumber() } returns 4

        val useCase = GenerateNextTitleUseCase(settingsRepository, formatter)
        val utc = TimeZone.getTimeZone("UTC")
        val cal = Calendar.getInstance(utc).apply { set(2026, Calendar.JUNE, 15) }

        val generated = useCase(cal.timeInMillis)

        assertThat(generated).isEqualTo("Makbuz_2026_4")
        coVerify(exactly = 1) { settingsRepository.consumeNextSequenceNumber() }
    }

    @Test
    fun `page range parser parses mixed single pages and ranges into distinct 0-based indices`() {
        val result = rangeParser.parseToZeroBasedIndices("1-3, 2, 5, 7-8", totalPages = 8)

        assertThat(result.isSuccess).isTrue()
        assertThat(result.getOrNull()).containsExactly(0, 1, 2, 4, 6, 7).inOrder()
    }

    @Test
    fun `page range parser rejects out of bounds and inverted ranges`() {
        assertThat(rangeParser.parseToZeroBasedIndices("0-2", totalPages = 5).isFailure).isTrue()
        assertThat(rangeParser.parseToZeroBasedIndices("1-6", totalPages = 5).isFailure).isTrue()
        assertThat(rangeParser.parseToZeroBasedIndices("4-2", totalPages = 5).isFailure).isTrue()
        assertThat(rangeParser.parseToZeroBasedIndices("", totalPages = 5).isFailure).isTrue()
        assertThat(rangeParser.parseToZeroBasedIndices("abc", totalPages = 5).isFailure).isTrue()
    }
}
