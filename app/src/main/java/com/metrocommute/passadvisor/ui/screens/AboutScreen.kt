package com.metrocommute.passadvisor.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.metrocommute.passadvisor.BuildConfig
import com.metrocommute.passadvisor.R
import com.metrocommute.passadvisor.core.time.formatDateRangeCn
import com.metrocommute.passadvisor.ui.components.BulletRow
import com.metrocommute.passadvisor.ui.components.KeyValueRow
import com.metrocommute.passadvisor.ui.components.SectionCard
import com.metrocommute.passadvisor.ui.components.SectionHeader
import com.metrocommute.passadvisor.ui.components.SettingRow
import com.metrocommute.passadvisor.ui.components.ThinDivider

@Composable
fun AboutScreen(onOpenPrivacy: () -> Unit) {
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    val changelog = remember {
        context.resources.openRawResource(R.raw.changelog).bufferedReader().use { it.readText() }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Surface(
                    modifier = Modifier.size(60.dp),
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.primary,
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = "计",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onPrimary,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("计次通", style = MaterialTheme.typography.headlineSmall)
                    Text(
                        text = "上海地铁通勤计次票测算 · 默认离线，可手动更新",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        item {
            SectionCard {
                SectionHeader("版本信息")
                KeyValueRow("版本", BuildConfig.VERSION_NAME)
                KeyValueRow("版本号", BuildConfig.VERSION_CODE.toString())
                KeyValueRow("构建类型", if (BuildConfig.DEBUG) "调试版" else "正式版")
                KeyValueRow("应用包名", BuildConfig.APPLICATION_ID)
            }
        }
        item {
            SectionCard {
                SectionHeader("规则依据", "以官方公告为准")
                BulletRow("上海地铁 2026 年 12 月 1 日起执行按里程计价新票价，起乘价 3 元。")
                BulletRow("计次票四档：35 次 190 元、45 次 210 元、60 次 270 元、90 次 390 元；激活当日及之后 30 个自然日有效。")
                BulletRow("购买后须在 7 个自然日内手动激活；同一身份证号同时仅持一份，用完可续购。")
                BulletRow("计次票金额和乘次不计入满额优惠，也不与公交换乘优惠同享。")
                BulletRow("交通卡/乘车码同一支付渠道每自然月累计满 90 元后，后续票价 9 折。")
                BulletRow("本工具按“激活日 + 之后 30 个自然日，共 31 天”计算有效期；如官方页面显示的到期日不同，以官方为准。")
            }
        }
        item {
            SectionCard {
                SectionHeader("数据来源")
                LinkRow(
                    title = "上海地铁：最新票价及配套优惠措施 12 月 1 日全面实施",
                    subtitle = "https://service.shmetro.com/yygg/5747.htm",
                    onClick = { uriHandler.openUri("https://service.shmetro.com/yygg/5747.htm") },
                )
                ThinDivider()
                LinkRow(
                    title = "上海轨道交通计次票与市域计次票使用规则（电子二维码形式）",
                    subtitle = "https://service.shmetro.com/wzsywt/5744.htm",
                    onClick = { uriHandler.openUri("https://service.shmetro.com/wzsywt/5744.htm") },
                )
                ThinDivider()
                LinkRow(
                    title = "国务院办公厅关于 2027 年部分节假日安排的通知",
                    subtitle = "https://www.gov.cn/zhengce/content/202611/content_7085101.htm",
                    onClick = { uriHandler.openUri("https://www.gov.cn/zhengce/content/202611/content_7085101.htm") },
                )
                ThinDivider()
                LinkRow(
                    title = "holiday-cn：中国法定节假日数据（MIT）",
                    subtitle = "https://github.com/NateScarlet/holiday-cn",
                    onClick = { uriHandler.openUri("https://github.com/NateScarlet/holiday-cn") },
                )
                Text(
                    text = "链接由系统浏览器打开；应用仅在设置页点击“检查更新”时访问 holiday-cn 的 HTTPS CDN，失败自动回退内置数据。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        item {
            SectionCard {
                SectionHeader("隐私与数据")
                BulletRow("不收集、不上传个人信息；无广告、无统计 SDK。")
                BulletRow("仅申请网络权限，用于设置页手动检查节假日更新；不读取日历、定位或存储。")
                BulletRow("在线更新请求会向 jsDelivr/Fastly CDN 发送普通 HTTPS 请求，可能包含 IP 等网络元数据，详见隐私政策。")
                BulletRow("本地设置可在“设置—清除本地数据”中删除。")
                Button(onClick = onOpenPrivacy) { Text("查看隐私政策") }
            }
        }
        item {
            SectionCard {
                SectionHeader("开源许可")
                BulletRow("AndroidX / Jetpack Compose：Apache License 2.0")
                BulletRow("Kotlin / kotlinx.serialization：Apache License 2.0")
                BulletRow("本应用源代码许可见项目根目录 LICENSE。")
            }
        }
        item {
            SectionCard {
                SectionHeader("更新记录")
                SelectionContainer {
                    Text(
                        text = changelog,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        item {
            Text(
                text = "计次通是个人通勤测算工具，与上海申通地铁集团有限公司无关联。票价、计次票及优惠规则以官方公告为准。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp),
            )
        }
    }
}

@Composable
private fun LinkRow(title: String, subtitle: String, onClick: () -> Unit) {
    SettingRow(
        title = title,
        subtitle = subtitle,
        onClick = onClick,
        trailing = { Text("打开", color = MaterialTheme.colorScheme.primary) },
    )
}
