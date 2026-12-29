package com.cloudreel.mobile.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp

private const val SHORT_SCREEN_DP = 480
private const val TWO_COLUMN_DP = 560

/** A phone held sideways: wide but very short, so one tall column would hide half the screen. */
internal fun isPhoneSideways(widthDp: Int, heightDp: Int): Boolean = heightDp < SHORT_SCREEN_DP && widthDp >= TWO_COLUMN_DP

/** Any device held sideways with room for two columns: a phone or a tablet. */
internal fun isWideScreen(widthDp: Int, heightDp: Int): Boolean = widthDp > heightDp && widthDp >= TWO_COLUMN_DP

@Composable
fun isPhoneSideways(): Boolean = LocalConfiguration.current.let { isPhoneSideways(it.screenWidthDp, it.screenHeightDp) }

@Composable
fun isWideScreen(): Boolean = LocalConfiguration.current.let { isWideScreen(it.screenWidthDp, it.screenHeightDp) }

/** Sideways, the camera hole and the navigation buttons can sit at the left or right edge; this keeps content clear of them. */
@Composable
fun Modifier.sideInsets(): Modifier = windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))

/**
 * The body of a screen on a phone held sideways: what the screen is about at the [start], what to do at the [end].
 * Each side is centred and scrolls by itself. [footer] (the main button) stays at the bottom of the end side; while the
 * keyboard is open there is no room for that, so it scrolls with the rest.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ColumnScope.TwoPane(
    start: @Composable ColumnScope.() -> Unit,
    end: @Composable ColumnScope.() -> Unit,
    startWeight: Float = 1f,
    footer: (@Composable ColumnScope.() -> Unit)? = null
) {
    val isTyping = WindowInsets.isImeVisible
    Row(
        modifier = Modifier
            .weight(1f)
            .fillMaxWidth()
            .navigationBarsPadding()
            .imePadding()
            .padding(horizontal = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(28.dp)
    ) {
        Pane(Modifier.weight(startWeight).fillMaxHeight(), start)
        Column(Modifier.weight(1f).fillMaxHeight()) {
            Pane(Modifier.weight(1f)) {
                end()
                if (isTyping && footer != null) Footer(footer)
            }
            if (!isTyping && footer != null) Footer(footer)
        }
    }
}

@Composable
private fun Pane(modifier: Modifier, content: @Composable ColumnScope.() -> Unit) {
    BoxWithConstraints(modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .heightIn(min = maxHeight)
                .padding(vertical = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            content = content
        )
    }
}

@Composable
private fun Footer(content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        content = content
    )
}
