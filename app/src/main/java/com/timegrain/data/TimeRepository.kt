package com.timegrain.data

import android.content.Context
import kotlinx.coroutines.flow.Flow

/**
 * 数据仓库：所有读写都经过这里，界面层不直接碰数据库。
 */
class TimeRepository(context: Context) {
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
        note: String = ""
    ): Long = sessionDao.insert(
        Session(
            categoryId = categoryId,
            startMillis = startMillis,
            endMillis = endMillis,
            durationMillis = (endMillis - startMillis).coerceAtLeast(0L),
            mode = mode,
            note = note
        )
    )

    suspend fun deleteSession(id: Long) = sessionDao.deleteById(id)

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

    /** 今年每一天的累计时长（按年中第几天索引） */
    suspend fun yearHeat(): Map<Int, Long> {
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

    /** 本月每天的累计时长（按月中第几天索引） */
    suspend fun monthHeat(): Map<Int, Long> {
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

    /** 累计总时长（用于里程碑） */
    suspend fun totalAllTime(): Long {
        val from = 0L
        val now = System.currentTimeMillis()
        return sessionDao.range(from, now).sumOf { it.durationMillis }
    }
}
