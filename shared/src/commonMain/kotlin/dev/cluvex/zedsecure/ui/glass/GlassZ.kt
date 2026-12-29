package dev.cluvex.zedsecure.ui.glass

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import org.jetbrains.compose.resources.painterResource
import dev.cluvex.zedsecure.shared.resources.Res
import dev.cluvex.zedsecure.shared.resources.brand_logo
import dev.cluvex.zedsecure.shared.resources.brand_mark
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.isRenderEffectSupported

private const val ZX = 0.00f
private const val ZY = 0.00f
private const val ZW = 360.20f
private const val ZH = 110.00f

private val ZedPath: Path by lazy { PathParser().parsePathString(GlassIcons.ZedMark).toPath() }

private val ZedLength: Float by lazy {
    val measure = PathMeasure()
    measure.setPath(ZedPath, false)
    measure.length
}

val GlassZShape = GenericShape { size, _ ->
    val s = minOf(size.width / ZW, size.height / ZH)
    val dx = (size.width - ZW * s) / 2f
    val dy = (size.height - ZH * s) / 2f
    val src = ZedPath
    addPath(src, Offset(-ZX + dx / s, -ZY + dy / s))
    transform(scaleMatrix(s, s))
}

private fun scaleMatrix(sx: Float, sy: Float): androidx.compose.ui.graphics.Matrix =
    androidx.compose.ui.graphics.Matrix().apply { scale(sx, sy, 1f) }

enum class GlassZPhase { Off, Busy, On }

@Immutable
private data class ZLook(
    val a: Color,
    val b: Color,
    val hi: Float,
    val lo: Float,
    val shade: Float,
    val spec: Float,
    val rim: Color,
    val shadow: Color,
    val caust: Float,
    val shine: Float,
    val glowA: Color,
    val glowB: Color,
    val glowC: Color,
    val glow: Float,
)

private fun zLook(phase: GlassZPhase, dark: Boolean, tint: Color): ZLook = when (phase) {
    GlassZPhase.On -> ZLook(
        a = if (dark) Color(203, 242, 75).copy(alpha = 0.55f) else Color(190, 235, 80).copy(alpha = 0.8f),
        b = if (dark) Color(120, 210, 60).copy(alpha = 0.24f) else Color(130, 215, 70).copy(alpha = 0.52f),
        hi = 1f,
        lo = 0.6f,
        shade = if (dark) 0.1f else 0.16f,
        spec = 0.6f,
        rim = if (dark) Color.White.copy(alpha = 0.78f) else Color(70, 120, 20).copy(alpha = 0.42f),
        shadow = if (dark) Color(150, 225, 60).copy(alpha = 0.26f) else Color(120, 200, 50).copy(alpha = 0.32f),
        caust = 0.18f,
        shine = 0.85f,
        glowA = Color(0xFFCBF24B),
        glowB = Color(0xFF7BD83A),
        glowC = Color(0xFFB4F04F),
        glow = 1f,
    )
    GlassZPhase.Busy -> ZLook(
        a = tint.copy(alpha = if (dark) 0.36f else 0.52f),
        b = tint.copy(alpha = if (dark) 0.12f else 0.22f),
        hi = 0.95f,
        lo = 0.6f,
        shade = if (dark) 0.12f else 0.18f,
        spec = 0.5f,
        rim = if (dark) Color.White.copy(alpha = 0.65f) else tint.copy(alpha = 0.5f),
        shadow = tint.copy(alpha = 0.22f),
        caust = 0.28f,
        shine = 0.75f,
        glowA = tint.copy(alpha = 0.75f),
        glowB = tint.copy(alpha = 0.75f),
        glowC = tint.copy(alpha = 0.75f),
        glow = 0.7f,
    )
    GlassZPhase.Off -> if (dark) {
        ZLook(
            a = Color.White.copy(alpha = 0.26f),
            b = Color.White.copy(alpha = 0.07f),
            hi = 0.85f,
            lo = 0.35f,
            shade = 0.35f,
            spec = 0.45f,
            rim = Color.White.copy(alpha = 0.5f),
            shadow = Color.Black.copy(alpha = 0.55f),
            caust = 0.16f,
            shine = 0.6f,
            glowA = Color.Transparent,
            glowB = Color.Transparent,
            glowC = Color.Transparent,
            glow = 0f,
        )
    } else {
        ZLook(
            a = Color.White.copy(alpha = 0.84f),
            b = Color(158, 172, 200).copy(alpha = 0.52f),
            hi = 1f,
            lo = 0.85f,
            shade = 0.22f,
            spec = 0.72f,
            rim = Color(40, 55, 85).copy(alpha = 0.32f),
            shadow = Color(30, 40, 80).copy(alpha = 0.2f),
            caust = 0.42f,
            shine = 0.95f,
            glowA = Color.Transparent,
            glowB = Color.Transparent,
            glowC = Color.Transparent,
            glow = 0f,
        )
    }
}

