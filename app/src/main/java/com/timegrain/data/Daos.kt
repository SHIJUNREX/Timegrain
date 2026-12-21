package com.timegrain.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query

@Dao
interface CategoryDao {
    @Query("SELECT * FROM categories WHERE archived = 0 ORDER BY sortOrder, id")
    suspend fun all(): List<Category>

    @Query("SELECT * FROM categories ORDER BY id ASC")
    suspend fun allIncludingArchived(): List<Category>

    @Query("SELECT COUNT(*) FROM categories")
    suspend fun count(): Int

    @Insert
    suspend fun insert(c: Category): Long

    /** 软删除：归档后不再出现在可选分类里，但历史记录还能按 id 找到它 */
    @Query("UPDATE categories SET archived = 1 WHERE id = :id")
    suspend fun archiveById(id: Long)

    /** 未归档分类数量（至少保留一个） */
    @Query("SELECT COUNT(*) FROM categories WHERE archived = 0")
    suspend fun activeCount(): Int

    /** 恢复备份时同步同名分类的颜色/排序/归档状态 */
    @Query("UPDATE categories SET colorHex = :colorHex, sortOrder = :sortOrder, archived = :archived WHERE id = :id")
    suspend fun updateMeta(id: Long, colorHex: String, sortOrder: Int, archived: Boolean)
}

@Dao
interface SessionDao {
    @Insert
    suspend fun insert(s: Session): Long

    @Query("SELECT * FROM sessions WHERE startMillis >= :from AND startMillis < :to ORDER BY startMillis ASC")
    suspend fun range(from: Long, to: Long): List<Session>

    /** 记录页只要最近的若干条，交给 SQL 排序截断，别把整年读进内存再筛 */
    @Query("SELECT * FROM sessions WHERE startMillis >= :from ORDER BY startMillis DESC LIMIT :limit")
    suspend fun recentSince(from: Long, limit: Int): List<Session>

    @Query("SELECT * FROM sessions WHERE id = :id")
    suspend fun byId(id: Long): Session?

