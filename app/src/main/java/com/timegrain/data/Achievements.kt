package com.timegrain.data

import android.content.Context

/** 成就定义：id 是持久化标识，改了 id 会让已提示记录失效 */
data class AchievementDef(
    val id: String,
    val title: String,
    val desc: String,
    val emoji: String,
    val check: (AchievementStats) -> Boolean
)

object Achievements {
    val all = listOf(
        AchievementDef("h1", "起步", "累计 1 小时", "🌱") { it.totalMillis >= 3_600_000L },
        AchievementDef("h10", "渐入佳境", "累计 10 小时", "🌿") { it.totalMillis >= 10 * 3_600_000L },
        AchievementDef("h50", "小有所成", "累计 50 小时", "🌳") { it.totalMillis >= 50 * 3_600_000L },
        AchievementDef("h100", "破百", "累计 100 小时", "🏅") { it.totalMillis >= 100 * 3_600_000L },
        AchievementDef("h500", "五百小时", "累计 500 小时", "👑") { it.totalMillis >= 500 * 3_600_000L },
        AchievementDef("s3", "三天不断", "连续记录 3 天", "🔥") { it.streak >= 3 },
        AchievementDef("s7", "一周不断", "连续记录 7 天", "⚡") { it.streak >= 7 },
        AchievementDef("s30", "三十天", "连续记录 30 天", "💎") { it.streak >= 30 },
        AchievementDef("d4", "专注四小时", "单日累计 4 小时", "🎯") { it.maxDayMillis >= 4 * 3_600_000L },
        AchievementDef("d8", "埋头八小时", "单日累计 8 小时", "🏆") { it.maxDayMillis >= 8 * 3_600_000L },
        AchievementDef("c100", "一百次计时", "完成 100 次计时", "⏱️") { it.sessionCount >= 100 },
        AchievementDef("sleep3", "晚安三连", "连续记录 3 晚睡眠", "🌙") { it.sleepStreak >= 3 },
        AchievementDef("sleep7", "安睡一周", "连续记录 7 晚睡眠", "🛌") { it.sleepStreak >= 7 },
        AchievementDef("early3", "早睡三连", "连续 3 晚在 23:30 前入睡", "🌜") { it.earlySleepStreak >= 3 },
        AchievementDef("early7", "早睡一周", "连续 7 晚在 23:30 前入睡", "🌟") { it.earlySleepStreak >= 7 }
    )

    fun byId(id: String): AchievementDef? = all.find { it.id == id }

    fun unlocked(stats: AchievementStats): List<AchievementDef> = all.filter { it.check(stats) }
}

/**
 * 成就解锁追踪。
 *
 * 为什么需要它：以前成就只在打开成就页时现算，没有「已经提示过」的记录，
 * 所以分辨不出哪个是刚解锁的。这里用 Prefs 记一份已提示 id。
 *
 * 首次运行会静默建基线（把当前已达成的全记为已提示），避免老用户升级后
 * 一次弹一堆旧成就；之后只报新增的。
 */
object AchievementTracker {

    /** 新装/升级后第一次跑，把当前已达成的成就静默记下，不弹提示 */
    suspend fun ensureBaseline(context: Context, stats: AchievementStats) {
        if (Prefs.achievementInitialized(context)) return
        Prefs.setAwardedIds(context, Achievements.unlocked(stats).map { it.id }.toSet())
        Prefs.setAchievementInitialized(context, true)
    }

    /** 内部先查标志再算，避免每次进首页都白扫一遍数据库 */
    suspend fun ensureBaseline(context: Context) {
        if (Prefs.achievementInitialized(context)) return
        val stats = runCatching { TimeRepository.get(context).achievementStats() }.getOrNull()
            ?: return
        ensureBaseline(context, stats)
    }

    /**
     * 结算后调用：找出这次新解锁的成就并计入已提示。
     * 后台（服务）调用时同样算，返回值交给调用方决定是弹卡还是写待提示。
     */
    suspend fun detect(context: Context): List<AchievementDef> {
        val stats = runCatching { TimeRepository.get(context).achievementStats() }.getOrNull()
            ?: return emptyList()
        // 还没建基线（比如服务比界面先跑到），先补上，这一轮不弹
        if (!Prefs.achievementInitialized(context)) {
            ensureBaseline(context, stats)
            return emptyList()
        }
        val awarded = Prefs.awardedIds(context)
        val fresh = Achievements.unlocked(stats).filter { it.id !in awarded }
        if (fresh.isNotEmpty()) {
            Prefs.setAwardedIds(context, awarded + fresh.map { it.id })
        }
        return fresh
    }

    /** 服务在后台结算时，把新解锁存成待提示，等 App 回到前台再弹 */
    fun pushPending(context: Context, defs: List<AchievementDef>) {
        if (defs.isEmpty()) return
        Prefs.addPendingAwardIds(context, defs.map { it.id })
    }

    /** App 回到前台时取走待提示的成就（取完即清空） */
    fun consumePending(context: Context): List<AchievementDef> {
        val ids = Prefs.pendingAwardIds(context)
        if (ids.isEmpty()) return emptyList()
        Prefs.clearPendingAwardIds(context)
        // Set 本身没有顺序，按成就定义的顺序排，先弹大的再弹小的
        return Achievements.all.filter { it.id in ids }
    }
}
