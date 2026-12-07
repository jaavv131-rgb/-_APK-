package com.example.ui.auth

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.LandmarkBackdrop
import com.example.core.LocalAppStrings
import com.example.core.SyrianFlagView
import com.example.ui.theme.SyrianGreenLight
import com.example.ui.theme.SyrianWhite
import kotlinx.coroutines.delay

@Composable
fun SplashScreen(
    onFinished: () -> Unit
) {
    val strings = LocalAppStrings.current
    val alpha = remember { Animatable(0f) }
    val scale = remember { Animatable(0.9f) }

    LaunchedEffect(Unit) {
        alpha.animateTo(1f, animationSpec = tween(550, easing = FastOutSlowInEasing))
        scale.animateTo(1f, animationSpec = tween(550, easing = FastOutSlowInEasing))
        delay(950)
        onFinished()
    }

    Box(modifier = Modifier.fillMaxSize()) {
        LandmarkBackdrop(
            drawableRes = R.drawable.img_bosra_theater,
            contentDescription = strings.bosraCaption,
            scrimAlphaTop = 0.50f,
            scrimAlphaBottom = 0.90f,
            modifier = Modifier.fillMaxSize()
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(24.dp)
                .alpha(alpha.value)
                .scale(scale.value),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = SyrianWhite.copy(alpha = 0.12f),
                tonalElevation = 0.dp
            ) {
                Box(modifier = Modifier.padding(14.dp)) {
                    SyrianFlagView(
                        modifier = Modifier.size(width = 108.dp, height = 66.dp),
                        cornerRadius = 10.dp
                    )
                }
            }

            Spacer(modifier = Modifier.height(22.dp))

            Text(
                text = strings.appTitleAr,
                style = MaterialTheme.typography.displayLarge,
                color = SyrianWhite,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.testTag("splash_title_ar")
            )
            Text(
                text = if (strings.isArabic) "منصة الذكاء الاصطناعي السورية" else "Syrian AI Digital Platform",
                style = MaterialTheme.typography.titleMedium,
                color = SyrianGreenLight,
                fontWeight = FontWeight.Bold
            )

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = strings.bosraCaption,
                style = MaterialTheme.typography.bodyMedium,
                color = SyrianWhite.copy(alpha = 0.85f),
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(32.dp))

            LinearProgressIndicator(
                modifier = Modifier.width(160.dp),
                color = SyrianGreenLight,
                trackColor = SyrianWhite.copy(alpha = 0.25f)
            )
        }
    }
}
