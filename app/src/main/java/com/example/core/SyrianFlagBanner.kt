package com.example.core

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.SyrianBlack
import com.example.ui.theme.SyrianGreen
import com.example.ui.theme.SyrianRed
import com.example.ui.theme.SyrianWhite
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Official New Syrian Flag (Green top, White middle with 3 Red stars, Black bottom).
 */
@Composable
fun SyrianFlagView(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 6.dp
) {
    Canvas(
        modifier = modifier
            .clip(RoundedCornerShape(cornerRadius))
            .semantics { contentDescription = "العلم السوري الجديد" }
    ) {
        val w = size.width
        val h = size.height
        val stripeH = h / 3f

        // Top green stripe
        drawRect(
            color = SyrianGreen,
            topLeft = Offset(0f, 0f),
            size = androidx.compose.ui.geometry.Size(w, stripeH)
        )
        // Middle white stripe
        drawRect(
            color = SyrianWhite,
            topLeft = Offset(0f, stripeH),
            size = androidx.compose.ui.geometry.Size(w, stripeH)
        )
        // Bottom black stripe
        drawRect(
            color = SyrianBlack,
            topLeft = Offset(0f, stripeH * 2f),
            size = androidx.compose.ui.geometry.Size(w, stripeH)
        )

        // Three 5-pointed crimson red stars in the center white stripe
        val starRadius = stripeH * 0.34f
        val centerY = stripeH * 1.5f
        val starCentersX = listOf(w * 0.25f, w * 0.50f, w * 0.75f)
        for (cx in starCentersX) {
            drawStar(cx = cx, cy = centerY, outerRadius = starRadius, color = SyrianRed)
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawStar(
    cx: Float,
    cy: Float,
    outerRadius: Float,
    color: Color
) {
    val innerRadius = outerRadius * 0.4f
    val path = Path()
    for (i in 0 until 10) {
        val angle = (-PI / 2.0) + (i * PI / 5.0)
        val r = if (i % 2 == 0) outerRadius else innerRadius
        val x = cx + (r * cos(angle)).toFloat()
        val y = cy + (r * sin(angle)).toFloat()
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
    drawPath(path = path, color = color)
}

/**
 * Thin horizontal Syrian flag accent bar for headers and membership cards.
 */
@Composable
fun SyrianFlagRibbon(modifier: Modifier = Modifier, height: Dp = 4.dp) {
    Row(modifier = modifier.fillMaxWidth().height(height)) {
        Box(modifier = Modifier.weight(1f).fillMaxSize().background(SyrianGreen))
        Box(modifier = Modifier.weight(1f).fillMaxSize().background(SyrianWhite))
        Box(modifier = Modifier.weight(1f).fillMaxSize().background(SyrianRed))
        Box(modifier = Modifier.weight(1f).fillMaxSize().background(SyrianBlack))
    }
}

/**
 * Full-bleed Syrian landmark image (defaults to Bosra al-Sham) with readability scrim.
 */
@Composable
fun LandmarkBackdrop(
    drawableRes: Int = R.drawable.img_bosra_theater,
    contentDescription: String = "مدرج بصرى الشام الأثري",
    scrimAlphaTop: Float = 0.58f,
    scrimAlphaBottom: Float = 0.88f,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier) {
        Image(
            painter = painterResource(id = drawableRes),
            contentDescription = contentDescription,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            SyrianBlack.copy(alpha = scrimAlphaTop),
                            SyrianBlack.copy(alpha = (scrimAlphaTop + scrimAlphaBottom) / 2f),
                            SyrianBlack.copy(alpha = scrimAlphaBottom)
                        )
                    )
                )
        )
    }
}