private val ShineEasing = CubicBezierEasing(0.45f, 0f, 0.2f, 1f)

private val CaustStops = arrayOf(
    0f to Color(0xFF00C3FF),
    0.25f to Color(0xFF9A7CFF),
    0.5f to Color(0xFFC7F24E),
    0.75f to Color(0xFFFF8DC7),
    1f to Color(0xFF00C3FF),
)

@Composable
fun GlassZControl(
    phase: GlassZPhase,
    onClick: () -> Unit,
    label: String,
    animate: Boolean,
    modifier: Modifier = Modifier,
    width: Dp = 176.dp,
) {
    val c = Glass.colors
    val look = zLook(phase, c.dark, c.tint)
    val spec = tween<Color>(450)
    val bodyA by animateColorAsState(look.a, spec, label = "z-a")
    val bodyB by animateColorAsState(look.b, spec, label = "z-b")
    val rim by animateColorAsState(look.rim, spec, label = "z-rim")
    val shadowColor by animateColorAsState(look.shadow, spec, label = "z-shadow")
    val glowA by animateColorAsState(look.glowA, spec, label = "z-ga")
    val glowB by animateColorAsState(look.glowB, spec, label = "z-gb")
    val glowC by animateColorAsState(look.glowC, spec, label = "z-gc")
    val fspec = tween<Float>(450)
    val hi by animateFloatAsState(look.hi, fspec, label = "z-hi")
    val lo by animateFloatAsState(look.lo, fspec, label = "z-lo")
    val shade by animateFloatAsState(look.shade, fspec, label = "z-shade")
    val specular by animateFloatAsState(look.spec, fspec, label = "z-spec")
    val caust by animateFloatAsState(look.caust, fspec, label = "z-caust")
    val shine by animateFloatAsState(look.shine, fspec, label = "z-shine")
    val glow by animateFloatAsState(look.glow, tween(500), label = "z-glow")
    val busy = phase == GlassZPhase.Busy
    val busyAlpha by animateFloatAsState(if (busy) 1f else 0f, tween(300), label = "z-busy")

    val budget = dev.cluvex.zedsecure.ui.theme.LocalMotionBudget.current
    val ambient = animate && (busy || budget == dev.cluvex.zedsecure.ui.theme.MotionBudget.Full)
    val motion = rememberZMotion(ambient, busy)

    val height = width * (162f / 176f)
    val source = remember { MutableInteractionSource() }
    val blurOk = isRenderEffectSupported()
    Box(
        modifier
            .size(width + 44.dp, height + 48.dp)
            .glassPress(source, 1.06f)
            .semantics { contentDescription = label }
            .clickable(source, null, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        // The ring tells the state apart: green connected, amber working, grey off.
        val ringTarget = when (phase) {
            GlassZPhase.On -> Color(0xFF37E06B)
            GlassZPhase.Busy -> Color(0xFFF2B03C)
            GlassZPhase.Off -> Color(0xFF8E8E93).copy(alpha = 0.55f)
        }
        val ringColor by animateColorAsState(ringTarget, tween(450), label = "z-ring")
        val tileShape = RoundedCornerShape(width * 0.26f)
        Box(
            Modifier
                .size(width)
                .shadow(
                    if (phase == GlassZPhase.On) 22.dp else 10.dp,
                    tileShape,
                    clip = false,
                    ambientColor = ringColor.copy(alpha = 0.55f),
                    spotColor = ringColor.copy(alpha = 0.55f),
                )
                .clip(tileShape)
                .background(if (c.dark) Color(0xFF15171B) else Color(0xFFF4F5F7))
                .border(3.dp, ringColor, tileShape)
                .padding(7.dp),
            contentAlignment = Alignment.Center,
        ) {
            // The button shows the 365 mark itself (mark.png), not the square logo.
            Image(
                painter = painterResource(Res.drawable.brand_mark),
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize().padding(horizontal = width * 0.06f),
            )
        }
    }
}

private inline fun DrawScope.inZ(origin: Offset, target: Size, block: DrawScope.() -> Unit) {
    val s = minOf(target.width / ZW, target.height / ZH)
    val dx = origin.x + (target.width - ZW * s) / 2f
    val dy = origin.y + (target.height - ZH * s) / 2f
    withTransform({
        translate(dx, dy)
        scale(s, s, Offset.Zero)
        translate(-ZX, -ZY)
    }, block)
}

private class ZMotion(
    val caust: State<Float>,
    val shine: State<Float>,
    val scan: State<Float>,
    val trace: State<Float>,
    val breathe: State<Float>,
)

@Composable
private fun rememberZMotion(animate: Boolean, busy: Boolean): ZMotion {
    if (!animate) {
        return remember {
            ZMotion(
                caust = mutableFloatStateOf(157f),
                shine = mutableFloatStateOf(-400f),
                scan = mutableFloatStateOf(113f),
                trace = mutableFloatStateOf(0f),
                breathe = mutableFloatStateOf(0.75f),
            )
        }
    }
    val transition = rememberInfiniteTransition(label = "glass-z")
    val caust = transition.animateFloat(
        0f,
        315f,
        infiniteRepeatable(tween(7000, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "z-caustics",
    )
    val slow = transition.animateFloat(0f, 1f, infiniteRepeatable(tween(4400, easing = LinearEasing)), label = "z-shine-slow")
    val fast = transition.animateFloat(0f, 1f, infiniteRepeatable(tween(1700, easing = LinearEasing)), label = "z-shine-fast")
    val scan = transition.animateFloat(
        -20f,
        250f,
        infiniteRepeatable(tween(1200, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "z-scan",
    )
    val trace = transition.animateFloat(0f, 1f, infiniteRepeatable(tween(1500, easing = LinearEasing)), label = "z-trace")
    val breathe = transition.animateFloat(
        0.45f,
        0.9f,
        infiniteRepeatable(tween(3200, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "z-breathe",
    )
    val shine = remember(busy) {
        androidx.compose.runtime.derivedStateOf {
            val t = (if (busy) fast else slow).value
            if (t < 0.55f) -380f + 760f * ShineEasing.transform(t / 0.55f) else 380f
        }
    }
    return remember(caust, shine, scan, trace, breathe) { ZMotion(caust, shine, scan, trace, breathe) }
}

@Suppress("UNUSED_PARAMETER")
@Composable
fun GlassZMark(color: Color, modifier: Modifier = Modifier) {
    // Every brand spot uses the uploaded logo art, not a redrawn shape.
    Image(
        painter = painterResource(Res.drawable.brand_logo),
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = modifier.clip(RoundedCornerShape(26)),
    )
}

@Composable
fun BrandWordMark(modifier: Modifier = Modifier, tint: Color = Color(0xFFCBF24B)) {
    Canvas(modifier) {
        val s = minOf(size.width / ZW, size.height / ZH)
        val dx = (size.width - ZW * s) / 2f
        val dy = (size.height - ZH * s) / 2f
        withTransform({
            translate(dx, dy)
            scale(s, s, Offset.Zero)
            translate(-ZX, -ZY)
        }) {
            drawPath(ZedPath, tint)
        }
    }
}
