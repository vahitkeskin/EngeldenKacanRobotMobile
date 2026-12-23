package com.vahitkeskin.engeldenkacanrobotmobile.presentation.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import com.vahitkeskin.engeldenkacanrobotmobile.theme.AppColors
import com.vahitkeskin.engeldenkacanrobotmobile.theme.EKRobotColor

val GlassCorner = 22.dp
val GlassCornerSmall = 16.dp
val OverlayNavClearance = 92.dp
val OverlayActionClearance = 186.dp

@Composable
fun GlassBackground(
    colors: AppColors,
    isDark: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val top = if (isDark) Color(0xFF0B1220) else Color(0xFFE8EEF8)
    val mid = if (isDark) Color(0xFF121A2E) else Color(0xFFF4F7FC)
    val bottom = if (isDark) Color(0xFF0A101C) else Color(0xFFE3EAF6)
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(top, mid, bottom)))
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            EKRobotColor.Brand.BluePrimary.copy(alpha = if (isDark) 0.18f else 0.10f),
                            Color.Transparent
                        ),
                        radius = 900f
                    )
                )
        )
        content()
    }
}

@Composable
fun GlassCard(
    colors: AppColors,
    isDark: Boolean,
    modifier: Modifier = Modifier,
    corner: Dp = GlassCorner,
    content: @Composable ColumnScope.() -> Unit
) {
    val fill = if (isDark) Color.White.copy(alpha = 0.08f) else Color.White
    val stroke = if (isDark) Color.White.copy(alpha = 0.16f) else Color(0xFF94A3B8).copy(alpha = 0.45f)
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(corner))
            .background(fill)
            .border(1.dp, stroke, RoundedCornerShape(corner))
            .padding(16.dp),
        content = content
    )
}

@Composable
fun AnimatedSwapText(
    text: String,
    color: Color,
    fontSize: TextUnit,
    modifier: Modifier = Modifier,
    fontWeight: FontWeight = FontWeight.Normal,
    fontFamily: FontFamily? = null,
    maxLines: Int = Int.MAX_VALUE,
    overflow: TextOverflow = TextOverflow.Clip,
    textAlign: TextAlign? = null,
    softWrap: Boolean = true
) {
    val animatedColor by animateColorAsState(color, tween(220), label = "swapTextColor")
    AnimatedContent(
        targetState = text,
        modifier = modifier,
        contentAlignment = Alignment.Center,
        transitionSpec = {
            fadeIn(tween(160)) togetherWith fadeOut(tween(120))
        },
        label = "swapText"
    ) { current ->
        Text(
            text = current,
            color = animatedColor,
            fontSize = fontSize,
            fontWeight = fontWeight,
            fontFamily = fontFamily,
            maxLines = maxLines,
            overflow = overflow,
            textAlign = textAlign,
            softWrap = softWrap
        )
    }
}

@Composable
fun AnimatedCountText(
    value: Int,
    color: Color,
    fontSize: TextUnit,
    modifier: Modifier = Modifier,
    prefix: String = "",
    suffix: String = "",
    fontWeight: FontWeight = FontWeight.Bold,
    fontFamily: FontFamily? = null,
    maxLines: Int = 1
) {
    val animatedValue by animateIntAsState(value, tween(280), label = "countText")
    val animatedColor by animateColorAsState(color, tween(220), label = "countTextColor")
    Text(
        text = "$prefix$animatedValue$suffix",
        color = animatedColor,
        fontSize = fontSize,
        fontWeight = fontWeight,
        fontFamily = fontFamily,
        maxLines = maxLines,
        modifier = modifier
    )
}

@Composable
fun GlassPillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    filled: Boolean = true,
    height: Dp = 48.dp,
    containerColor: Color = EKRobotColor.Brand.BluePrimary,
    contentColor: Color = Color.White,
    colors: AppColors,
    isDark: Boolean
) {
    val bg = when {
        !enabled -> colors.textMuted.copy(alpha = 0.25f)
        filled -> containerColor
        isDark -> Color.White.copy(alpha = 0.10f)
        else -> Color.White
    }
    val fg = if (!enabled) colors.textMuted else if (filled) contentColor else colors.textPrimary
    Box(
        modifier = modifier
            .height(height)
            .clip(RoundedCornerShape(24.dp))
            .background(bg)
            .border(
                1.dp,
                if (filled) Color.Transparent else colors.border.copy(alpha = 0.5f),
                RoundedCornerShape(24.dp)
            )
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center
    ) {
        AnimatedSwapText(
            text = text,
            color = fg,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            softWrap = false
        )
    }
}

@Composable
fun GlassSectionLabel(
    text: String,
    colors: AppColors,
    modifier: Modifier = Modifier
) {
    Text(
        text = text,
        color = colors.textMuted,
        fontSize = 13.sp,
        fontWeight = FontWeight.Medium,
        modifier = modifier.padding(start = 4.dp, bottom = 6.dp)
    )
}

@Composable
fun GlassTopBar(
    title: String,
    subtitle: String?,
    colors: AppColors,
    isDark: Boolean,
    modifier: Modifier = Modifier,
    trailing: @Composable () -> Unit = {}
) {
    GlassCard(colors = colors, isDark = isDark, modifier = modifier.fillMaxWidth(), corner = GlassCornerSmall) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(title, color = colors.textPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                if (!subtitle.isNullOrBlank()) {
                    AnimatedSwapText(subtitle, color = colors.textMuted, fontSize = 13.sp)
                }
            }
            trailing()
        }
    }
}
