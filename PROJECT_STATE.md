# TimeGrain 项目状态备忘

> 新会话开始先读这个文件，再读代码。这份记录的是「为什么这么做」和「踩过的坑」，
> 代码本身说明「做了什么」。

## 项目是什么

学习/工作计时器，把时间变成看得见的积累。
- 用户：SHIJUNREX 自用（不是商业项目）
- 平台：Android，Kotlin + Jetpack Compose
- 仓库：https://github.com/SHIJUNREX/Timegrain
- 账号：**SHIJUNREX**（用户的 GitHub 账号，不是别人的）
- v1.1 已推；本地有未提交改动（成就即时提示），另有 2 个文档提交未推

## 当前重心

**只做 TimeGrain。** 之前的 ClockWise（屏幕时间统计）已经收尾，不再投入。

## 会话衔接（新会话先看这里）

**最后更新：2026-12-12 21:30**

- **版本**：1.1.1 已推 GitHub；tag `v1.1.1` 已打；**GitHub Release 页面还没创建**（需要网页操作，附 APK）
- **已完成、待验收**：
  - 成就即时提示（弹卡）
  - 10 处 bug 修复（滚轮、番茄暂停、通知权限、遮罩点击穿透等）
  - 睡眠记录（独立页面、起床自选时间、躺床扣减、可删除）
  - 数据备份（导出/导入 JSON）
  - 番茄防杀后台（精确闹钟 + 开始时权限引导）
  - 使用说明、使用数据、单元测试（tools/test.sh）
- **待做**：
  1. GitHub Release v1.1.1（网页操作，附 `dist/TimeGrain-1.1.1.apk`）
  2. **英文模式**（用户已同意，工作量大：300+ 条文案 i18n 化 + 英文翻译 + 切换机制，建议分两轮）
- **环境**：模拟器 `emulator-5554`（`D:\AndroidDev\avd` 的 `cw_test`，启动后等 boot_completed）
- **工作方式**：先方案后实现，拿不准就问；不自动推 GitHub（用户说「上传」才推）；
  版本号等用户发话再升；改完必须模拟器截图验证

## 用户偏好（很重要）

- **视觉**：磨砂玻璃 + Catppuccin 配色（Mocha 深色 / Latte 浅色），浅色不能发灰
- **动效**：Q 弹（spring 阻尼 0.3–0.5），按钮按下快缩、松开回弹
- **文案**：去 AI 味，用「我（大肥鱼）」第一人称口语，不写排比句
- **简洁**：嫌按钮组繁琐，能一行解决的不要一堆胶囊
- **性能**：优先，但不能影响使用
- **别过度折腾**：内存优化到 70–85MB 是 Compose 下限，用户已同意不再纠结
- **别自动推 GitHub**：等用户说「上传」再推
- **别乱堆文件**：不要临时垃圾文件、不要误提交日志

## 已定的产品决策

| 决策 | 结论 | 原因 |
| --- | --- | --- |
| 番茄钟要不要暂停 | **不加** | 打断即作废是番茄钟的哲学 |
| 正计时要不要暂停 | **加** | 上厕所接电话是真实需求 |
| 暂停超时 | 自动结束，可配置（5/10/30/不自动，默认 10 分钟） | 防止一直挂着 |
| 暂停显示 | **界面卡片为主 + 通知栏为辅** | 界面看到，走开也知道 |
| 记录标注 | 显示「含暂停 X 分钟」 | 数据诚实 |
| 结束反馈 | 内联在卡片上（不弹窗），0.9 秒 | 用户嫌弹窗和 2.4 秒太长 |
| 设置项交互 | 目标/专注/休息用滚轮，暂停用内联输入框 | 按钮组太繁琐 |
| 图标 | 白底紫环反色时钟 | 一眼能认出是时间 |
| 时间轴 | 条用 clipPath 裁剪在灰条内，不许露出 | 露出来丑 |
| 里程碑 | 10h/50h/100h/500h 翻译成「≈读完一本书」 | 数字要有意义 |

## 踩过的坑（改代码前先看）

1. **模拟器 adb 不稳**：这个环境里 adb 会反复 offline。
   - 别频繁 kill-server；启动后等 `sys.boot_completed=1` 再操作
   - 一条命令只做一件事，装包单独执行
   - 烂了就重启模拟器（`D:\AndroidDev\avd` 下的 `cw_test`）
