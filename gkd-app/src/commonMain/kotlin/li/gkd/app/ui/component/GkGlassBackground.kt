package li.gkd.app.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.unit.dp
import io.github.suqi8.coui.kmp.basic.couiGlassSurface
import io.github.suqi8.coui.kmp.basic.rememberGlassHighlight
import io.github.suqi8.coui.kmp.blur.LocalBackdrop
import io.github.suqi8.coui.kmp.blur.layerBackdrop
import io.github.suqi8.coui.kmp.blur.rememberLayerBackdrop

@Composable
fun gkGlassBackgroundBrush(): Brush {
    val colors = MaterialTheme.colorScheme
    return Brush.linearGradient(
        listOf(colors.background, colors.primaryContainer.copy(alpha = 0.45f).compositeOver(colors.background), colors.background)
    )
}

@Composable
fun GkGlassBackground(content: @Composable () -> Unit) {
    val backdrop = rememberLayerBackdrop()
    val background = gkGlassBackgroundBrush()
    Box(Modifier.fillMaxSize()) {
        // Capture only this static sibling, so glass never samples itself.
        Box(Modifier.fillMaxSize().layerBackdrop(backdrop).background(background))
        CompositionLocalProvider(LocalBackdrop provides backdrop, content = content)
    }
}

@Composable
fun Modifier.gkGlassSurface(shape: Shape = RoundedCornerShape(32.dp)): Modifier {
    val color = MaterialTheme.colorScheme.surface
    val backdrop = LocalBackdrop.current
    return couiGlassSurface(
        backdrop = backdrop, shape = shape, containerColor = color,
        fallback = Modifier.background(color, shape), containerAlpha = 0.65f,
        highlight = rememberGlassHighlight(backdrop = backdrop),
    )
}
