package com.ramadanplus.core.selfheal

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HealthChecksTest {

    @Test
    fun `a check that throws is reported as an error against its own name`() {
        val broken = object : HealthCheck {
            override val name: String = "broken-check"
            override fun run(): CheckResult = throw IllegalStateException("the probe itself blew up")
        }
        val report = HealthRunner(listOf(broken)).run()

        assertEquals(1, report.results.size)
        assertEquals(CheckLevel.ERROR, report.results[0].level)
        assertEquals("broken-check", report.results[0].name)
        assertTrue(report.results[0].detail.contains("IllegalStateException"))
        assertFalse(report.healthy)
    }

    @Test
    fun `an unmeasured clock is a warning, not a healthy result`() {
        val result = ClockSkewCheck(skewMillis = { null }).run()
        assertEquals(CheckLevel.WARN, result.level)
    }

    @Test
    fun `a clock within the tolerance is healthy`() {
        val result = ClockSkewCheck(skewMillis = { 90_000L }).run()
        assertEquals(CheckLevel.OK, result.level)
        assertTrue(result.fix.isEmpty())
    }

    @Test
    fun `a clock thirty minutes off is an error with a fix that names prayer times`() {
        val result = ClockSkewCheck(skewMillis = { -30 * 60_000L }).run()
        assertEquals(CheckLevel.ERROR, result.level)
        assertTrue(result.detail.contains("prayer"))
        assertTrue(result.fix.isNotEmpty())
    }

    @Test
    fun `the report counts every level and is healthy only with no errors`() {
        val ok = object : HealthCheck {
            override val name: String = "ok"
            override fun run(): CheckResult = CheckResult(name, CheckLevel.OK, "fine")
        }
        val warn = object : HealthCheck {
            override val name: String = "warn"
            override fun run(): CheckResult = CheckResult(name, CheckLevel.WARN, "meh")
        }
        val report = HealthRunner(listOf(ok, warn)).run()
        assertEquals(1, report.counts[CheckLevel.OK])
        assertEquals(1, report.counts[CheckLevel.WARN])
        assertEquals(0, report.counts[CheckLevel.ERROR])
        assertTrue(report.healthy)
        assertEquals("warn", report.worst()?.name)
    }
}