2. **GlassCard 的 `fillMaxHeight(0.45f)` 顶光带会撑高弹窗**：已改成 Canvas 画，不要再改回去
3. **Room 加字段**：`autoMigrations` 要求 `exportSchema=true`，本项目用**手写 Migration**（见 AppDatabase 的 MIGRATION_1_2）
4. **统计缓存**：`yearHeat`/`monthHeat` 缓存 10 分钟，`addSession`/`deleteSession` 里必须调 `invalidateStatsCache()`，否则记录后统计不更新
5. **时间轴**：条必须 `clipPath` 在圆角背景内，且上下留 padding，否则会「戳出去」
6. **截图容易截错**：adb 截图前先 `am start` 确保 App 在前台；键盘/通知栏会干扰；截图后要逐张看内容
7. **README/截图压缩**：截图压到 440 宽，否则 GitHub 加载慢；改名可绕开 cami 缓存
8. **别提交 `.kotlin/` 日志**：已在 .gitignore

## 上传 GitHub（新会话必须会）

用户账号：**SHIJUNREX**，仓库：`git@github.com:SHIJUNREX/Timegrain.git`

**规则**：
- **不要自动推**。等用户说「上传」再推。
- 推送前先 `git status` 看有没有误提交的垃圾/敏感文件（签名、日志、临时文件）。
- 不要 force push（除非用户明确要求）。

**步骤**：
```bash
cd "D:/工作区A/TimeGrain"
git remote -v          # 确认 origin = git@github.com:SHIJUNREX/Timegrain.git
git status             # 确认没有 release.jks、.kotlin/、临时文件
git add -A
git commit -m "说明这次改了什么"
git push
```

**认证**：SSH key 已配置在 `~/.ssh/id_ed25519`，`ssh -T git@github.com` 应显示
`Hi SHIJUNREX!`。不用 token。

**如果 GitHub 网页打不开**：SSH 通常仍然通，直接 `git push` 即可；仓库不存在时
会报 `Repository not found`，需要用户先在网页建库。

## 升级会不会丢数据（已验证）

- **不会**。数据在 Room 数据库（`databases/timegrain.db`）和 SharedPreferences 里，
  覆盖安装（`install -r`）不删应用数据
- Room 迁移链完整：1→2（加 pauseMillis）、2→3（加索引）、3→4（建睡眠表）、4→5（加 restMillis）
- 实测：把库降级成 1.0 结构（v1、无 pauseMillis、无睡眠表、无索引）再启动新版，
  自动迁移回 v5，56 条学习记录和总时长一字不差
- **唯一会丢数据的情况**：换签名。覆盖安装必须用同一个 `release.jks` 签名，
  签名不同系统会拒绝安装，只能卸载重装，那种情况数据才会没

## 技术栈与构建

- Kotlin 2.0.21 / AGP 8.7.3 / Gradle 8.9 / JDK 17 / compileSdk 35 / minSdk 26
- Compose BOM 2024.12.01（compose 1.7.6 / material3 1.3.1）
- Room 2.6.1（KSP）
- 包名 `com.timegrain`
- 签名：`app/release.jks`（别名 clockwise，密码 ClockWise2025，未入库）
- 构建：`bash tools/build.sh assembleDebug` 或 `assembleRelease`
- 测试：`bash tools/test.sh`（单元测试。**别用 gradle test**：这个项目路径含中文，
  Gradle 传给测试 worker 的 classpath 编码会坏，一律 ClassNotFoundException）
- 模拟器：`ANDROID_AVD_HOME=D:\AndroidDev\avd`，`emulator.exe -avd cw_test`

## 关键文件

```
app/src/main/java/com/timegrain/
├── TimeGrainApp.kt          崩溃捕获入口
├── MainActivity.kt          入口 + 主题
├── data/
│   ├── Models.kt            Category / Session（含 pauseMillis）/ SleepRecord（含 restMillis）
│   ├── AppDatabase.kt       Room v5 + 迁移 1→2、2→3、3→4、4→5
│   ├── TimeRepository.kt    单例 + 缓存 + 统计
│   ├── TimerState.kt        计时状态（暂停/继续/快照）
│   ├── TimeUtils.kt         时间格式化 + Prefs
│   └── CrashLogger.kt       崩溃日志（本地）
├── service/TimerService.kt  前台服务：通知/番茄提醒/暂停超时
└── ui/
    ├── HomeScreen.kt        计时页（ElapsedClock 独立重组、内联反馈）
    ├── SleepScreen.kt       睡眠页（状态卡 + 记录列表 + 起床弹窗）
    ├── StatsScreen.kt       统计（月历/热力图/时间轴/睡眠）
    ├── RecordsScreen.kt     LazyColumn 记录列表
    ├── SettingsScreen.kt    设置（滚轮/输入框）
    └── components/          GlassCard、NumberWheel 等
```

## 待办（用户确认要做）

