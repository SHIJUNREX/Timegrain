package com.timegrain.data

import java.util.Calendar
import kotlin.math.abs
import kotlin.math.floor

/**
 * 挂历小信息：24 节气与新月/满月。
 *
 * 全部本地计算，不联网、不依赖数据表。
 * 节气用常见的通用公式（21 世纪），极少数年份可能有 ±1 天误差；
 * 月相基于平均朔望月，误差在一天内。
 */
object CalendarInfo {

    data class Mark(val name: String, val day: Int)

    private val TERM_NAMES = listOf(
        "小寒", "大寒", "立春", "雨水", "惊蛰", "春分", "清明", "谷雨",
        "立夏", "小满", "芒种", "夏至", "小暑", "大暑", "立秋", "处暑",
        "白露", "秋分", "寒露", "霜降", "立冬", "小雪", "大雪", "冬至"
    )

    // 21 世纪（2000–2099）通用 C 值
    private val TERM_C = doubleArrayOf(
        5.4055, 20.12, 3.87, 18.73, 5.63, 20.646, 4.81, 20.1,
        5.52, 21.04, 5.678, 21.37, 7.108, 22.83, 7.5, 23.13,
        7.646, 23.042, 8.318, 23.438, 7.438, 22.36, 7.18, 21.94
    )

    private const val SYNODIC = 29.530588853
    // 2000-01-06 18:14 UTC 的新月基准（儒略日）
    private const val NEW_MOON_EPOCH = 2451550.25972

    /** 返回当月标记（节气 + 新月/满月），按日期排序 */
    fun marks(year: Int, month0: Int, daysInMonth: Int): List<Mark> {
        val out = ArrayList<Mark>(4)

        // 节气：每月两个（小寒/大寒 在 1 月，…，大雪/冬至 在 12 月）
        val y = year % 100
        for (k in 0..1) {
            val idx = month0 * 2 + k
            // 1、2 月的节气用上一年闰年数，其他月份用当年
            val leap = if (month0 < 2) (y - 1) / 4 else y / 4
            val day = floor(y * 0.2422 + TERM_C[idx]).toInt() - leap
            if (day in 1..daysInMonth) out.add(Mark(TERM_NAMES[idx], day))
        }

        // 月相：找当月最接近新月和满月的那一天
        val cal = Calendar.getInstance()
        var newDay = -1
        var newDist = Double.MAX_VALUE
        var fullDay = -1
        var fullDist = Double.MAX_VALUE
        for (d in 1..daysInMonth) {
            cal.clear()
            cal.set(year, month0, d, 12, 0, 0)
            val jd = cal.timeInMillis / 86_400_000.0 + 2440587.5
            var phase = ((jd - NEW_MOON_EPOCH) / SYNODIC) % 1.0
            if (phase < 0) phase += 1.0
            val dn = minOf(phase, 1.0 - phase)
            if (dn < newDist) {
                newDist = dn
                newDay = d
            }
            val df = abs(phase - 0.5)
            if (df < fullDist) {
                fullDist = df
                fullDay = d
            }
        }
        if (newDay > 0) out.add(Mark("新月", newDay))
        if (fullDay > 0) out.add(Mark("满月", fullDay))

        return out.sortedBy { it.day }
    }
}
