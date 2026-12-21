package com.timegrain.data

import java.util.Calendar
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * 睡眠分析的纯计算：按「起床日」把记录归成每一晚，
 * 再算周期均值、规律度和连续记录/早睡天数。全部本地算，不碰网络。
 *
 * 口径：
 * - 一晚 = 起床时刻所在的那天；一天多条记录（比如午睡）合计到这一晚
 * - 入睡时刻过了中午就按前一晚算（凌晨 1 点入睡 = 前一天的 25 点）
 * - 早睡 = 20:00–23:30 之间入睡（凌晨/午睡不算早睡）
 */
object SleepAnalysis {

    const val EARLY_FROM_MINUTE = 20 * 60
    const val EARLY_TO_MINUTE = 23 * 60 + 30

    /** 合并后的一晚 */
    data class Night(
        val dayStart: Long,
        val bedMillis: Long,
        val wakeMillis: Long,
        val durationMillis: Long,
        val restMillis: Long,
        val quality: Int,
        val count: Int
    )

    data class Stats(
        val nights: Int,
        val avgDurationMillis: Long,
        val avgBedMinutes: Int,
        val avgWakeMinutes: Int,
        val avgRestMinutes: Int,
        val goalNights: Int,
        val goalMinutes: Int,
        val bedVolatilityMinutes: Int,
        /** 上一个同长度周期有几晚记录（没有就是 0） */
        val prevNights: Int,
        val prevAvgDurationMillis: Long
    )

    data class Result(val nights: List<Night>, val stats: Stats)

    fun nights(records: List<SleepRecord>): List<Night> {
        if (records.isEmpty()) return emptyList()
        return records.groupBy { TimeUtils.dateKey(it.wakeMillis) }.values.map { list ->
            val wake = list.maxOf { it.wakeMillis }
            Night(
                dayStart = startOfDay(wake),
                bedMillis = list.minOf { it.bedMillis },
                wakeMillis = wake,
                durationMillis = list.sumOf { it.durationMillis },
                restMillis = list.sumOf { it.restMillis },
                quality = list.firstOrNull { it.quality > 0 }?.quality ?: 0,
                count = list.size
            )
        }.sortedBy { it.dayStart }
    }

    /** 近 rangeDays 天（含今天）的分析；这段时间没有记录返回 null */
    fun analyze(
        records: List<SleepRecord>,
        rangeDays: Int,
        goalMinutes: Int,
        now: Long = System.currentTimeMillis()
    ): Result? = analyzeNights(nights(records), rangeDays, goalMinutes, now)

    /**
     * 用已经按夜归并好的列表算分析。
     * 页面可以把 nights(records) remember 住，切近7天/30天或改目标时不用重新分组排序。
     */
    fun analyzeNights(
        all: List<Night>,
        rangeDays: Int,
        goalMinutes: Int,
        now: Long = System.currentTimeMillis()
    ): Result? {
        if (all.isEmpty()) return null
        val today = startOfDay(now)
        val from = minusDays(today, rangeDays - 1)
        val cur = all.filter { it.dayStart in from..today }
        if (cur.isEmpty()) return null
        val prevFrom = minusDays(from, rangeDays)
        val prev = all.filter { it.dayStart >= prevFrom && it.dayStart < from }

        val bedMins = cur.map { bedMinute(it.bedMillis) }
        val wakeMins = cur.map { minuteOfDay(it.wakeMillis) }
        val avgSleep = cur.sumOf { it.durationMillis } / cur.size
        val avgRest = (cur.sumOf { it.restMillis } / cur.size / 60_000L).toInt()
        val goalNights = cur.count { it.durationMillis >= goalMinutes * 60_000L }
        val prevAvg = if (prev.isEmpty()) 0L else prev.sumOf { it.durationMillis } / prev.size

        return Result(
            nights = cur,
            stats = Stats(
                nights = cur.size,
                avgDurationMillis = avgSleep,
                avgBedMinutes = avgClock(bedMins),
                avgWakeMinutes = avgClock(wakeMins),
                avgRestMinutes = avgRest,
                goalNights = goalNights,
                goalMinutes = goalMinutes,
                bedVolatilityMinutes = stdDev(bedMins),
                prevNights = prev.size,
                prevAvgDurationMillis = prevAvg
            )
        )
    }

    /**
     * 一次归并同时算「连续记录」「连续早睡」两个天数，给成就统计用；
     * 分开调 sleepStreak + earlySleepStreak 会把整晚记录分组排序两遍。
     */
    fun streaks(records: List<SleepRecord>, now: Long = System.currentTimeMillis()): Pair<Int, Int> {
        if (records.isEmpty()) return 0 to 0
        val all = nights(records)
        val today = startOfDay(now)
        val recorded = HashSet<Long>(all.size)
        val early = HashSet<Long>()
        for (n in all) {
            recorded.add(n.dayStart)
            if (isEarly(n.bedMillis)) early.add(n.dayStart)
        }
        return streakOfDays(recorded, today) to streakOfDays(early, today)
    }

    /** 连续有睡眠记录的夜晚数（今天还没记就从昨晚算起，不断签） */
    fun sleepStreak(records: List<SleepRecord>, now: Long = System.currentTimeMillis()): Int =
        streaks(records, now).first

    /** 连续早睡的夜晚数 */
    fun earlySleepStreak(records: List<SleepRecord>, now: Long = System.currentTimeMillis()): Int =
        streaks(records, now).second

    fun isEarly(bedMillis: Long): Boolean {
        val m = minuteOfDay(bedMillis)
        val adj = if (m < 12 * 60) m + 1440 else m
        return adj in EARLY_FROM_MINUTE..EARLY_TO_MINUTE
    }

    private fun streakOfDays(days: Set<Long>, today: Long): Int {
        if (days.isEmpty()) return 0
        var cursor = if (today in days) today else minusDays(today, 1)
        var n = 0
        while (cursor in days) {
            n++
            cursor = minusDays(cursor, 1)
        }
        return n
    }

    fun minuteOfDay(millis: Long): Int {
        val cal = Calendar.getInstance()
        cal.timeInMillis = millis
        return cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
    }

    /** 入睡时刻换算到「晚上」口径：凌晨算成 24 点以后 */
    private fun bedMinute(millis: Long): Int {
        val m = minuteOfDay(millis)
        return if (m < 12 * 60) m + 1440 else m
    }

    /** 平均值再折回 0–1439 分钟 */
    private fun avgClock(adjusted: List<Int>): Int {
        if (adjusted.isEmpty()) return 0
        val avg = adjusted.average().roundToInt()
        return ((avg % 1440) + 1440) % 1440
    }

    private fun stdDev(values: List<Int>): Int {
        if (values.size < 2) return 0
        val mean = values.average()
        val variance = values.sumOf { (it - mean) * (it - mean) } / values.size
        return sqrt(variance).roundToInt()
    }

    fun startOfDay(millis: Long): Long {
        val cal = Calendar.getInstance()
        cal.timeInMillis = millis
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }

    /** 日期加减用 Calendar，跨夏令时也不歪 */
    private fun minusDays(dayStart: Long, days: Int): Long {
        val cal = Calendar.getInstance()
        cal.timeInMillis = dayStart
        cal.add(Calendar.DAY_OF_YEAR, -days)
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }
}
