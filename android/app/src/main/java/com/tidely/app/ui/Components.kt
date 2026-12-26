package com.tidely.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tidely.app.ui.theme.Fraunces
import com.tidely.app.ui.theme.SourceSans
import com.tidely.app.ui.theme.TidelyAccent
import com.tidely.app.ui.theme.TidelyCardBottom
import com.tidely.app.ui.theme.TidelyCardTop
import com.tidely.app.ui.theme.TidelyLine
import com.tidely.app.ui.theme.TidelyText

@Composable
fun TidelyCard(
    modifier: Modifier = Modifier,
    radius: Dp = 18.dp,
    content: @Composable BoxScope.() -> Unit,
) {
    val shape = RoundedCornerShape(radius)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .shadow(12.dp, shape, ambientColor = androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.35f))
            .clip(shape)
            .background(Brush.verticalGradient(listOf(TidelyCardTop, TidelyCardBottom)))
            .border(1.dp, TidelyLine, shape),
        content = content,
    )
}

@Composable
fun Eyebrow(text: String) {
    Text(
        text = text.uppercase(),
        color = TidelyAccent,
        fontFamily = SourceSans,
        fontWeight = FontWeight.SemiBold,
        fontSize = 11.sp,
        letterSpacing = 1.4.sp,
    )
}

@Composable
fun Heading(text: String, size: Int = 20) {
    Text(
        text = text,
        color = TidelyText,
        fontFamily = Fraunces,
        fontWeight = FontWeight.SemiBold,
        fontSize = size.sp,
        lineHeight = (size + 4).sp,
    )
}
