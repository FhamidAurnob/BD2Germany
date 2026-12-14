package com.bd2germany.app.ui.splash

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Flight
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bd2germany.app.ui.theme.BD2GermanyTheme
import com.bd2germany.app.ui.theme.BdGreen
import com.bd2germany.app.ui.theme.BdRed
import com.bd2germany.app.ui.theme.Brand
import com.bd2germany.app.ui.theme.DeGold
import com.bd2germany.app.ui.theme.DeRed
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.sin
import kotlin.random.Random

private data class Star(val x: Float, val y: Float, val radius: Float, val phase: Float)

/**
 * Animated start page: a plane flies a glowing route from Bangladesh to Germany
 * across a twinkling night sky, then the app name and tagline rise into view.
 */
@Composable
fun SplashScreen(onFinished: () -> Unit) {
    val finish by rememberUpdatedState(onFinished)

    val flight = remember { Animatable(0f) }
    val landing = remember { Animatable(0f) }
    val titleAlpha = remember { Animatable(0f) }
    val titleRise = remember { Animatable(36f) }
    val taglineAlpha = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        delay(250)
        launch { flight.animateTo(1f, tween(durationMillis = 1800, easing = FastOutSlowInEasing)) }
        delay(1700)
        launch { landing.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow)) }
        launch { titleAlpha.animateTo(1f, tween(600)) }
        launch { titleRise.animateTo(0f, spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessLow)) }
        delay(450)
        taglineAlpha.animateTo(1f, tween(600))
        delay(900)
        finish()
    }

    val loop = rememberInfiniteTransition(label = "splash-loop")
    val twinkle by loop.animateFloat(
        initialValue = 0f,
        targetValue = (2 * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(4000, easing = LinearEasing)),
        label = "twinkle",
    )
    val pulse by loop.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1500, easing = LinearEasing), RepeatMode.Restart),
        label = "pulse",
    )

    val stars = remember {
        val rnd = Random(7)
        List(70) { Star(rnd.nextFloat(), rnd.nextFloat(), 0.6f + rnd.nextFloat() * 1.8f, rnd.nextFloat() * 6.28f) }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brand.nightSky),
    ) {
        // Twinkling stars across the whole screen
        Canvas(Modifier.fillMaxSize()) {
            stars.forEach { s ->
                val a = 0.25f + 0.75f * abs(sin(twinkle + s.phase))
                drawCircle(Color.White.copy(alpha = a * 0.8f), radius = s.radius.dp.toPx(), center = Offset(s.x * size.width, s.y * size.height))
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            FlightRoute(
                progress = flight.value,
                landing = landing.value,
                pulse = pulse,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(260.dp),
            )

            Spacer(Modifier.height(28.dp))

            Text(
                text = buildAnnotatedString {
                    withStyle(SpanStyle(color = BdGreen)) { append("BD") }
                    withStyle(SpanStyle(color = DeGold)) { append("2") }
                    withStyle(SpanStyle(color = Color.White)) { append("Germany") }
                },
                style = MaterialTheme.typography.displaySmall.copy(fontSize = 40.sp),
                modifier = Modifier.graphicsLayer {
                    alpha = titleAlpha.value
                    translationY = titleRise.value.dp.toPx()
                },
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = "Your path from Bangladesh to German universities",
                style = MaterialTheme.typography.bodyLarge,
                color = Color.White.copy(alpha = 0.72f),
                modifier = Modifier.alpha(taglineAlpha.value),
            )
        }

        LoadingDots(
            twinkle = twinkle,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 56.dp)
                .alpha(taglineAlpha.value),
        )

        Text(
            text = buildAnnotatedString {
                withStyle(SpanStyle(color = Color.White.copy(alpha = 0.55f))) { append("Made by ") }
                withStyle(SpanStyle(color = DeGold, fontWeight = FontWeight.SemiBold)) { append("Fhamid") }
            },
            style = MaterialTheme.typography.labelLarge.copy(letterSpacing = 1.sp),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 20.dp)
                .graphicsLayer {
                    alpha = taglineAlpha.value
                    translationY = (1f - taglineAlpha.value) * 12.dp.toPx()
                },
        )
    }
}

