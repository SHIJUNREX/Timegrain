# TimeGrain

> 把学习/工作变成看得见的积累。

<p align="center">
  <img src="screenshots/home.png" width="240" />
  <img src="screenshots/sleep.png" width="240" />
  <img src="screenshots/stats.png" width="240" />
</p>

## 功能

- **计时**：正计时（秒表）和番茄钟。正计时能暂停，番茄钟到点自动收工、发通知
- **分类**：学习、工作、阅读、运动，可自己加
- **每日目标**：1～8 小时，完成有进度条
- **统计**：今天 / 本周 / 本月 / 今年，月历、年热力图、24 小时时间轴
- **记录**：历史列表，可删除单条
- **睡眠**：单独一页。睡前点「我睡了」，早上点「我起了」；起床弹窗选几点醒的、
  躺了多久才睡着，扣掉躺床时间；统计页用蓝色单独展示，不算进学习时长
- **成就**：11 个，解锁弹卡
- **周报**：每周日弹一张本周小结
- **数据备份**：导出 / 导入 JSON，换手机或重装前备份
- **主题**：跟随系统 / 深色 / 浅色

## 截图

| 计时 | 睡眠 | 统计 |
| --- | --- | --- |
| ![首页](screenshots/home.png) | ![睡眠](screenshots/sleep.png) | ![统计](screenshots/stats.png) |

| 记录 | 设置 |
| --- | --- |
| ![记录](screenshots/records.png) | ![设置](screenshots/settings.png) |

## 权限

| 权限 | 用途 |
| --- | --- |
| 通知 | 计时通知、番茄提醒 |
| 闹钟和提醒（可选） | 番茄到点准时提醒；不给也能用，只是可能晚几分钟 |

不需要网络权限，数据只存在本机（Room 数据库）。

## 安装

1. 到 [Releases](https://github.com/SHIJUNREX/Timegrain/releases) 下载 APK 安装
2. 打开直接开始计时
3. 小米 / 澎湃 OS：应用管理 → TimeGrain → 省电策略「无限制」，否则计时通知可能被清掉

## 编译

JDK 17 + Android SDK 35 + Gradle 8.9。

```bash
bash tools/build.sh assembleDebug
```

产物：`app/build/outputs/apk/debug/app-debug.apk`

单元测试：

```bash
bash tools/test.sh
```

## 技术栈

- Kotlin + Jetpack Compose，Material 3
- Room（v5，手写迁移）
- 前台服务负责计时通知和番茄提醒；番茄另有 AlarmManager 精确闹钟兜底
- 计时状态只存「开始时间 + 分类」，进程被杀不丢

## 目录

```
TimeGrain/
├── app/src/main/
│   ├── java/com/timegrain/     入口、data、service、ui
│   └── res/
├── screenshots/
├── tools/                      编译与测试脚本
└── dist/                       发布用 APK
```

## 更新日志

### 1.1.1

- 睡眠记录：独立页面，起床可自选时间和躺床时长，记录可删
- 番茄钟：到点自动收工；可允许「闹钟和提醒」权限，进程被杀也能准时提醒
- 数据备份：导出 / 导入 JSON
- 使用数据：设置里复制学习 / 睡眠 / 成就 / 设置汇总
- 使用说明：设置里的操作指南
- 修复：Android 13+ 通知权限未申请、进程被杀后服务不恢复、周报跨年错位、
  删除确认遮罩不挡点击、躺床选项布局溢出
- 性能：数据库索引、统计 SQL 聚合、记录页分页

### 1.1

- 暂停 / 继续，暂停超时自动结算，记录标注「含暂停 X 分钟」
- 周报、成就系统（11 个）、年度目标环
- 设置页重做（滚轮选择）
- 性能：记录页 LazyColumn、仓库单例、统计缓存
- 修复：弹窗被撑高、时间轴条溢出

### 1.0

- 第一版：计时、番茄钟、分类、目标、月历、热力图、时间轴、记录

## 免责声明

- 个人用的时间管理工具，不提供法律、医疗或任何专业建议。
- 数据只存在本机，不收集、不上传。备份文件由你自己保管，发不发由你决定。
- 计时精度看系统时间，仅供参考。
- 本软件按「现状」提供，不附带担保；使用后果由使用者自行承担。
- 请遵守你所在地的法律。

## License

[MIT](LICENSE)
