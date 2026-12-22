package com.groupbuy.splitter

import android.content.pm.PackageManager
import android.os.Build
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

private const val APP_AUTHOR = "ekin0116"

@Composable
fun SettingsDialog(
    zh: Boolean,
    currency: String,
    onSelectCurrency: (String) -> Unit,
    themeSettings: ThemeSettings,
    onToggleLang: () -> Unit,
    onOpenTheme: () -> Unit,
    tabStyle: AppTabStyle,
    onSelectTabStyle: (AppTabStyle) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val versionInfo = remember(context) {
        runCatching {
            val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageInfo(
                    context.packageName,
                    PackageManager.PackageInfoFlags.of(0)
                )
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageInfo(context.packageName, 0)
            }
            val code = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                info.longVersionCode
            } else {
                @Suppress("DEPRECATION")
                info.versionCode.toLong()
            }
            "${info.versionName ?: "1.0"} ($code)"
        }.getOrDefault("1.0 (1)")
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (zh) "设置" else "Settings", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(if (zh) "语言" else "Language", fontWeight = FontWeight.Medium)
                    OutlinedButton(onClick = onToggleLang) {
                        Text(if (zh) "切换为 English" else "切换为中文")
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(if (zh) "货币" else "Currency", fontWeight = FontWeight.Medium)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("₱", "¥", "$").forEach { sym ->
                            FilterChip(
                                selected = currency == sym,
                                onClick = { onSelectCurrency(sym) },
                                label = { Text(sym) }
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(if (zh) "显示与主题" else "Display & Theme", fontWeight = FontWeight.Medium)
                        Text(
                            if (themeSettings.dynamicColor) {
                                if (zh) "动态取色" else "Dynamic color"
                            } else {
                                if (zh) themeSettings.palette.zhName else themeSettings.palette.enName
                            },
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    OutlinedButton(onClick = onOpenTheme) {
                        Text(if (zh) "选择" else "Choose")
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(if (zh) "标签栏" else "Tab bar", fontWeight = FontWeight.Medium)
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        AppTabStyle.entries.forEach { style ->
                            FilterChip(
                                selected = tabStyle == style,
                                onClick = { onSelectTabStyle(style) },
                                label = { Text(if (zh) style.zhLabel else style.enLabel, maxLines = 1) }
                            )
                        }
                    }
                }

                HorizontalDivider()

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(if (zh) "关于" else "About", style = MaterialTheme.typography.labelLarge)
                    Text(if (zh) "拼单分账助手 (GroupBuy Splitter)" else "GroupBuy Splitter", fontWeight = FontWeight.Medium)
                    Text(
                        "${if (zh) "版本" else "Version"}: $versionInfo",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text(
                        "${if (zh) "作者" else "Author"}: $APP_AUTHOR",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text(
                        "https://github.com",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(if (zh) "关闭" else "Close") }
        }
    )
}
