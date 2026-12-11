package com.timegrain.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class TimeUtilsTest {

    // ---------- 格式化 ----------

    @Test
    fun clock_zero() {
        assertEquals("00:00", TimeUtils.formatClock(0L))
    }

    @Test
    fun clock_minutesAndSeconds() {
        assertEquals("12:34", TimeUtils.formatClock(12 * 60_000L + 34_000L))
    }

    @Test
    fun clock_hours() {
        assertEquals("1:02:03", TimeUtils.formatClock(3_600_000L + 2 * 60_000L + 3_000L))
    }

    @Test
    fun duration_hoursAndMinutes() {
        assertEquals("2 小时 5 分", TimeUtils.formatDuration(2 * 3_600_000L + 5 * 60_000L))
    }

    @Test
    fun duration_minutesOnly() {
        assertEquals("42 分钟", TimeUtils.formatDuration(42 * 60_000L))
    }

    @Test
    fun duration_secondsOnly() {
        assertEquals("30 秒", TimeUtils.formatDuration(30_000L))
    }

    // ---------- 时间段 ----------

    @Test
    fun startOfDay_isMidnight() {
        val start = TimeUtils.startOfDay()
        val cal = Calendar.getInstance().apply { timeInMillis = start }
        assertEquals(0, cal.get(Calendar.HOUR_OF_DAY))
        assertEquals(0, cal.get(Calendar.MINUTE))
        assertEquals(0, cal.get(Calendar.SECOND))
        assertEquals(0, cal.get(Calendar.MILLISECOND))
    }

    @Test
    fun startOfDayYesterday_isBeforeToday() {
        val today = TimeUtils.startOfDay()
        val yesterday = TimeUtils.startOfDay(1)
        assertTrue(yesterday < today)
        assertEquals(24 * 60 * 60 * 1000L, today - yesterday)
    }

    @Test
    fun startOfMonth_isFirstDay() {
        val start = TimeUtils.startOfMonth()
        val cal = Calendar.getInstance().apply { timeInMillis = start }
        assertEquals(1, cal.get(Calendar.DAY_OF_MONTH))
    }

    @Test
    fun dateKey_sameDayEqual() {
        val now = System.currentTimeMillis()
        assertEquals(TimeUtils.dateKey(now), TimeUtils.dateKey(now + 1000L))
    }

    // ---------- 周报跨年边界 ----------
    // 周报「本周只弹一次」的标识用的是「本周周一的日期」，
    // 跨年那几天如果算错，就会出现一周弹两次或者漏弹。

    /** 构造固定日期（本地时区），默认中午 12 点，避开边界干扰 */
    private fun date(year: Int, month: Int, day: Int, hour: Int = 12): Long {
        val c = Calendar.getInstance()
        c.clear()
        c.set(year, month - 1, day, hour, 0, 0)
        return c.timeInMillis
    }

    private fun weekKey(millis: Long): String =
        TimeUtils.dateKey(TimeUtils.startOfWeek(millis))

    @Test
    fun `跨年那一周每天都是同一个标识`() {
        // 2026-12-28 是周一，2027-01-03 是周日，这一周跨了年
        val expected = "20261228"
        val days = listOf(
            date(2026, 12, 28), // 周一
            date(2026, 12, 29),
            date(2026, 12, 30),
            date(2026, 12, 31), // 跨年夜
            date(2027, 1, 1),   // 元旦
            date(2027, 1, 2),
            date(2027, 1, 3)    // 周日
        )
        days.forEach { d ->
            assertEquals("$d 的周标识不对", expected, weekKey(d))
        }
    }

    @Test
    fun `跨年后的下一周换标识`() {
        // 2027-01-04 是周一，新的一周
        assertEquals("20270104", weekKey(date(2027, 1, 4)))
        // 周日仍属这一周
        assertEquals("20270104", weekKey(date(2027, 1, 10)))
    }

    @Test
    fun `周一当天的起点是当天零点`() {
        val monday = date(2026, 12, 28, hour = 15)
        val start = TimeUtils.startOfWeek(monday)
        val cal = Calendar.getInstance().apply { timeInMillis = start }
        assertEquals(Calendar.MONDAY, cal.get(Calendar.DAY_OF_WEEK))
        assertEquals(0, cal.get(Calendar.HOUR_OF_DAY))
        assertEquals(0, cal.get(Calendar.MINUTE))
        assertEquals(0, cal.get(Calendar.SECOND))
        assertEquals("20261228", TimeUtils.dateKey(start))
    }

    @Test
    fun `普通周内日期不受跨年影响`() {
        // 2026-12-14 周一那一周（年内普通一周）
        val expected = "20261214"
        assertEquals(expected, weekKey(date(2026, 12, 14)))
        assertEquals(expected, weekKey(date(2026, 12, 17)))
        assertEquals(expected, weekKey(date(2026, 12, 20))) // 周日
    }

    @Test
    fun `周六周日的归周和周一一致`() {
        val sat = weekKey(date(2026, 12, 26))
        val sun = weekKey(date(2026, 12, 27))
        assertEquals("20261221", sat)
        assertEquals(sat, sun)
    }
}
