package com.timegrain.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.timegrain.ui.components.BouncyClickable
import com.timegrain.ui.components.GlassCard
import com.timegrain.ui.theme.Ink

private data class HelpSection(val emoji: String, val title: String, val lines: List<String>)

/** 使用说明（全屏弹窗，可滚动） */
@Composable
fun HelpDialog(onDismiss: () -> Unit) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .background(Color(0xCC000000))
                .padding(18.dp),
            contentAlignment = Alignment.Center
        ) {
            GlassCard(Modifier.fillMaxWidth().fillMaxHeight(0.88f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("使用说明", fontSize = 18.sp, color = Ink.Text, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.weight(1f))
                    Text("怎么用、权限说明", fontSize = 11.sp, color = Ink.TextDim)
                }
                Spacer(Modifier.height(10.dp))
                Column(
                    Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                ) {
                    helpSections.forEachIndexed { index, section ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                Modifier
                                    .size(26.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Ink.Cyan.copy(alpha = 0.14f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(section.emoji, fontSize = 14.sp)
                            }
                            Spacer(Modifier.width(8.dp))
                            Text(
                                section.title,
                                fontSize = 13.5.sp,
                                color = Ink.Text,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Spacer(Modifier.height(5.dp))
                        section.lines.forEach { line ->
                            Row(Modifier.fillMaxWidth().padding(start = 2.dp)) {
                                Text("·", fontSize = 12.sp, color = Ink.TextDim)
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    line,
                                    fontSize = 12.sp,
                                    color = Ink.TextSub,
                                    lineHeight = 18.sp,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Spacer(Modifier.height(3.dp))
                        }
                        if (index < helpSections.lastIndex) {
                            Spacer(Modifier.height(9.dp))
                            Box(
                                Modifier
                                    .fillMaxWidth()
                                    .height(1.dp)
                                    .background(Ink.CardHi.copy(alpha = 0.7f))
                            )
                            Spacer(Modifier.height(11.dp))
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                }
                Spacer(Modifier.height(10.dp))
                BouncyClickable(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(Ink.Cyan)
                            .padding(vertical = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("知道了", color = Color(0xFF1E1E2E), fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

private val helpSections: List<HelpSection> = listOf(
    HelpSection(
        "⏱", "计时", listOf(
            "选分类，点「开始计时」，结束时点「结束」，记录会自动保存。",
            "正计时可以暂停，回来点「继续」接着算。",
            "暂停太久会自动结束，默认 10 分钟，设置里能改。"
        )
    ),
    HelpSection(
        "🍅", "番茄钟（需要通知 + 闹钟权限）", listOf(
            "在「模式」里选番茄钟，到点会自动收工并弹提醒。",
            "第一次开番茄时会问「闹钟和提醒」权限，允许了才能准时响。",
            "通知权限也要给，不然提醒不显示。",
            "不给闹钟权限也能用，只是系统省电时提醒可能晚几分钟。",
            "就算提醒没响，这一轮的时长也不会丢，下次打开 App 会自动补算并记录。"
        )
    ),
    HelpSection(
        "🌙", "睡眠", listOf(
            "睡前点「我睡了」，早上点「我起了」。起床弹窗能改「几点醒的」，还能选「躺了多久才睡着」——躺床的时间会扣掉，入睡时间更准。",
            "睡眠单独记录，不算进学习时长，统计页里也单独看。",
            "睡眠页最上面是「睡眠分析」：近 7 天 / 近 30 天切换，看平均睡眠、达标晚数、平均入睡 / 起床、躺多久睡着、入睡时间波动。7 天是时段带，30 天是柱状图。",
            "每晚目标默认 7.5 小时，点目标旁边的「调整」就能改（4–12 小时，半小时一档），达标数和柱状图会跟着变。",
            "起床保存后会问一句「这觉睡得怎么样」，可在设置里关掉「起床后问睡眠质量」。评价也能随时点记录里的「编辑」补评或改评。",
            "忘了记？点「＋ 补记」能补以前任意一晚：日期、上床 / 起床时间、躺多久、自评都能填。编辑时「上床时间」指上床那一刻，实际入睡会自动加上躺床时间。",
            "睡眠成就：连续记录 3 / 7 晚（晚安三连、安睡一周）；连续 3 / 7 晚在 23:30 前入睡（早睡三连、早睡一周）。",
            "周报里也有一小段睡眠：本周几晚、平均每晚、达标晚数。"
        )
    ),
    HelpSection(
        "📝", "结束补记", listOf(
            "计时结束后会弹一张小卡：可以写一句刚才在做什么，再点一下当时的状态。",
            "都不填就点「跳过」，记录照样保留，什么都不影响。",
            "状态数据会出现在统计页的「状态与时段」，帮你看出自己什么时段状态最好。",
            "嫌麻烦可以在设置里关掉。"
        )
    ),
    HelpSection(
        "📊", "记录和统计", listOf(
            "记录页看历史，可以删单条。",
            "统计页有月历、年热力图、24 小时时间轴、状态与时段、睡眠概览；更细的睡眠分析在睡眠页。"
        )
    ),
    HelpSection(
        "💾", "数据备份", listOf(
            "换手机或重装前，到设置里点「导出备份」，把 JSON 存到网盘或电脑都行。",
            "恢复时点「导入备份」选那个文件，会覆盖当前的学习记录和睡眠记录；睡眠自评、睡眠目标也会一起带过来。"
        )
    ),
    HelpSection(
        "🔐", "权限说明", listOf(
            "通知权限：用来显示计时通知和番茄提醒。",
            "「闹钟和提醒」权限：番茄到点能准时响；不给也能用，只是提醒可能晚一点。",
            "不要网络、定位、通讯录、存储权限。",
            "备份文件用系统的文件选择器读写，不需要碰你的其他文件。",
            "所有数据只存在本机，不经过任何服务器。"
        )
    )
)
