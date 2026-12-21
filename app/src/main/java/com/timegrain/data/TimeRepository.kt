package com.timegrain.data

import android.content.Context
import androidx.room.withTransaction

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
    private val appContext = context.applicationContext
    private val categoryDao = db.categoryDao()
    private val sessionDao = db.sessionDao()
    private val sleepDao = db.sleepDao()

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
        val all = categoryDao.allIncludingArchived()
        // 重名会让备份按名字映射时混淆，直接拒绝（返回 -1）
        if (all.any { it.name == name }) return -1L
        // sortOrder 要把已归档的也算上，避免和旧分类的排序值撞车
        val maxOrder = all.maxOfOrNull { it.sortOrder } ?: -1
        return categoryDao.insert(
            Category(name = name, colorHex = colorHex, sortOrder = maxOrder + 1)
        )
    }

    /**
     * 删除分类 = 归档：从首页分类选择和设置列表里消失，
     * 但历史记录、统计、周报和备份仍保留原分类信息。
     * 至少保留一个分类，只剩最后一个时返回 false 不删。
     */
    suspend fun deleteCategory(id: Long): Boolean {
        if (categoryDao.activeCount() <= 1) return false
        categoryDao.archiveById(id)
        invalidateStatsCache()
        return true
    }

    suspend fun categorySessionCount(id: Long): Int = sessionDao.countByCategory(id)

    /** 含已归档分类：历史记录/统计/周报显示分类名用 */
    suspend fun categoriesForHistory(): List<Category> = categoryDao.allIncludingArchived()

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

    suspend fun todaySessions(): List<Session> = sessionDao.range(TimeUtils.startOfDay(), System.currentTimeMillis())

    // 今天/本周/本月 只要总和，直接 SQL 求和，不读明细
    suspend fun todayTotal(): Long =
        sessionDao.sumBetween(TimeUtils.startOfDay(), System.currentTimeMillis())

    suspend fun weekTotal(): Long =
        sessionDao.sumBetween(TimeUtils.startOfWeek(), System.currentTimeMillis())

    suspend fun monthTotal(): Long =
        sessionDao.sumBetween(TimeUtils.startOfMonth(), System.currentTimeMillis())

    private var cachedHeat: Map<Int, Long>? = null
    private var cachedHeatAt = 0L
    private var cachedMonthHeat: Map<Int, Long>? = null
    private var cachedMonthHeatAt = 0L

    /** 今年每一天的累计时长（按年中第几天索引），SQL 聚合 + 10 分钟缓存 */
    suspend fun yearHeat(): Map<Int, Long> {
        val now = System.currentTimeMillis()
        cachedHeat?.let { if (now - cachedHeatAt < 10 * 60_000L) return it }
        val result = sessionDao.dayTotalsByYear(TimeUtils.startOfYear(), now)
            .associate { it.day to it.total }
        cachedHeat = result
        cachedHeatAt = now
        return result
    }

    /** 本月每天的累计时长（按月中第几天索引），SQL 聚合 + 10 分钟缓存 */
    suspend fun monthHeat(): Map<Int, Long> {
        val now = System.currentTimeMillis()
        cachedMonthHeat?.let { if (now - cachedMonthHeatAt < 10 * 60_000L) return it }
        val result = sessionDao.dayTotalsByMonth(TimeUtils.startOfMonth(), now)
            .associate { it.day to it.total }
        cachedMonthHeat = result
        cachedMonthHeatAt = now
        return result
    }

    /** 记录页只要最近 200 条，SQL 排序截断，数据多了也不卡 */
    suspend fun recentSessions(from: Long, limit: Int = 200): List<Session> =
        sessionDao.recentSince(from, limit)

    /** 连续打卡天数（截至今天，或昨天） */
    suspend fun streak(): Int = streakFromDays(recentDays())

    private suspend fun recentDays(): Set<String> {
        val from = System.currentTimeMillis() - 366L * 24 * 3600 * 1000
        return sessionDao.recentDayKeys(from).toHashSet()
    }

    private fun streakFromDays(days: Set<String>): Int {
        if (days.isEmpty()) return 0
        var streak = 0
        val cal = java.util.Calendar.getInstance()
        // 今天还没记就从昨天开始数，早上打开不算断签
        if (!days.contains(TimeUtils.dateKey(cal.timeInMillis))) {
            cal.add(java.util.Calendar.DAY_OF_YEAR, -1)
        }
        while (days.contains(TimeUtils.dateKey(cal.timeInMillis))) {
            streak++
            cal.add(java.util.Calendar.DAY_OF_YEAR, -1)
        }
        return streak
    }

    /** 成就统计：SQL 聚合，不把每条记录都建成对象 */
    suspend fun achievementStats(): AchievementStats {
        val sleeps = runCatching { sleepDao.allRecords() }.getOrDefault(emptyList())
        // 两个睡眠连续天数一次算完，少做一遍分组排序
        val (sleepStreak, earlySleepStreak) = SleepAnalysis.streaks(sleeps)
        return AchievementStats(
            totalMillis = sessionDao.totalMillis(),
            streak = streakFromDays(recentDays()),
            maxDayMillis = sessionDao.maxDayMillis(),
            sessionCount = sessionDao.totalCount(),
            sleepStreak = sleepStreak,
            earlySleepStreak = earlySleepStreak
        )
    }

    /** 生成本周周报：和上周比、最佳日、最投入的分类 */
    suspend fun weeklyReport(): WeeklyReport {
        // 和首页周报标识用同一个起点，跨年不会错位
        val weekStart = TimeUtils.startOfWeek()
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
        val catName = topCat?.let { e -> categoriesForHistory().find { it.id == e.key }?.name } ?: "—"
        val catMillis = topCat?.value ?: 0L

        // 睡眠：按起床日归夜，只算本周（周一到现在）
        val sleepThisWeek = runCatching { sleepDao.since(weekStart) }
            .getOrDefault(emptyList())
            .filter { it.wakeMillis <= now }
        val sleepNights = SleepAnalysis.nights(sleepThisWeek)
        val sleepAvg = if (sleepNights.isEmpty()) 0L else sleepNights.sumOf { it.durationMillis } / sleepNights.size
        val sleepGoalMinutes = Prefs.sleepGoalMinutes(appContext)
        val sleepGoalNights = sleepNights.count { it.durationMillis >= sleepGoalMinutes * 60_000L }

        return WeeklyReport(
            thisWeekMillis = thisWeek.sumOf { it.durationMillis },
            lastWeekMillis = lastWeek.sumOf { it.durationMillis },
            activeDays = dayMap.size,
            bestDayLabel = bestDayLabel,
            bestDayMillis = bestDayMillis,
            topCategoryName = catName,
            topCategoryMillis = catMillis,
            sleepNights = sleepNights.size,
            sleepAvgMillis = sleepAvg,
            sleepGoalNights = sleepGoalNights,
            sleepGoalMinutes = sleepGoalMinutes
        )
    }

    /** 累计总时长（用于里程碑），SQL 求和不再逐条累加 */
    suspend fun totalAllTime(): Long = sessionDao.totalMillis()

    // ---------- 睡眠（独立存储，不算进学习统计） ----------

    suspend fun addSleep(bedMillis: Long, wakeMillis: Long, restMillis: Long = 0L, quality: Int = 0): Long = sleepDao.insert(
        SleepRecord(
            bedMillis = bedMillis,
            wakeMillis = wakeMillis,
            durationMillis = (wakeMillis - bedMillis).coerceAtLeast(0L),
            restMillis = restMillis,
            quality = quality.coerceIn(0, 5)
        )
    )

    /** 只改一条睡眠记录的起床自评（0 = 清掉） */
    suspend fun updateSleepQuality(id: Long, quality: Int) =
        sleepDao.updateQuality(id, quality.coerceIn(0, 5))

    /** 编辑一条睡眠记录（手动补记/改时间） */
    suspend fun updateSleep(id: Long, bedMillis: Long, wakeMillis: Long, restMillis: Long, quality: Int) {
        sleepDao.update(
            id = id,
            bedMillis = bedMillis,
            wakeMillis = wakeMillis,
            durationMillis = (wakeMillis - bedMillis).coerceAtLeast(0L),
            restMillis = restMillis.coerceAtLeast(0L),
            quality = quality.coerceIn(0, 5)
        )
    }

    /** 最近若干天起床的睡眠记录，按起床时间正序 */
    suspend fun sleepSince(from: Long): List<SleepRecord> = sleepDao.since(from)

    /** 最近的睡眠记录，按起床时间倒序 */
    suspend fun recentSleeps(limit: Int = 30): List<SleepRecord> = sleepDao.recent(limit)

    suspend fun latestSleep(): SleepRecord? = sleepDao.latest()

    suspend fun deleteSleep(id: Long) = sleepDao.deleteById(id)

    suspend fun sleepCount(): Int = sleepDao.count()

    suspend fun sleepTotalMillis(): Long = sleepDao.totalMillis()

    // ---------- 「使用数据」导出用 ----------

    suspend fun pomodoroCount(): Int = sessionDao.pomodoroCount()

    suspend fun pausedCount(): Int = sessionDao.pausedCount()

    suspend fun pauseTotalMillis(): Long = sessionDao.pauseTotalMillis()

    // ---------- 结束补记 / 状态统计 ----------

    suspend fun updateSessionMeta(id: Long, energy: Int, task: String) {
        sessionDao.updateMeta(id, energy, task)
    }

    suspend fun latestSession(): Session? = sessionDao.latest()

    suspend fun energyByHour(): List<HourEnergy> = sessionDao.energyByHour()

    // ---------- 备份 / 恢复 ----------

    suspend fun allCategoriesForBackup(): List<Category> = categoryDao.allIncludingArchived()

    suspend fun allSessionsForBackup(): List<Session> = sessionDao.allSessions()

    suspend fun allSleepForBackup(): List<SleepRecord> = sleepDao.allRecords()

    /**
     * 覆盖导入：清空学习记录和睡眠，按名字重建分类映射。
     * sessions 里每项带着分类名，导入时映射到（可能新插入的）分类 id。
     */
    suspend fun importData(
        categories: List<Category>,
        sessions: List<Pair<String, Session>>,
        sleeps: List<SleepRecord>
    ) {
        db.withTransaction {
            sessionDao.clearAll()
            sleepDao.clearAll()
            val existing = categoryDao.allIncludingArchived().associateBy { it.name }
            val nameToId = HashMap<String, Long>()
            categories.forEach { c ->
                val old = existing[c.name]
                if (old != null) {
                    // 同名分类沿用 id，但归档状态/颜色/排序以备份为准（导入旧备份能把删掉的分类恢复回来）
                    categoryDao.updateMeta(old.id, c.colorHex, c.sortOrder, c.archived)
                    nameToId[c.name] = old.id
                } else {
                    nameToId[c.name] = categoryDao.insert(
                        Category(name = c.name, colorHex = c.colorHex, sortOrder = c.sortOrder, archived = c.archived)
                    )
                }
            }
            val fallback = nameToId.values.firstOrNull()
                ?: categoryDao.insert(Category(name = "学习", colorHex = "#89B4FA", sortOrder = 0))
            sessions.forEach { (name, s) ->
                sessionDao.insert(s.copy(id = 0, categoryId = nameToId[name] ?: fallback))
            }
            sleeps.forEach { sleepDao.insert(it.copy(id = 0)) }
        }
        invalidateStatsCache()
    }
}