- [x] **周报**：App 内弹卡，每周日打开时触发（本周只弹一次）—— 1.1 已做
- [x] **成就系统**：11 个成就，设置页入口 —— 1.1 已做（持续迭代）
- [x] **年度目标环**：可选开关，按「剩余天数 × 每日目标」自动算 —— 1.1 已做
- [ ] 桌面小组件：显示今日进度（用户说先不做）
- [ ] 分享卡片（社交激励）——用户说这轮先不做
- [x] 成就解锁时的即时提示 —— 已做，静默基线 + 弹卡，前后台都覆盖

## 用户明确不想要的

- 自动推 GitHub
- 过度优化内存
- 花哨的圆盘/旋钮（太重，改用滚轮）

## 已定（本轮确认）

- 周报：**App 弹卡**，不推通知
- 成就：**做**，持续迭代
- 上架：**暂不考虑**（成本和时间相对高）


## 这个项目里，谁做了什么

### SHIJUNREX（产品与决策）

- 提出「把时间变成看得见的积累」这个方向
- 定了三条设计原则：只记录不打分、今天做了就行、数据不出本机
- 关键决策都是他拍板的：番茄钟不加暂停、暂停显示双通道、结束反馈内联、年度目标可选开关
- 审美：磨砂玻璃、Catppuccin、Q 弹动画、浅色不能发灰
- 发现 bug：图标像充电插头、时间轴条戳出去、弹窗太高、目标脱离实际
- 验收测试：每次改动都在模拟器里过一遍

### 大肥鱼（DeepSeek，实现）

- 全部代码：数据层、计时服务、界面、图标
- 架构：仓库单例、缓存失效、Room 迁移、Compose 重组优化
- 性能：记录页 LazyColumn、成就查询合并、事件统计
- 图标迭代了 15 版（沙漏→日历→字母 T→反色时钟）
- 测试：monkey 500 次压测、崩溃捕获、功能回归

### 我们之间有用的做法

1. **先方案后实现**：改动前先讨论清楚方向，少返工
2. **拿不准就问**：宁可多问一句，不猜
3. **每次改完必验证**：截图确认，不凭感觉说「好了」
4. **用户验收驱动**：他自己在模拟器里点，发现的问题比我预想的多
5. **踩坑记录**：这个文件就是为了不再踩同一个坑
6. **不自动推 GitHub**：等用户说「上传」
7. **诚实报告**：做砸了（如图标反复丑）直接说，不糊弄

## 1.1 新增的细节（新会话要知道）

- **周报触发**：`HomeScreen` 的 LaunchedEffect 里判断「今天是周日 && Prefs.lastWeeklyReport != 本周标识」→ 弹 WeeklyDialog 并记录
- **成就定义**：`data/Achievements.kt` 里的 `Achievements.all` 列表，加新成就只改这个列表
- **成就统计**：`repo.achievementStats()` 一次查询算总时长/连续天数/单日最大/次数
- **年度目标**：不手填，`统计页`里按 `剩余天数 × Prefs.dailyGoal` 算；开关在设置里
- **暂停**：`TimerState.pause/resume`，服务每 15 秒检查超时，超时后 `addSession(pauseMillis)` 结算
- **结束反馈**：`HomeScreen` 的 `reward` 状态，900ms 后清除
- **设置页**：`SettingRow`（行 + 当前值 + 箭头），点击弹 `WheelDialog`（滚轮）或内联输入框

## 成就即时提示（1.1 之后，未发版）

- **定义**：`data/Achievements.kt` 的 `Achievements.all`，从 `AchievementScreen.kt` 挪过来的
- **基线**：`AchievementTracker.ensureBaseline()`，首次启动把已达成的静默记入
  `awarded_achievement_ids`，升级不补弹
- **检测**：结算后 `AchievementTracker.detect()`，跟 awarded 做差集，返回新解锁
- **前后台**：App 内结算直接弹卡；服务自动结算走 `pushPending()`，回到前台由
  `HomeScreen` 的 `ON_RESUME` 消费
- **弹卡**：`AchievementUnlockDialog`，玻璃卡 + Q 弹，多个按定义顺序排队
- **回前台同步**：`ON_RESUME` 顺带把 `running` 跟 `TimerState` 对齐，服务结算后 UI 不会装死
- **成就名**：100 小时的「百时斩」改成「破百」（用户嫌中二）

## bug 修复（1.1 之后，未发版）

- **滚轮不生效**：`NumberWheel` 的 `onCenterChange` 声明了却没调用，滚动后点确定存的还是旧值。
  补一句 `LaunchedEffect(centerIndex) { onCenterChange(centerIndex) }`
