package com.timegrain.data

import android.content.Context
import kotlinx.coroutines.flow.Flow

/**
 * 数据仓库：所有读写都经过这里，界面层不直接碰数据库。
 */
class TimeRepository private constructor(context: Context) {

    companion object {
        @Volatile
        private var INSTANCE: TimeRepository? = null

        fun get(context: Context): TimeRepository =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: TimeRepository(context.applicationContext).also { INSTANCE = it }
            }
    }
    private val db = AppDatabase.get(context)
    private val categoryDao = db.categoryDao()
    private val sessionDao = db.sessionDao()

    fun observeCategories(): Flow<List<Category>> = categoryDao.observeAll()
    fun observeRecent(limit: Int = 200): Flow<List<Session>> = sessionDao.observeRecent(limit)

    suspend fun ensureDefaults() {
        if (categoryDao.count() == 0) {
            categoryDao.insert(Category(name = "学习", colorHex = "#89B4FA", sortOrder = 0))
            categoryDao.insert(Category(name = "工作", colorHex = "#CBA6F7", sortOrder = 1))
            categoryDao.insert(Category(name = "阅读", colorHex = "#A6E3A1", sortOrder = 2))
            categoryDao.insert(Category(name = "运动", colorHex = "#FAB387", sortOrder = 3))
        }
    }

    suspend fun categories(): List<Category> = categoryDao.all()

    suspend fun addCategory(name: String, colorHex: String): Long {
        val list = categoryDao.all()
        return categoryDao.insert(
            Category(name = name, colorHex = colorHex, sortOrder = list.size)
        )
    }

    suspend fun updateCategory(c: Category) = categoryDao.update(c)

    suspend fun addSession(
        categoryId: Long,
        startMillis: Long,
        endMillis: Long,
        mode: Int,
        note: String = "",
        pauseMillis: Long = 0L
    ): Long {
        invalidateStatsCache()
        return sessionDao.insert(
            Session(
                categoryId = categoryId,
                startMillis = startMillis,
                endMillis = endMillis,
                durationMillis = (endMillis - startMillis).coerceAtLeast(0L),
                mode = mode,
                note = note,
                pauseMillis = pauseMillis
            )
        )
    }

    /** 数据变了就把热力图/月历的缓存丢掉，别让统计页显示旧数 */
    private fun invalidateStatsCache() {
        cachedHeat = null
        cachedHeatAt = 0L
        cachedMonthHeat = null
        cachedMonthHeatAt = 0L
    }

    suspend fun deleteSession(id: Long) {
        invalidateStatsCache()
        sessionDao.deleteById(id)
    }

    suspend fun sessionsBetween(from: Long, to: Long): List<Session> =
        sessionDao.range(from, to)

    suspend fun todaySessions(): List<Session> = sessionDao.range(TimeUtils.startOfDay(), System.currentTimeMillis())

    suspend fun todayTotal(): Long = todaySessions().sumOf { it.durationMillis }

    suspend fun weekTotal(): Long {
        val from = TimeUtils.startOfWeek()
        val now = System.currentTimeMillis()
        return sessionDao.range(from, now).sumOf { it.durationMillis }
    }

    suspend fun monthTotal(): Long {
        val from = TimeUtils.startOfMonth()
        val now = System.currentTimeMillis()
        return sessionDao.range(from, now).sumOf { it.durationMillis }
    }

    private var cachedHeat: Map<Int, Long>? = null
    private var cachedHeatAt = 0L
    private var cachedMonthHeat: Map<Int, Long>? = null
    private var cachedMonthHeatAt = 0L

    /** 今年每一天的累计时长（按年中第几天索引），10 分钟内复用 */
    suspend fun yearHeat(): Map<Int, Long> {
        val now = System.currentTimeMillis()
        cachedHeat?.let { if (now - cachedHeatAt < 10 * 60_000L) return it }
        val result = computeYearHeat()
        cachedHeat = result
        cachedHeatAt = now
        return result
    }

    private suspend fun computeYearHeat(): Map<Int, Long> {
        val from = TimeUtils.startOfYear()
        val now = System.currentTimeMillis()
        val sessions = sessionDao.range(from, now)
        val cal = java.util.Calendar.getInstance()
        val map = HashMap<Int, Long>()
        sessions.forEach { s ->
            cal.timeInMillis = s.startMillis
            val doy = cal.get(java.util.Calendar.DAY_OF_YEAR)
            map[doy] = (map[doy] ?: 0L) + s.durationMillis
        }
        return map
    }

    /** 本月每天的累计时长（按月中第几天索引），10 分钟内复用 */
    suspend fun monthHeat(): Map<Int, Long> {
        val now = System.currentTimeMillis()
        cachedMonthHeat?.let { if (now - cachedMonthHeatAt < 10 * 60_000L) return it }
        val result = computeMonthHeat()
        cachedMonthHeat = result
        cachedMonthHeatAt = now
        return result
    }

    private suspend fun computeMonthHeat(): Map<Int, Long> {
        val from = TimeUtils.startOfMonth()
        val now = System.currentTimeMillis()
        val sessions = sessionDao.range(from, now)
        val cal = java.util.Calendar.getInstance()
        val map = HashMap<Int, Long>()
        sessions.forEach { s ->
            cal.timeInMillis = s.startMillis
            val d = cal.get(java.util.Calendar.DAY_OF_MONTH)
            map[d] = (map[d] ?: 0L) + s.durationMillis
        }
        return map
    }

    /** 成就统计：一次全量查询算完，避免三次扫描 */
    suspend fun achievementStats(): AchievementStats {
        val sessions = sessionDao.range(0L, System.currentTimeMillis())
        val total = sessions.sumOf { it.durationMillis }
        val dayMap = HashMap<String, Long>()
        sessions.forEach { s ->
            val k = TimeUtils.dateKey(s.startMillis)
            dayMap[k] = (dayMap[k] ?: 0L) + s.durationMillis
        }
        val maxDay = dayMap.values.maxOrNull() ?: 0L
        var streak = 0
        val cal = java.util.Calendar.getInstance()
        while (true) {
            val key = TimeUtils.dateKey(cal.timeInMillis)
            if (dayMap.containsKey(key)) {
                streak++
                cal.add(java.util.Calendar.DAY_OF_YEAR, -1)
            } else {
                if (streak == 0) {
                    cal.add(java.util.Calendar.DAY_OF_YEAR, -1)
                    if (dayMap.containsKey(TimeUtils.dateKey(cal.timeInMillis))) {
                        streak++
                        cal.add(java.util.Calendar.DAY_OF_YEAR, -1)
                        continue
                    }
                }
                break
            }
        }
        return AchievementStats(total, streak, maxDay, sessions.size)
    }

    /** 生成本周周报：和上周比、最佳日、最投入的分类 */
    suspend fun weeklyReport(): WeeklyReport {
        val cal = java.util.Calendar.getInstance()
        cal.firstDayOfWeek = java.util.Calendar.MONDAY
        cal.set(java.util.Calendar.DAY_OF_WEEK, java.util.Calendar.MONDAY)
        cal.set(java.util.Calendar.HOUR_OF_DAY, 0)
        cal.set(java.util.Calendar.MINUTE, 0)
        cal.set(java.util.Calendar.SECOND, 0)
        cal.set(java.util.Calendar.MILLISECOND, 0)
        val weekStart = cal.timeInMillis
        val now = System.currentTimeMillis()
        val lastWeekStart = weekStart - 7L * 24 * 3600 * 1000

        val thisWeek = sessionDao.range(weekStart, now)
        val lastWeek = sessionDao.range(lastWeekStart, weekStart)

        // 本周每天
        val dayMap = HashMap<Int, Long>()
        val cal2 = java.util.Calendar.getInstance()
        thisWeek.forEach { s ->
            cal2.timeInMillis = s.startMillis
            val d = cal2.get(java.util.Calendar.DAY_OF_WEEK)
            dayMap[d] = (dayMap[d] ?: 0L) + s.durationMillis
        }
        val bestEntry = dayMap.maxByOrNull { it.value }
        val weekNames = arrayOf("周日", "周一", "周二", "周三", "周四", "周五", "周六")
        val bestDayLabel = bestEntry?.let { weekNames[it.key - 1] } ?: "—"
        val bestDayMillis = bestEntry?.value ?: 0L

        // 最投入的分类
        val catTotals = thisWeek.groupBy { it.categoryId }
            .mapValues { e -> e.value.sumOf { it.durationMillis } }
        val topCat = catTotals.maxByOrNull { it.value }
        val catName = topCat?.let { e -> categories().find { it.id == e.key }?.name } ?: "—"
        val catMillis = topCat?.value ?: 0L

        return WeeklyReport(
            thisWeekMillis = thisWeek.sumOf { it.durationMillis },
            lastWeekMillis = lastWeek.sumOf { it.durationMillis },
            activeDays = dayMap.size,
            bestDayLabel = bestDayLabel,
            bestDayMillis = bestDayMillis,
            topCategoryName = catName,
            topCategoryMillis = catMillis
        )
    }

    /** 连续打卡天数（截至今天，或昨天） */
    suspend fun streak(): Int {
        val days = HashSet<String>()
        val from = System.currentTimeMillis() - 366L * 24 * 3600 * 1000
        val sessions = sessionDao.range(from, System.currentTimeMillis())
        sessions.forEach { days.add(TimeUtils.dateKey(it.startMillis)) }
        if (days.isEmpty()) return 0
        var streak = 0
        val cal = java.util.Calendar.getInstance()
        while (true) {
            val key = TimeUtils.dateKey(cal.timeInMillis)
            if (days.contains(key)) {
                streak++
                cal.add(java.util.Calendar.DAY_OF_YEAR, -1)
            } else {
                if (streak == 0) {
                    cal.add(java.util.Calendar.DAY_OF_YEAR, -1)
                    val key2 = TimeUtils.dateKey(cal.timeInMillis)
                    if (days.contains(key2)) {
                        streak++
                        cal.add(java.util.Calendar.DAY_OF_YEAR, -1)
                        continue
                    }
                }
                break
            }
        }
        return streak
    }

    /** 累计总时长（用于里程碑），不扫 1970 到现在 */
    suspend fun totalAllTime(): Long {
        val cal = java.util.Calendar.getInstance()
        cal.add(java.util.Calendar.YEAR, -5)
        val from = cal.timeInMillis
        val now = System.currentTimeMillis()
        return sessionDao.range(from, now).sumOf { it.durationMillis }
    }
}
