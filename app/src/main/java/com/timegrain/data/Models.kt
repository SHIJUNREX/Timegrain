package com.timegrain.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "categories")
data class Category(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val colorHex: String,
    val sortOrder: Int = 0,
    val archived: Boolean = false
)

@Entity(tableName = "sessions")
data class Session(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val categoryId: Long,
    val startMillis: Long,
    val endMillis: Long,
    val durationMillis: Long,
    val mode: Int = 0,
    val note: String = "",
    val pauseMillis: Long = 0
)

/** 计时模式 */
object TimerMode {
    const val NORMAL = 0
    const val POMODORO = 1
}

/** 今日/区间汇总 */
data class RangeSummary(
    val totalMillis: Long,
    val byCategory: Map<Long, Long>,
    val sessions: Int
)

/** 热力图单日数据 */
data class HeatDay(val dayOfYear: Int, val millis: Long)


/** 周报数据 */
data class WeeklyReport(
    val thisWeekMillis: Long,
    val lastWeekMillis: Long,
    val activeDays: Int,
    val bestDayLabel: String,
    val bestDayMillis: Long,
    val topCategoryName: String,
    val topCategoryMillis: Long
)


/** 成就统计，一次查询算完 */
data class AchievementStats(
    val totalMillis: Long,
    val streak: Int,
    val maxDayMillis: Long,
    val sessionCount: Int
)
