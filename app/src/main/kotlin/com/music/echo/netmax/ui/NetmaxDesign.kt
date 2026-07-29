package iad1tya.echo.music.netmax.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** NETMAX-only visual tokens. Echoora's existing Material theme remains unchanged. */
internal val NetmaxBlack = Color(0xFF000000)
internal val NetmaxSurface = Color(0xE9161616)
internal val NetmaxElevated = Color(0xFF242424)
internal val NetmaxRed = Color(0xFFE50914)
internal val NetmaxRedBright = Color(0xFFFF3B44)
internal val NetmaxMuted = Color(0xFFA8A8A8)
internal val NetmaxBorder = Color(0xFF343434)
internal val NetmaxSuccess = Color(0xFF5CDD95)

internal val NetmaxCardShape = RoundedCornerShape(20.dp)
internal val NetmaxSmallShape = RoundedCornerShape(14.dp)

@Composable
internal fun NetmaxAmbientBackground(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Box(
        modifier = modifier
            .background(NetmaxBlack)
            .drawBehind {
                // Soft static red bloom: AMOLED friendly and much cheaper than an animated blur.
                drawCircle(color = NetmaxRed.copy(alpha = 0.16f), radius = size.width * 0.78f, center = androidx.compose.ui.geometry.Offset(size.width * 0.77f, -size.width * 0.06f))
                drawCircle(color = NetmaxRed.copy(alpha = 0.05f), radius = size.width * 0.9f, center = androidx.compose.ui.geometry.Offset(size.width * 0.05f, size.height * 0.20f))
            },
    ) { content() }
}

@Composable
internal fun NetmaxGlassCard(
    modifier: Modifier = Modifier,
    shape: RoundedCornerShape = NetmaxCardShape,
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        color = NetmaxSurface,
        contentColor = Color.White,
        shape = shape,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        modifier = modifier.border(1.dp, NetmaxBorder.copy(alpha = 0.72f), shape),
    ) {
        Column(content = content)
    }
}

@Composable
internal fun NetmaxSectionHeader(
    title: String,
    eyebrow: String? = null,
    action: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    Row(modifier = modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Bottom) {
        Column {
            if (eyebrow != null) Text(eyebrow.uppercase(), color = NetmaxRed, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Black)
            Text(title, color = Color.White, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Black)
        }
        if (action != null && onAction != null) {
            Text(
                action.uppercase(),
                color = NetmaxRed,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Black,
                modifier = Modifier.clip(RoundedCornerShape(10.dp)).background(NetmaxRed.copy(alpha = 0.11f)).clickable(onClick = onAction).padding(horizontal = 9.dp, vertical = 7.dp),
            )
        }
    }
}

@Composable
internal fun NetmaxShimmerBlock(
    modifier: Modifier = Modifier,
    radius: Dp = 16.dp,
) {
    val transition = rememberInfiniteTransition(label = "netmax-shimmer")
    val alpha = transition.animateFloat(
        initialValue = 0.22f,
        targetValue = 0.64f,
        animationSpec = infiniteRepeatable(tween(900, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "netmax-shimmer-alpha",
    )
    Spacer(modifier = modifier.clip(RoundedCornerShape(radius)).background(NetmaxElevated).alpha(alpha.value))
}

@Composable
internal fun NetmaxLoadingSkeleton() {
    Column(modifier = Modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        NetmaxShimmerBlock(Modifier.width(122.dp).height(13.dp), 7.dp)
        NetmaxShimmerBlock(Modifier.width(238.dp).height(28.dp), 10.dp)
        NetmaxShimmerBlock(Modifier.fillMaxWidth().height(52.dp))
        NetmaxShimmerBlock(Modifier.fillMaxWidth().height(294.dp), 24.dp)
        NetmaxShimmerBlock(Modifier.width(156.dp).height(20.dp), 8.dp)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            repeat(2) { NetmaxShimmerBlock(Modifier.width(137.dp).height(200.dp), 17.dp) }
        }
    }
}

@Composable
internal fun NetmaxInfoPill(label: String, modifier: Modifier = Modifier) {
    Surface(color = Color.White.copy(alpha = 0.075f), shape = RoundedCornerShape(10.dp), modifier = modifier) {
        Text(label, color = NetmaxMuted, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp))
    }
}
