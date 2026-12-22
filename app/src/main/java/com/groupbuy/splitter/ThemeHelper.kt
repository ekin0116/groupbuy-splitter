package com.groupbuy.splitter

import android.content.Context
import android.os.Build
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

enum class AppDarkMode(val enLabel: String, val zhLabel: String) {
    SYSTEM("Follow system", "跟随系统"),
    LIGHT("Light", "浅色"),
    DARK("Dark", "深色")
}

enum class AppPalette(
    val zhName: String,
    val enName: String,
    val advanced: Boolean,
    val primary: Color,
    val secondary: Color,
    val tertiary: Color,
    val lightBg: Color,
    val lightCard: Color
) {
    GREEN("绿色", "Green", false, Color(0xFF0A7D1E), Color(0xFF456455), Color(0xFF83C596), Color(0xFFFFFFFF), Color(0xFFF1F3F2)),
    CYAN("青色", "Cyan", false, Color(0xFF0E6F7D), Color(0xFF4B6275), Color(0xFF8DD8E5), Color(0xFFFFFFFF), Color(0xFFF1F3F4)),
    TEAL("青绿", "Teal", false, Color(0xFF0A7562), Color(0xFF46635E), Color(0xFF8CE0CE), Color(0xFFFFFFFF), Color(0xFFF1F4F3)),
    BLUE("蓝色", "Blue", false, Color(0xFF2848F0), Color(0xFF6A4E62), Color(0xFF91A4F8), Color(0xFFFFFFFF), Color(0xFFF2F2F5)),
    INDIGO("靛蓝", "Indigo", false, Color(0xFF3E52B5), Color(0xFF6B4E62), Color(0xFF9AA8E8), Color(0xFFFFFFFF), Color(0xFFF2F2F5)),
    PURPLE("紫色", "Purple", false, Color(0xFF7A12E8), Color(0xFF6B4B52), Color(0xFFB57CF5), Color(0xFFFFFFFF), Color(0xFFF4F1F5)),
    NEWSPRINT("新闻纸", "Newsprint", true, Color(0xFF111111), Color(0xFFF2D64B), Color(0xFF555555), Color(0xFFFAFAFA), Color(0xFFEEEEEE)),
    NORD("北境", "Nord", true, Color(0xFF5B82B2), Color(0xFF8FB36B), Color(0xFF75BCC9), Color(0xFFF5F7FA), Color(0xFFE9EEF4)),
    SOLARIZED("日光化", "Solarized", true, Color(0xFF1E88D8), Color(0xFF9C7A00), Color(0xFF159B8C), Color(0xFFFDF6E3), Color(0xFFF3EBD4)),
    PARCHMENT("古墨纸", "Parchment", true, Color(0xFFD45B07), Color(0xFF1E8C7D), Color(0xFF5D944B), Color(0xFFF8EAC8), Color(0xFFECDBB4)),
    STONE("素灰", "Stone", true, Color(0xFF5F5D59), Color(0xFF7D5A44), Color(0xFF724B50), Color(0xFFF7F6F4), Color(0xFFECEAE6))
}

data class ThemeSettings(
    val palette: AppPalette = AppPalette.GREEN,
    val dynamicColor: Boolean = false,
    val darkMode: AppDarkMode = AppDarkMode.SYSTEM
)

private const val THEME_PREFS = "groupbuy_theme_prefs"
private const val KEY_PALETTE = "palette"
private const val KEY_DYNAMIC = "dynamic_color"
private const val KEY_DARK_MODE = "dark_mode"

fun loadThemeSettings(context: Context): ThemeSettings {
    val sp = context.getSharedPreferences(THEME_PREFS, Context.MODE_PRIVATE)
    val paletteName = sp.getString(KEY_PALETTE, AppPalette.GREEN.name)
    val darkName = sp.getString(KEY_DARK_MODE, AppDarkMode.SYSTEM.name)
    return ThemeSettings(
        palette = AppPalette.entries.firstOrNull { it.name == paletteName } ?: AppPalette.GREEN,
        dynamicColor = sp.getBoolean(KEY_DYNAMIC, false),
        darkMode = AppDarkMode.entries.firstOrNull { it.name == darkName } ?: AppDarkMode.SYSTEM
    )
}