@Composable
private fun FlightRoute(progress: Float, landing: Float, pulse: Float, modifier: Modifier = Modifier) {
    val plane = rememberVectorPainter(Icons.Filled.Flight)
    val textMeasurer = rememberTextMeasurer()
    val labelStyle = TextStyle(color = Color.White.copy(alpha = 0.85f), fontSize = 12.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.2.sp)

    Canvas(modifier) {
        val start = Offset(size.width * 0.14f, size.height * 0.80f)
        val end = Offset(size.width * 0.86f, size.height * 0.24f)
        val control = Offset(size.width * 0.40f, -size.height * 0.10f)

        val route = Path().apply {
            moveTo(start.x, start.y)
            quadraticTo(control.x, control.y, end.x, end.y)
        }
        val measure = PathMeasure().apply { setPath(route, false) }
        val travelled = measure.length * progress

        // Faint full route so the journey is visible ahead of the plane
        drawPath(
            route,
            color = Color.White.copy(alpha = 0.10f),
            style = Stroke(width = 2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 14f))),
        )

        if (travelled > 0f) {
            val flown = Path()
            measure.getSegment(0f, travelled, flown, true)
            drawPath(flown, color = DeGold.copy(alpha = 0.22f), style = Stroke(width = 10.dp.toPx(), cap = StrokeCap.Round))
            drawPath(
                flown,
                color = DeGold,
                style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round, pathEffect = PathEffect.dashPathEffect(floatArrayOf(18f, 12f))),
            )
        }

        // Bangladesh: green disc with red sun, always pulsing
        pulseRing(start, BdGreen, pulse)
        drawCircle(BdGreen, radius = 14.dp.toPx(), center = start)
        drawCircle(BdRed, radius = 6.5.dp.toPx(), center = start.copy(x = start.x - 1.dp.toPx()))

        // Germany: lights up gold when the plane lands
        val landScale = 0.55f + 0.45f * landing
        if (landing > 0f) pulseRing(end, DeGold, pulse)
        drawCircle(DeGold.copy(alpha = 0.35f + 0.65f * landing), radius = 12.dp.toPx() * landScale, center = end)
        drawCircle(DeRed.copy(alpha = landing), radius = 5.dp.toPx() * landScale, center = end)

        drawLabel(textMeasurer, "BANGLADESH", start + Offset(0f, 26.dp.toPx()), labelStyle)
        drawLabel(textMeasurer, "GERMANY", end + Offset(0f, 24.dp.toPx()), labelStyle.copy(color = labelStyle.color.copy(alpha = 0.3f + 0.55f * landing)))

        // The plane, nose following the curve's direction
        if (progress in 0.001f..0.999f) {
            val pos = measure.getPosition(travelled)
            val tangent = measure.getTangent(travelled)
            val angle = Math.toDegrees(atan2(tangent.y, tangent.x).toDouble()).toFloat() + 90f
            val s = 30.dp.toPx()
            translate(pos.x - s / 2f, pos.y - s / 2f) {
                rotate(angle, pivot = Offset(s / 2f, s / 2f)) {
                    with(plane) { draw(Size(s, s), colorFilter = ColorFilter.tint(Color.White)) }
                }
            }
        }
    }
}

private fun DrawScope.pulseRing(center: Offset, color: Color, pulse: Float) {
    drawCircle(
        color = color.copy(alpha = (1f - pulse) * 0.5f),
        radius = (14f + pulse * 22f).dp.toPx(),
        center = center,
        style = Stroke(width = 2.dp.toPx()),
    )
}

private fun DrawScope.drawLabel(
    measurer: androidx.compose.ui.text.TextMeasurer,
    text: String,
    anchorTopCenter: Offset,
    style: TextStyle,
) {
    val layout = measurer.measure(text, style)
    drawText(layout, topLeft = Offset(anchorTopCenter.x - layout.size.width / 2f, anchorTopCenter.y))
}

@Composable
private fun LoadingDots(twinkle: Float, modifier: Modifier = Modifier) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(BdGreen, DeGold, BdRed).forEachIndexed { i, c ->
            val a = 0.3f + 0.7f * abs(sin(twinkle * 1.5f + i * 0.8f))
            Box(
                Modifier
                    .size(8.dp)
                    .alpha(a)
                    .background(c, CircleShape),
            )
        }
    }
}

@Preview
@Composable
private fun SplashPreview() {
    BD2GermanyTheme { SplashScreen(onFinished = {}) }
}