    @Query("DELETE FROM sessions WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("SELECT COUNT(*) FROM sessions WHERE categoryId = :id")
    suspend fun countByCategory(id: Long): Int

    /** 成就统计走 SQL 聚合，不把每条记录都变成对象 */
    @Query("SELECT COALESCE(SUM(durationMillis), 0) FROM sessions")
    suspend fun totalMillis(): Long

    @Query("SELECT COUNT(*) FROM sessions")
    suspend fun totalCount(): Int

    @Query(
        "SELECT COALESCE(MAX(dayTotal), 0) FROM (" +
            "SELECT SUM(durationMillis) AS dayTotal FROM sessions " +
            "GROUP BY strftime('%Y%m%d', startMillis / 1000, 'unixepoch', 'localtime'))"
    )
    suspend fun maxDayMillis(): Long

    /** 最近有记录的日期（yyyyMMdd），算连续天数用，走 startMillis 索引 */
    @Query(
        "SELECT DISTINCT strftime('%Y%m%d', startMillis / 1000, 'unixepoch', 'localtime') AS dayKey " +
            "FROM sessions WHERE startMillis >= :from ORDER BY dayKey DESC LIMIT 400"
    )
    suspend fun recentDayKeys(from: Long): List<String>

    /** 区间内每天的总时长（按年内第几天），SQL 聚合，不把明细搬进内存 */
    @Query(
        "SELECT CAST(strftime('%j', startMillis / 1000, 'unixepoch', 'localtime') AS INTEGER) AS day, " +
            "SUM(durationMillis) AS total FROM sessions " +
            "WHERE startMillis >= :from AND startMillis < :to GROUP BY day"
    )
    suspend fun dayTotalsByYear(from: Long, to: Long): List<DayTotal>

    /** 区间内每天的总时长（按月中第几天），SQL 聚合 */
    @Query(
        "SELECT CAST(strftime('%d', startMillis / 1000, 'unixepoch', 'localtime') AS INTEGER) AS day, " +
            "SUM(durationMillis) AS total FROM sessions " +
            "WHERE startMillis >= :from AND startMillis < :to GROUP BY day"
    )
    suspend fun dayTotalsByMonth(from: Long, to: Long): List<DayTotal>

    /** 区间总时长，直接 SQL 求和，数据多了也不用拉行 */
    @Query("SELECT COALESCE(SUM(durationMillis), 0) FROM sessions WHERE startMillis >= :from AND startMillis < :to")
    suspend fun sumBetween(from: Long, to: Long): Long

    // 结束补记
    @Query("UPDATE sessions SET energy = :energy, task = :task WHERE id = :id")
    suspend fun updateMeta(id: Long, energy: Int, task: String)

    /** 最近一条记录，后台自动收工后用来补记 */
    @Query("SELECT * FROM sessions ORDER BY id DESC LIMIT 1")
    suspend fun latest(): Session?

    /** 按小时平均状态，只算评过分的 */
    @Query(
        "SELECT CAST(strftime('%H', startMillis / 1000, 'unixepoch', 'localtime') AS INTEGER) AS hour, " +
            "AVG(energy) AS avg, COUNT(*) AS \"count\" " +
            "FROM sessions WHERE energy > 0 GROUP BY hour ORDER BY hour"
    )
    suspend fun energyByHour(): List<HourEnergy>

    // 备份用
    @Query("SELECT * FROM sessions ORDER BY id ASC")
    suspend fun allSessions(): List<Session>

    @Query("DELETE FROM sessions")
    suspend fun clearAll()

    /** 「使用数据」用：番茄钟条数、有暂停的条数、暂停累计 */
    @Query("SELECT COUNT(*) FROM sessions WHERE mode = 1")
    suspend fun pomodoroCount(): Int

    @Query("SELECT COUNT(*) FROM sessions WHERE pauseMillis > 0")
    suspend fun pausedCount(): Int

    @Query("SELECT COALESCE(SUM(pauseMillis), 0) FROM sessions")
    suspend fun pauseTotalMillis(): Long
}

@Dao
interface SleepDao {
    @Insert
    suspend fun insert(r: SleepRecord): Long

    /** 只改起床自评（0 = 清掉评价） */
    @Query("UPDATE sleep_records SET quality = :quality WHERE id = :id")
    suspend fun updateQuality(id: Long, quality: Int)

    /** 编辑一条睡眠记录（补记时改时间/入睡用时/自评） */
    @Query(
        "UPDATE sleep_records SET bedMillis = :bedMillis, wakeMillis = :wakeMillis, " +
            "durationMillis = :durationMillis, restMillis = :restMillis, quality = :quality WHERE id = :id"
    )
    suspend fun update(
        id: Long,
        bedMillis: Long,
        wakeMillis: Long,
        durationMillis: Long,
        restMillis: Long,
        quality: Int
    )

    @Query("SELECT * FROM sleep_records WHERE wakeMillis >= :from ORDER BY wakeMillis ASC")
    suspend fun since(from: Long): List<SleepRecord>

    @Query("SELECT * FROM sleep_records ORDER BY wakeMillis DESC LIMIT :limit")
    suspend fun recent(limit: Int): List<SleepRecord>

    @Query("SELECT * FROM sleep_records ORDER BY wakeMillis DESC LIMIT 1")
    suspend fun latest(): SleepRecord?

    @Query("DELETE FROM sleep_records WHERE id = :id")
    suspend fun deleteById(id: Long)

    /** 睡眠总条数和总时长，「使用数据」里报准确的数 */
    @Query("SELECT COUNT(*) FROM sleep_records")
    suspend fun count(): Int

    @Query("SELECT COALESCE(SUM(durationMillis), 0) FROM sleep_records")
    suspend fun totalMillis(): Long

    // 备份用
    @Query("SELECT * FROM sleep_records ORDER BY id ASC")
    suspend fun allRecords(): List<SleepRecord>

    @Query("DELETE FROM sleep_records")
    suspend fun clearAll()
}
