package dev.homeserver.tvpower

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ScreenHistoryTest {
    private fun on(minute: Double) = ScreenEvent((minute * MINUTE).toLong(), true)
    private fun off(minute: Double) = ScreenEvent((minute * MINUTE).toLong(), false)
    private fun states(events: List<ScreenEvent>, from: Long, to: Long, onNow: Boolean = false) =
        minuteSamples(events, from * MINUTE, to * MINUTE, onNow).map { it.on }

    @Test fun `follows on and off events`() =
        assertEquals(listOf(false, true, true, false), states(listOf(on(1.5), off(3.5)), 0, 4))

    @Test fun `state before the first event is the opposite of that event`() {
        assertEquals(listOf(true, false), states(listOf(off(1.5)), 0, 2))
        assertEquals(listOf(false, true), states(listOf(on(1.5)), 0, 2))
    }

    @Test fun `no events means the screen kept its current state`() =
        assertEquals(listOf(true, true), states(emptyList(), 0, 2, onNow = true))

    @Test fun `shutdown and power on in the same moment ends as on`() =
        assertEquals(listOf(true), states(listOf(off(0.5), on(0.5)), 0, 1))

    @Test fun `two pushes in a row leave no gap and no repeat`() {
        val events = listOf(on(1.5), off(3.5))
        val whole = minuteSamples(events, 0, 6 * MINUTE, false)
        val first = minuteSamples(events, 0, 3 * MINUTE + 20_000, false)
        val second = minuteSamples(events, first.last().atMillis, 6 * MINUTE, false)
        assertEquals(whole, first + second)
    }

    @Test fun `json carries device value and time in nanoseconds`() {
        val json = toOtlpJson(listOf(Sample(MINUTE, true), Sample(2 * MINUTE, false)), "tv")
        val label = """"attributes":[{"key":"device","value":{"stringValue":"tv"}}]"""
        assertTrue(json, """[{"timeUnixNano":"60000000000","asDouble":1,$label},{"timeUnixNano":"120000000000","asDouble":0,$label}]""" in json)
        assertEquals(json.count { it == '{' }, json.count { it == '}' })
    }
}