fun saveThemeSettings(context: Context, settings: ThemeSettings) {
    context.getSharedPreferences(THEME_PREFS, Context.MODE_PRIVATE)
        .edit()
        .putString(KEY_PALETTE, settings.palette.name)
        .putBoolean(KEY_DYNAMIC, settings.dynamicColor)
        .putString(KEY_DARK_MODE, settings.darkMode.name)
        .apply()
}
@Composable
fun GroupBuyTheme(
    settings: ThemeSettings,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val useDark = when (settings.darkMode) {
        AppDarkMode.SYSTEM -> isSystemInDarkTheme()
        AppDarkMode.LIGHT -> false
        AppDarkMode.DARK -> true
    }
    val p = settings.palette
    val colors = when {
        settings.dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            if (useDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        useDark -> darkColorScheme(
            primary = p.primary,
            secondary = p.secondary,
            tertiary = p.tertiary
        )
        else -> lightColorScheme(
            primary = p.primary,
            secondary = p.secondary,
            tertiary = p.tertiary,
            background = p.lightBg,
            surface = p.lightBg,
            surfaceVariant = p.lightCard
        )
    }
    MaterialTheme(colorScheme = colors, content = content)
}

@Composable
fun ThemePickerDialog(
    zh: Boolean,
    settings: ThemeSettings,
    onUpdate: (ThemeSettings) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (zh) "显示与主题" else "Display & Theme", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(if (zh) "基础" else "Basic", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AppPalette.entries.filterNot { it.advanced }.forEach { item ->
                        PalettePreviewCard(
                            zh = zh,
                            palette = item,
                            selected = !settings.dynamicColor && settings.palette == item,
                            onClick = { onUpdate(settings.copy(palette = item, dynamicColor = false)) }
                        )
                    }
                }

                Text(if (zh) "高级" else "Advanced", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AppPalette.entries.filter { it.advanced }.forEach { item ->
                        PalettePreviewCard(
                            zh = zh,
                            palette = item,
                            selected = !settings.dynamicColor && settings.palette == item,
                            onClick = { onUpdate(settings.copy(palette = item, dynamicColor = false)) }
                        )
                    }
                }

                HorizontalDivider()
                Text(if (zh) "外观" else "Appearance", style = MaterialTheme.typography.labelLarge)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(if (zh) "动态取色" else "Dynamic color", fontWeight = FontWeight.Medium)
                        Text(
                            if (zh) "壁纸主题色应用于主题 (Android 12+)" else "Use wallpaper colors (Android 12+)",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    Switch(
                        checked = settings.dynamicColor,
                        onCheckedChange = { onUpdate(settings.copy(dynamicColor = it)) }
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(if (zh) "深色主题" else "Dark theme", fontWeight = FontWeight.Medium)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        AppDarkMode.entries.forEach { mode ->
                            FilterChip(
                                selected = settings.darkMode == mode,
                                onClick = { onUpdate(settings.copy(darkMode = mode)) },
                                label = { Text(if (zh) mode.zhLabel else mode.enLabel, maxLines = 1) }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(if (zh) "完成" else "Done") }
        }
    )
}
@Composable
private fun PalettePreviewCard(
    zh: Boolean,
    palette: AppPalette,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .width(84.dp)
            .height(126.dp)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        color = palette.lightBg,
        border = BorderStroke(
            width = if (selected) 2.5.dp else 1.5.dp,
            color = if (selected) palette.primary else Color(0xFF5A5D5C)
        )
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(7.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = if (zh) palette.zhName else palette.enName,
                fontSize = 11.sp,
                color = Color(0xFF222222),
                maxLines = 1
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(palette.lightCard, RoundedCornerShape(6.dp))
                    .padding(5.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Box(Modifier.fillMaxWidth(0.65f).height(7.dp).background(palette.secondary, RoundedCornerShape(4.dp)))
                Box(Modifier.fillMaxWidth(0.45f).height(7.dp).background(palette.tertiary, RoundedCornerShape(4.dp)))
            }
            Box(
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .fillMaxWidth(0.65f)
                    .height(9.dp)
                    .background(palette.primary, RoundedCornerShape(5.dp))
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(Modifier.width(34.dp).height(9.dp).background(palette.primary.copy(alpha = 0.55f), RoundedCornerShape(5.dp)))
                Box(
                    modifier = Modifier
                        .size(14.dp)
                        .clip(CircleShape)
                        .background(if (selected) palette.primary else palette.tertiary.copy(alpha = 0.7f)),
                    contentAlignment = Alignment.Center
                ) {
                    if (selected) {
                        Text("✓", color = Color.White, fontSize = 9.sp, lineHeight = 9.sp)
                    }
                }
            }
        }
    }
}
enum class AppTabStyle(val enLabel: String, val zhLabel: String) {
    AUTO("Auto", "自动"),
    WORDS("Words", "文字"),
    ICONS("Icons", "图标")
}

private const val KEY_TAB_STYLE = "tab_style"

fun loadTabStyle(context: Context): AppTabStyle {
    val saved = context.getSharedPreferences(THEME_PREFS, Context.MODE_PRIVATE)
        .getString(KEY_TAB_STYLE, AppTabStyle.AUTO.name)
    return AppTabStyle.entries.firstOrNull { it.name == saved } ?: AppTabStyle.AUTO
}

fun saveTabStyle(context: Context, style: AppTabStyle) {
    context.getSharedPreferences(THEME_PREFS, Context.MODE_PRIVATE)
        .edit()
        .putString(KEY_TAB_STYLE, style.name)
        .apply()
}
