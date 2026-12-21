package com.timegrain.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/**
 * 数据备份：分类 / 学习记录 / 睡眠记录 / 设置打包成 JSON。
 * 用系统文件选择器保存和读取，不需要存储权限，不联网。
 */
object Backup {

    private const val FORMAT_VERSION = 1

    /** 导出成 JSON 文本 */
    suspend fun exportJson(context: Context): String {
        val repo = TimeRepository.get(context)
        val categories = repo.allCategoriesForBackup()
        val sessions = repo.allSessionsForBackup()
        val sleeps = repo.allSleepForBackup()
        val categoryName = categories.associate { it.id to it.name }

        val root = JSONObject()
            .put("app", "TimeGrain")
            .put("format", FORMAT_VERSION)
            .put("exportedAt", System.currentTimeMillis())

        val catArr = JSONArray()
        categories.forEach { c ->
            catArr.put(
                JSONObject()
                    .put("name", c.name)
                    .put("colorHex", c.colorHex)
                    .put("sortOrder", c.sortOrder)
                    .put("archived", c.archived)
            )
        }
        root.put("categories", catArr)

        val sesArr = JSONArray()
        sessions.forEach { s ->
            sesArr.put(
                JSONObject()
                    .put("categoryName", categoryName[s.categoryId] ?: "")
                    .put("startMillis", s.startMillis)
                    .put("endMillis", s.endMillis)
                    .put("durationMillis", s.durationMillis)
                    .put("mode", s.mode)
                    .put("note", s.note)
                    .put("pauseMillis", s.pauseMillis)
                    .put("energy", s.energy)
                    .put("task", s.task)
            )
        }
        root.put("sessions", sesArr)

        val sleepArr = JSONArray()
        sleeps.forEach { s ->
            sleepArr.put(
                JSONObject()
                    .put("bedMillis", s.bedMillis)
                    .put("wakeMillis", s.wakeMillis)
                    .put("durationMillis", s.durationMillis)
                    .put("restMillis", s.restMillis)
                    .put("quality", s.quality)
            )
        }
        root.put("sleepRecords", sleepArr)

        root.put(
            "settings",
            JSONObject()
                .put("dailyGoal", Prefs.dailyGoal(context))
                .put("pomoMinutes", Prefs.pomoMinutes(context))
                .put("breakMinutes", Prefs.breakMinutes(context))
                .put("pauseTimeout", Prefs.pauseTimeout(context))
                .put("themeMode", Prefs.themeMode(context))
                .put("defaultMode", Prefs.defaultMode(context))
                .put("annualGoalEnabled", Prefs.annualGoalEnabled(context))
                .put("annualGoal", Prefs.annualGoal(context))
                .put("sleepGoalMinutes", Prefs.sleepGoalMinutes(context))
                .put("sleepQualityPrompt", Prefs.sleepQualityPromptEnabled(context))
        )

        return root.toString(2)
    }

    /**
     * 覆盖导入：会清掉当前的学习记录和睡眠记录，再写入备份里的数据。
     * 分类按名字复用，不会重复建。
     */
    suspend fun importJson(context: Context, text: String): String {
        val root = try {
            JSONObject(text)
        } catch (t: Throwable) {
            throw IllegalArgumentException("文件内容不是有效的 JSON")
        }
        if (root.optString("app") != "TimeGrain") {
            throw IllegalArgumentException("这不是 TimeGrain 的备份文件")
        }

        val catArr = root.optJSONArray("categories")
        val categories = (0 until (catArr?.length() ?: 0)).mapNotNull { i ->
            val o = catArr?.optJSONObject(i) ?: return@mapNotNull null
            Category(
                name = o.optString("name", "未命名"),
                colorHex = o.optString("colorHex", "#89B4FA"),
                sortOrder = o.optInt("sortOrder", 0),
                archived = o.optBoolean("archived", false)
            )
        }

        val sesArr = root.optJSONArray("sessions")
        val sessions = (0 until (sesArr?.length() ?: 0)).mapNotNull { i ->
            val o = sesArr?.optJSONObject(i) ?: return@mapNotNull null
            o.optString("categoryName", "") to Session(
                categoryId = 0,
                startMillis = o.optLong("startMillis"),
                endMillis = o.optLong("endMillis"),
                durationMillis = o.optLong("durationMillis"),
                mode = o.optInt("mode", 0),
                note = o.optString("note", ""),
                pauseMillis = o.optLong("pauseMillis", 0),
                energy = o.optInt("energy", 0),
                task = o.optString("task", "")
            )
        }

        val sleepArr = root.optJSONArray("sleepRecords")
        val sleeps = (0 until (sleepArr?.length() ?: 0)).mapNotNull { i ->
            val o = sleepArr?.optJSONObject(i) ?: return@mapNotNull null
            SleepRecord(
                bedMillis = o.optLong("bedMillis"),
                wakeMillis = o.optLong("wakeMillis"),
                durationMillis = o.optLong("durationMillis"),
                restMillis = o.optLong("restMillis", 0),
                quality = o.optInt("quality", 0)
            )
        }

        root.optJSONObject("settings")?.let { s ->
            if (s.has("dailyGoal")) Prefs.setDailyGoal(context, s.optInt("dailyGoal"))
            if (s.has("pomoMinutes")) Prefs.setPomoMinutes(context, s.optInt("pomoMinutes"))
            if (s.has("breakMinutes")) Prefs.setBreakMinutes(context, s.optInt("breakMinutes"))
            if (s.has("pauseTimeout")) Prefs.setPauseTimeout(context, s.optInt("pauseTimeout"))
            if (s.has("themeMode")) Prefs.setThemeMode(context, s.optInt("themeMode"))
            if (s.has("defaultMode")) Prefs.setDefaultMode(context, s.optInt("defaultMode"))
            if (s.has("annualGoalEnabled")) Prefs.setAnnualGoalEnabled(context, s.optBoolean("annualGoalEnabled"))
            if (s.has("annualGoal")) Prefs.setAnnualGoal(context, s.optInt("annualGoal"))
            if (s.has("sleepGoalMinutes")) Prefs.setSleepGoalMinutes(context, s.optInt("sleepGoalMinutes"))
            if (s.has("sleepQualityPrompt")) Prefs.setSleepQualityPromptEnabled(context, s.optBoolean("sleepQualityPrompt"))
        }

        TimeRepository.get(context).importData(categories, sessions, sleeps)
        return "已恢复 ${sessions.size} 条学习记录、${sleeps.size} 条睡眠记录"
    }
}
