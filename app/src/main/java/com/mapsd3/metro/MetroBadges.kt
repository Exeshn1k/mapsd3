package com.mapsd3.metro

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Читаемый бейдж кода линии («1», «8А», «D4А»): адаптивный размер шрифта и минимальная ширина,
 * контрастный текст (по возможности `textColor` линии, иначе чёрный/белый по контрасту),
 * тонкая обводка, если цвет бейджа плохо отделяется от поверхности.
 */
@Composable
fun MetroLineBadge(
    number: String,
    color: Color,
    textColor: Color,
    size: Dp,
    modifier: Modifier = Modifier,
    container: Color = color,
    contentColor: Color? = null,
    round: Boolean = true,
) {
    val scheme = MaterialTheme.colorScheme
    val bgArgb = container.toArgbLong()
    val content = remember(container, textColor, contentColor) {
        val preferred = (contentColor ?: textColor).toArgbLong()
        Color(MetroColorContrast.textOn(bgArgb, preferred))
    }
    val needsBorder = remember(container, scheme.surfaceContainerLow) {
        MetroColorContrast.contrastRatio(bgArgb, scheme.surfaceContainerLow.toArgbLong()) < 1.8
    }
    val minWidth = MetroLineBadgePolicy.minWidthDp(number, size.value).dp
    val fontSize = MetroLineBadgePolicy.fontSizeSp(number, size.value)
    Surface(
        modifier = modifier.height(size).widthIn(min = minWidth),
        shape = if (round) RoundedCornerShape(50) else RoundedCornerShape(size * 0.3f),
        color = container,
        contentColor = content,
        border = if (needsBorder) BorderStroke(1.dp, scheme.outline.copy(alpha = 0.5f)) else null,
    ) {
        Box(
            modifier = Modifier.padding(horizontal = (size * 0.16f).coerceAtLeast(3.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = number,
                fontSize = fontSize.sp,
                lineHeight = (fontSize * 1.05f).sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}
