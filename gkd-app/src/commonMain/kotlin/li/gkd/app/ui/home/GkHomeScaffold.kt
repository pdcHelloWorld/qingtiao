package li.gkd.app.ui.home

import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import io.github.suqi8.coui.kmp.basic.BottomFloatingAccessoryNavigationBar
import io.github.suqi8.coui.kmp.basic.BottomFloatingNavigationBarItem
import io.github.suqi8.coui.kmp.blur.layerBackdrop
import io.github.suqi8.coui.kmp.blur.rememberLayerBackdrop
import io.github.suqi8.coui.kmp.squircle.LocalSquircleEnabled
import li.gkd.app.ui.component.GkScaffold
import li.gkd.app.ui.component.gkGlassBackgroundBrush

// A desktop device profile supplies Android's bottom inset; Android uses native defaults.
val LocalHomeNavigationInsets = staticCompositionLocalOf<WindowInsets?> { null }

@Composable
fun GkHomeScaffold(
    page: ScaffoldExt,
    selectedTab: BottomNavItem,
    onSelectTab: (BottomNavItem) -> Unit
) {
    val background = gkGlassBackgroundBrush()
    val backdrop = rememberLayerBackdrop {
        drawRect(background)
        drawContent()
    }
    val direction = LocalLayoutDirection.current
    GkScaffold(
        modifier = page.modifier, topBar = page.topBar,
        containerColor = Color.Transparent,
        floatingActionButton = page.floatingActionButton,
        contentColor = MaterialTheme.colorScheme.onBackground,
    ) { padding ->
        Box(Modifier.fillMaxSize()) {
            Box(Modifier.fillMaxSize().layerBackdrop(backdrop)) {
                page.content(PaddingValues(
                    start = padding.calculateStartPadding(direction),
                    top = padding.calculateTopPadding(),
                    end = padding.calculateEndPadding(direction),
                ))
            }
            Box(Modifier.align(Alignment.BottomCenter).windowInsetsPadding(
                LocalHomeNavigationInsets.current ?: WindowInsets.navigationBars
            )) {
                CompositionLocalProvider(LocalSquircleEnabled provides false) {
                    BottomFloatingAccessoryNavigationBar(backdrop = backdrop, containerAlpha = 0.55f) {
                        BottomNavItem.allSubObjects.forEach { item ->
                            BottomFloatingNavigationBarItem(
                                selected = item == selectedTab, onClick = { onSelectTab(item) },
                                icon = item.icon, label = item.label)
                        }
                    }
                }
            }
        }
    }
}
