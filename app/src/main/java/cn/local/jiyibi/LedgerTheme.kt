package cn.local.jiyibi

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** 保留四个页面已确认的莫兰迪主题，不受系统动态配色覆盖。 */
internal enum class LedgerPage(val title: String, val background: Color, val primary: Color,
    val deep: Color, val pale: Color) {
    OVERVIEW("总览", Color(0xFFF6F3F8), Color(0xFF82708F), Color(0xFF655174), Color(0xFFECE4F1)),
    ENTRIES("全部账目", Color(0xFFF2F5F9), Color(0xFF607D94), Color(0xFF3E5E79), Color(0xFFE3ECF4)),
    DRAFTS("待核对", Color(0xFFF2F6F0), Color(0xFF6C8162), Color(0xFF4F6745), Color(0xFFE2EBDC)),
    SETTINGS("设置", Color(0xFFF3F4F3), Color(0xFF747B78), Color(0xFF505A55), Color(0xFFE4E8E5));

    companion object {
        fun at(index: Int) = entries.getOrElse(index) { OVERVIEW }
    }
}

internal data class TagColors(val background: Color, val content: Color)

internal object LedgerColors {
    val date = TagColors(Color(0xFFE2E9ED), Color(0xFF4D6371))
    val draft = TagColors(Color(0xFFF0E5D9), Color(0xFF79624D))
    private val neutral = TagColors(Color(0xFFE6E6E4), Color(0xFF60615C))
    private val categories = mapOf(
        "餐饮" to TagColors(Color(0xFFF0E1D7), Color(0xFF795642)),
        "享受" to TagColors(Color(0xFFE9E3EB), Color(0xFF69586F)),
        "交通" to TagColors(Color(0xFFE0E8EF), Color(0xFF4D637B)),
        "提升" to TagColors(Color(0xFFE3E9DC), Color(0xFF536747)),
        "日用" to TagColors(Color(0xFFECE7DC), Color(0xFF6D634E)),
        "社交" to TagColors(Color(0xFFF0E0E4), Color(0xFF805965)),
        "穿搭" to TagColors(Color(0xFFEADFE7), Color(0xFF76566E)),
        "咪用" to TagColors(Color(0xFFDEEBE8), Color(0xFF456D65)),
        "大额" to TagColors(Color(0xFFEEDDD9), Color(0xFF82534C)))

    fun category(name: String) = categories[name] ?: neutral
}

@Composable
internal fun LedgerTheme(page: LedgerPage = LedgerPage.ENTRIES, content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = page.deep, onPrimary = Color.White,
            primaryContainer = page.pale, onPrimaryContainer = page.deep,
            secondary = page.primary, secondaryContainer = page.pale,
            onSecondaryContainer = page.deep, background = page.background,
            onBackground = Color(0xFF2C3540), surface = Color(0xFFFCFDFE),
            onSurface = Color(0xFF2C3540), onSurfaceVariant = Color(0xFF616D76),
            outline = Color(0xFF939DA4), outlineVariant = Color(0xFFDCE1E5),
            error = Color(0xFF9B424D), errorContainer = Color(0xFFF7E2E5)),
        typography = Typography(
            headlineSmall = TextStyle(fontSize = 24.sp, lineHeight = 32.sp, fontWeight = FontWeight.Bold),
            headlineMedium = TextStyle(fontSize = 30.sp, lineHeight = 38.sp, fontWeight = FontWeight.Bold),
            titleLarge = TextStyle(fontSize = 20.sp, lineHeight = 28.sp, fontWeight = FontWeight.Bold),
            titleMedium = TextStyle(fontSize = 18.sp, lineHeight = 26.sp, fontWeight = FontWeight.SemiBold),
            titleSmall = TextStyle(fontSize = 16.sp, lineHeight = 24.sp, fontWeight = FontWeight.SemiBold),
            bodyLarge = TextStyle(fontSize = 16.sp, lineHeight = 24.sp),
            bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 22.sp),
            bodySmall = TextStyle(fontSize = 12.sp, lineHeight = 18.sp),
            labelLarge = TextStyle(fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold),
            labelSmall = TextStyle(fontSize = 12.sp, lineHeight = 18.sp, fontWeight = FontWeight.Medium)),
        shapes = Shapes(extraSmall = RoundedCornerShape(12.dp), small = RoundedCornerShape(12.dp), medium = RoundedCornerShape(18.dp),
            large = RoundedCornerShape(20.dp)), content = content)
}
