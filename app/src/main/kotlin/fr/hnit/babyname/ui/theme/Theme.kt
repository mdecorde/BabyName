package fr.hnit.babyname.ui.theme

import android.content.Context
import android.util.TypedValue
import androidx.appcompat.R
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

// Use the active XML theme colors provisionally until the app palette is decided.
@Composable
fun BabyNameTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val primary = themeColor(context, R.attr.colorPrimary)
    val accent = themeColor(context, R.attr.colorAccent)
    val defaultColorScheme = if (darkTheme) darkColorScheme() else lightColorScheme()

    MaterialTheme(
        colorScheme = defaultColorScheme.copy(
            primary = primary,
            secondary = accent,
        ),
        content = content,
    )
}

private fun themeColor(context: Context, attribute: Int): Color {
    val value = TypedValue()
    check(context.theme.resolveAttribute(attribute, value, true)) {
        "Required Android theme color attribute $attribute is not defined"
    }
    return Color(value.data)
}