- **番茄钟能暂停**：暂停按钮改成只在正计时显示，番茄钟只有全宽「结束」（回归「打断即作废」）
- **关于页版本号**：写死的 `1.0` 改成 `BuildConfig.VERSION_NAME`
- **番茄提醒重复**：`pomoNotified` 改存 `TimerState`，服务被系统重启后不会重复提醒
- **结算写库**：`addSession` 包一层 `runCatching`，数据库异常不至于把界面协程带崩
- **分类被删**：开始计时前校验分类，回退到第一个可用分类，不往不存在的分类挂记录
- **磨砂纹理内存**：256KB 颗粒位图从「每张 GlassCard 各一份」改成全局单例，
  记录页滚动不再反复分配
- **点击节流**：`lastClickAt` 改用普通数组，点一下不再无谓触发重组
- **删除确认遮罩不拦截点击**：睡眠页和记录页的删除弹窗，遮罩原来不挡点击，
  弹窗开着还能滚下面的列表。加 `pointerInput { detectTapGestures { } }` 挡住
- **默认模式不生效**：首页 `mode` 初始化写死了正计时，设置里改「默认模式」白改。
  改成 `Prefs.defaultMode(context)` 初始化
- **死代码**：删掉 `RangeSummary`、`HeatDay`、`daysInYear()`、`dayOfYearToMillis()`

## 已定 / 待决策

### 成就即时提示（已拍板，已实现）

用户拍板：**静默基线 + 弹卡 + 前后台都做**。

- 老用户升级不补弹旧成就，只报新增（成就页照常显示「已解锁 N 个」）
- 形态：一张玻璃弹卡，手动「收下」，多个按定义顺序排队一张张弹
- App 内结算和后台暂停超时结算都覆盖

### 分享卡片（用户这轮不做）

用户明确：**先不做**，以后再说。之前讨论的建议内容记着：
- 卡上内容：今日时长（大字）+ 目标完成度 + 一句文案，不塞热力图/成就
- 方式：存相册 + 分享面板
- 入口：统计页一个按钮

### 版本

**用户明确：先不升 1.2**，等这批做完再说。

## 本轮改动（2026-12-11 晚，未发版）

### 番茄钟到点自动收工
- `TimerService` 循环里检测 `elapsed >= pomoMinutes`，直接 `addSession` 按整轮时长记账、
  `TimerState.stop`、发通知「这一轮完成了 / 已经自动记下来了」、停服务
- 前台界面每秒看一眼 `TimerState`（`LaunchedEffect(running != null)`），服务结算后自动复位，
  不用切页
- 之前的 `pomoNotified` 标记删了（不再有「提醒后继续计时」的场景）

### 通知权限（Android 13+，重要）
- 之前只在 manifest 声明 `POST_NOTIFICATIONS`，从没运行时申请，导致计时通知、
  番茄提醒、暂停超时提醒全部发不出来（实测 `granted=false`）
- `MainActivity` 首次启动请求一次，`Prefs.notifyPermissionAsked` 防反复骚扰

### 性能（数据量大了不卡）
- Room v3：`sessions` 加 `startMillis`、`categoryId` 索引，手写 `MIGRATION_2_3`（CREATE INDEX）
- 记录页：SQL `ORDER BY startMillis DESC LIMIT 200`，不再读全年再内存截断
- 成就统计：`SUM/COUNT/MAX(按天)` 全走 SQL，不再逐条建对象
- 连续天数：SQL 取最近 366 天日期集合，`streak()` 和 `achievementStats()` 共用一套逻辑
- 历史总时长：直接 `SUM(durationMillis)`，不再限 5 年范围查询
- 统计聚合全下推 SQL：`yearHeat`/`monthHeat` 用 `GROUP BY 天`（返回 ≤366 行），
  今天/本周/本月用 `SUM` 查询，不再把明细行读进内存再累加
- 顺手删了死代码：`observeCategories`/`observeRecent`/`sessionsBetween`/`updateCategory`

### 周报跨年
- 「本周只弹一次」的标识从 `年-W周号` 改成 `本周周一的日期`（`TimeUtils.dateKey(startOfWeek())`）
- 周报的 `weekStart` 也改用 `TimeUtils.startOfWeek()`，和首页标识同源

### 单元测试
- 新增 `app/src/test/java/com/timegrain/data/TimeUtilsTest.kt`，15 个用例：
  时间格式化、时间段、周报跨年边界
