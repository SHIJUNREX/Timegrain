# TimeGrain 项目状态备忘

> 新会话开始先读这个文件，再读代码。这份记录的是「为什么这么做」和「踩过的坑」，
> 代码本身说明「做了什么」。

## 项目是什么

学习/工作计时器，把时间变成看得见的积累。
- 用户：SHIJUNREX 自用（不是商业项目）
- 平台：Android，Kotlin + Jetpack Compose
- 仓库：https://github.com/SHIJUNREX/Timegrain
- 账号：**SHIJUNREX**（用户的 GitHub 账号，不是别人的）
- 当前本地与远程同步（v1.1 已推）

## 当前重心

**只做 TimeGrain。** 之前的 ClockWise（屏幕时间统计）已经收尾，不再投入。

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

## 技术栈与构建

- Kotlin 2.0.21 / AGP 8.7.3 / Gradle 8.9 / JDK 17 / compileSdk 35 / minSdk 26
- Compose BOM 2024.12.01（compose 1.7.6 / material3 1.3.1）
- Room 2.6.1（KSP）
- 包名 `com.timegrain`
- 签名：`app/release.jks`（别名 clockwise，密码 ClockWise2025，未入库）
- 构建：`bash tools/build.sh assembleDebug` 或 `assembleRelease`
- 模拟器：`ANDROID_AVD_HOME=D:\AndroidDev\avd`，`emulator.exe -avd cw_test`

## 关键文件

```
app/src/main/java/com/timegrain/
├── TimeGrainApp.kt          崩溃捕获入口
├── MainActivity.kt          入口 + 主题
├── data/
│   ├── Models.kt            Category / Session（含 pauseMillis）
│   ├── AppDatabase.kt       Room v2 + MIGRATION_1_2
│   ├── TimeRepository.kt    单例 + 缓存 + 统计
│   ├── TimerState.kt        计时状态（暂停/继续/快照）
│   ├── TimeUtils.kt         时间格式化 + Prefs
│   └── CrashLogger.kt       崩溃日志（本地）
├── service/TimerService.kt  前台服务：通知/番茄提醒/暂停超时
└── ui/
    ├── HomeScreen.kt        计时页（ElapsedClock 独立重组、内联反馈）
    ├── StatsScreen.kt       统计（月历/热力图/时间轴）
    ├── RecordsScreen.kt     LazyColumn 记录列表
    ├── SettingsScreen.kt    设置（滚轮/输入框）
    └── components/          GlassCard、NumberWheel 等
```

## 待办（用户确认要做）

- [x] **周报**：App 内弹卡，每周日打开时触发（本周只弹一次）—— 1.1 已做
- [x] **成就系统**：11 个成就，设置页入口 —— 1.1 已做（持续迭代）
- [x] **年度目标环**：可选开关，按「剩余天数 × 每日目标」自动算 —— 1.1 已做
- [ ] 桌面小组件：显示今日进度（用户说先不做）
- [ ] 分享卡片（社交激励）
- [ ] 成就解锁时的即时提示（现在要进成就页才能看到）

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
- **成就定义**：`AchievementScreen.kt` 里的 `achievements` 列表，加新成就只改这个列表
- **成就统计**：`repo.achievementStats()` 一次查询算总时长/连续天数/单日最大/次数
- **年度目标**：不手填，`统计页`里按 `剩余天数 × Prefs.dailyGoal` 算；开关在设置里
- **暂停**：`TimerState.pause/resume`，服务每 15 秒检查超时，超时后 `addSession(pauseMillis)` 结算
- **结束反馈**：`HomeScreen` 的 `reward` 状态，900ms 后清除
- **设置页**：`SettingRow`（行 + 当前值 + 箭头），点击弹 `WheelDialog`（滚轮）或内联输入框

## 待决策 / 待拍板（新会话看到先问用户）

### 成就即时提示（三个要拍板的点，下面是上一轮讨论出的建议）

1. **老用户基线**：建议**静默记已提示**（升级后不弹一堆旧的），但在成就页显示
   「已解锁 N 个」，让用户知道拿到过。
2. **提示形态**：建议**内联**在计时卡片上（和「收工」反馈同一条线），不弹窗。
3. **范围**：建议**都做**——App 内结算 + 后台自动结算。后台写一个「待消费解锁」
   标记，下次打开 App 补提示，避免两个入口行为不一致。

### 分享卡片（先定内容再动手，不然返工）

- 卡上内容：建议**今日时长（大字）+ 目标完成度 + 一句文案**，不要塞热力图/成就。
- 方式：建议**存相册 + 分享面板都做**。
- 入口：建议**统计页一个按钮**，不要每次结束都弹。

### 版本

**用户明确：先不升 1.2**，等这一批做完再说。

## 已知的小问题（可以改进）

1. **成就解锁没有即时提示**：`AchievementScreen.kt` 只有定义列表和打开时才算的
   `achievementStats()`，**没有任何「已解锁」的持久化记录**。所以现在不仅不提示，
   连「哪个是刚解锁的」都无法判断。要做提示，得先加解锁记录（Prefs 或 Room）。
2. **番茄钟到点没有 App 内反馈**：只有 `TimerService` 发通知。用户盯着首页时，
   大数字会继续往上走，不会告诉「这一轮完成了」。和成就提示是同一类问题——缺即时反馈。
3. **服务里的自动结算绕过 UI**：暂停超时自动结束是在 `TimerService` 里直接
   `addSession` 的，不走 `HomeScreen.stopTimer`。所以做成就提示/反馈时，
   后台这条路也得能触发，不能只在 UI 里加。
4. 周报只有周日打开 App 才弹，周日没开就错过了
5. 成就页是全屏 Dialog，不是独立页面（返回键可关）
