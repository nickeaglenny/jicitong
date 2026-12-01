package com.metrocommute.passadvisor.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties

@Composable
fun PrivacyConsentDialog(
    onAgree: () -> Unit,
    onDecline: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = {},
        title = { Text("隐私与权限说明") },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = "计次通默认离线运行，不收集、不上传你的测算条件，也不需要注册或登录。",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text(
                    text = "你输入的票价、日期和通勤规律只保存在本机。应用申请网络权限，仅在你主动点击“检查更新”时访问 HTTPS CDN，获取公开的节假日 JSON；不会上传这些设置。",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text(
                    text = "在线更新不是必需的；拒绝联网或更新失败时，应用继续使用内置的国务院放假安排和普通周末规则，全部测算仍可完成。应用不读取日历、定位、通讯录或存储。",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text(
                    text = "完整内容见“设置—隐私政策”。点击“同意并继续”表示你已阅读并同意隐私政策。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = {
            Button(onClick = onAgree) {
                Text("同意并继续", fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDecline) { Text("暂不使用") }
        },
        properties = DialogProperties(
            dismissOnBackPress = false,
            dismissOnClickOutside = false,
        ),
    )
}