- 跨年用例覆盖 2026-12-28（周一）～2027-01-03（周日）整周，含跨年夜、元旦、下一周
- `TimeUtils.startOfWeek(base)` 加了基准时间参数，方便测固定日期
- 旧的 `src/test/kotlin/.../TimeUtilsTest.kt`（引用了已删的 `dayOfYearToMillis`）
  合并进新文件后删除
- 跑测试：`bash tools/test.sh`。Gradle 的 `test` 任务在中文路径下必报
  ClassNotFoundException（测试 worker 的 classpath 编码被搞坏），所以脚本直接 JVM 跑 JUnit

### 睡眠记录（板块单开，独立页面）
- 目的：帮用户合理调节作息，不是学习记录
- **底部导航改成 5 个**：睡眠 / 统计 / 计时 / 记录 / 设置（计时居中，启动默认停在计时页）
- 数据：独立表 `sleep_records`（Room v5），**不碰 sessions，不算进今天累计、
  目标进度、热力图、成就、连续天数**
- 首页不再放睡眠卡，全部在「睡眠」页：状态卡 + 最近 30 条记录
- 入睡：睡眠页点「我睡了」，记当前系统时间
- 起床：点「我起了」弹窗，**用户自己选几点醒的**（时/分两个滚轮），
  再选「躺了多久才睡着」（倒头就睡/5/10/15/20/30/45/60 分），
  实际入睡 = 点睡时刻 + 躺床时长，预览会实时算出实际睡了多久
- 快捷时间：弹窗里「现在 / 15 分前 / 30 分前 / 1 小时前」，点一下滚轮直接跳过去
- 启动补记：睡前点了「我睡了」，第二天打开 App 只要间隔 ≥ 4 小时就自动弹这个窗
- 记录可以删除：每条记录右侧「删除」→ 确认弹窗 → 删掉后统计跟着变
- 配色：**鲜蓝**（`Ink.Sleep`，深色 #5E8CFF / 浅色 #2456D8），按钮用白字；
  不用原来的紫色（用户嫌丑），也别调太灰（用户要鲜艳）
- 按钮：**两套配色 + 图标**——「🌙 我睡了」冷蓝偏暗（`#3E4C7A → #5B6BA8`，入夜感），
  「☀️ 我起了」暖橙偏亮（`#FFC46B → #FF8A4C`，日出感），都是渐变 + 深/白字

### 使用数据（设置页，原「崩溃记录」改造）
- 需求：用一段时间后把使用数据导出给开发者，用来改进 App
- 内容：学习记录数/总时长/平均每条、番茄钟条数、暂停条数与累计、睡眠条数/平均/最近一次、
  成就解锁数、各项设置值、分类数、崩溃数
- 「复制数据」拼成文本进剪贴板，数据只在本机，用户自己决定发不发
- 不含具体日期、分类名等敏感明细，只有数字和设置值
- 崩溃日志没丢：有崩溃时多显示一个「复制崩溃日志」按钮

### 数据备份（2026-12-12，未发版）
- 设置页新增「数据备份」卡片：导出 / 导入 JSON，用系统文件选择器
- 导出内容：分类、学习记录、睡眠记录、设置（不含崩溃日志）
- 导入是**覆盖**模式：先清空学习记录和睡眠，再写入备份，分类按名字合并
- 不需要存储权限，不联网；JSON 的生成和解析在 `data/Backup.kt`
- 导入前有确认弹窗，明确提示会覆盖当前数据

### 后台修复（2026-12-12，未发版）
- **进程被杀后服务不恢复**：重新打开 App 时只读出「正在计时」的状态，
  但没把 `TimerService` 拉回来，导致番茄到点不结算、暂停超时不触发。已修
- **番茄精确闹钟**（用户要求）：新增 `SCHEDULE_EXACT_ALARM` 权限，
  点番茄开始时检查权限，没给就弹说明窗（直接开始 / 去允许），
  允许后用 `AlarmManager.setExactAndAllowWhileIdle` 设到点闹钟，进程被杀也能提醒
- 闹钟只发提醒、不结算：结算交给服务或下次打开补算，避免重复记账
- 没给权限时降级成不精确闹钟，数据正确性不受影响
- 服务重启时自动补设闹钟（App 被系统杀掉后重新拉起）
- 统计页：紫色「睡眠」区块（最近 7 天柱状 + 平均入睡/起床 + 7 天合计），
  和学习时长用不同颜色区分
- 记录页不显示睡眠（记录页保持纯学习记录）

## 已知的小问题（可以改进）

1. 周报只有周日打开 App 才弹，周日没开就错过了
2. 成就页是全屏 Dialog，不是独立页面（返回键可关）
3. 通知权限第一次被拒后，App 里没有「去设置开通知」的引导，得用户自己去系统设置
