package com.timegrain.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "categories")
data class Category(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val colorHex: String,
    val sortOrder: Int = 0,
    val archived: Boolean = false
)

// startMillis 是高频查询条件（统计、记录页），加索引免得数据多了全表扫
@Entity(tableName = "sessions", indices = [Index("startMillis"), Index("categoryId")])
data class Session(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val categoryId: Long,
    val startMillis: Long,
    val endMillis: Long,
    val durationMillis: Long,
    val mode: Int = 0,
    val note: String = "",
    val pauseMillis: Long = 0,
    /** 结束时的自我状态：0=没评，1=累，2=一般，3=专注，4=爆棚 */
    val energy: Int = 0,
    /** 这段在做什么，可空 */
    val task: String = ""
)

/** 计时模式 */
object TimerMode {
    const val NORMAL = 0
    const val POMODORO = 1
}

/** SQL 按天汇总的结果，热力图/月历用 */
data class DayTotal(val day: Int, val total: Long)

/** 按小时汇总的状态：hour 0-23，avg 平均状态，count 样本数 */
data class HourEnergy(val hour: Int, val avg: Double, val count: Int)

/** 一条睡眠记录：入睡 → 起床。单独一张表，不混进学习记录 */
@Entity(tableName = "sleep_records", indices = [Index("wakeMillis")])
data class SleepRecord(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val bedMillis: Long,
    val wakeMillis: Long,
    val durationMillis: Long,
    /** 躺上床到真正睡着的时间，实际入睡 = bedMillis 已扣掉这段 */
    val restMillis: Long = 0L
)

/** 周报数据 */
data class WeeklyReport(    val thisWeekMillis: Long,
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
