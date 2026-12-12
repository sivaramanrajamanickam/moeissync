package app.moeissync.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val Indigo = Color(0xFF3949AB)
val Present = Color(0xFF2E7D32)
val PresentBg = Color(0xFFE8F5E9)
val Absent = Color(0xFFC62828)
val AbsentBg = Color(0xFFFFEBEE)
val Late = Color(0xFFEF6C00)
val Page = Color(0xFFF6F7FB)

@Composable
fun AppTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = Indigo,
            onPrimary = Color.White,
            primaryContainer = Color(0xFFE0E4FF),
            onPrimaryContainer = Color(0xFF1A237E),
            secondary = Present,
            background = Page,
            surface = Color.White,
            surfaceVariant = Color(0xFFEEF0F7),
            error = Absent,
        ),
        content = content,
    )
}
