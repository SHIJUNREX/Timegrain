package com.timegrain

import com.timegrain.data.TimeUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class TimeUtilsTest {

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
    fun dateKey_sameDayEqual() {
        val now = System.currentTimeMillis()
        assertEquals(TimeUtils.dateKey(now), TimeUtils.dateKey(now + 1000L))
    }

    @Test
    fun dayOfYearToMillis_roundTrip() {
        val doy = 200
        val millis = TimeUtils.dayOfYearToMillis(doy)
        val cal = Calendar.getInstance().apply { timeInMillis = millis }
        assertEquals(doy, cal.get(Calendar.DAY_OF_YEAR))
    }

    @Test
    fun startOfWeek_isMonday() {
        val start = TimeUtils.startOfWeek()
        val cal = Calendar.getInstance().apply { timeInMillis = start }
        assertEquals(Calendar.MONDAY, cal.get(Calendar.DAY_OF_WEEK))
    }

    @Test
    fun startOfMonth_isFirstDay() {
        val start = TimeUtils.startOfMonth()
        val cal = Calendar.getInstance().apply { timeInMillis = start }
        assertEquals(1, cal.get(Calendar.DAY_OF_MONTH))
    }
}
