package com.cloudreel.mobile.ui.category

import androidx.compose.ui.unit.Dp
import com.cloudreel.mobile.ui.components.sideInsets
import com.cloudreel.mobile.ui.components.isPhoneSideways
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CellTower
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Podcasts
import androidx.compose.material.icons.filled.Sensors
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cloudreel.mobile.R
import com.cloudreel.mobile.theme.CRBrandGradient
import com.cloudreel.mobile.theme.CRMagenta
import com.cloudreel.mobile.theme.CRViolet
import com.cloudreel.mobile.theme.ErrorRed
import com.cloudreel.mobile.theme.LocalThemeController
import com.cloudreel.mobile.theme.forTheme
import com.cloudreel.mobile.ui.components.CloudReelHeader
import com.cloudreel.mobile.ui.components.SignOutDialog
import com.cloudreel.mobile.ui.components.contentWidth
import com.cloudreel.mobile.ui.home.HomeViewModel

private val LiveGradient = Brush.linearGradient(listOf(ErrorRed, CRMagenta))

/**
 * Home: the stacked CloudReel logo and one line of text, then two compact sections. Studio (join or host a
 * meeting) and CloudReel Go (go live or share mobile data), each with one filled main button over an outlined one. Everything sits centred with plenty of space around it, and scrolls on a short screen.
 */
@Composable
fun CategorySelectionScreen(
    viewModel: HomeViewModel,
    onJoinWithCode: () -> Unit,
    onGoLive: () -> Unit,
    onHostDebate: () -> Unit,
    onRelay: () -> Unit,
    onLogout: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsState()
    var isSignOutOpen by remember { mutableStateOf(false) }
    // The logo and sections fade and slide in once when the screen opens.
    val entrance = remember { MutableTransitionState(false).apply { targetState = true } }

    val studio: @Composable () -> Unit = {
        HomeSection(title = "Studio", caption = "Join or start a meeting", icon = Icons.Default.Groups, badge = CRBrandGradient, tint = CRViolet) {
            HomeButton("Join meeting", Icons.Default.Groups, background = CRBrandGradient, onClick = onJoinWithCode)
            OutlinedHomeButton(stringResource(R.string.start_as_host_title), Icons.Default.Podcasts, tint = CRViolet, onClick = onHostDebate)
        }
    }
    val go: @Composable () -> Unit = {
        HomeSection(
            title = "CloudReel Go",
            caption = "Go live from anywhere",
            icon = Icons.Default.Sensors,
            badge = LiveGradient,
            tint = ErrorRed
        ) {
            HomeButton("Stream live", Icons.Default.Videocam, background = SolidColor(ErrorRed), onClick = onGoLive)
            OutlinedHomeButton(stringResource(R.string.relay_title), Icons.Default.CellTower, tint = ErrorRed, onClick = onRelay)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
    // Soft colour blobs with faint broadcast icons fill the screen behind everything, in light and dark.
    HomeBackdrop(isDark = LocalThemeController.current.isDark)
    Column(modifier = Modifier.fillMaxSize().sideInsets()) {
        // Only the theme toggle (and sign out once signed in) at the top right; the logo lives in the body.
        CloudReelHeader(
            showSignOut = uiState.user != null,
            onSignOutClick = { isSignOutOpen = true },
            showLogo = false
        )

        if (isPhoneSideways()) {
            // A phone on its side: the logo on the left, both sections next to each other on the right.
            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .padding(start = 20.dp, end = 20.dp, bottom = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(Modifier.weight(0.5f), contentAlignment = Alignment.Center) {
                    EnteringSection(entrance, delayMillis = 0) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            StackedLogo(markWidth = 68.dp)
                            Spacer(Modifier.height(16.dp))
                            HomeQuestion()
                        }
                    }
                }
                Box(Modifier.weight(1f)) { EnteringSection(entrance, delayMillis = 80, content = studio) }
                Box(Modifier.weight(1f)) { EnteringSection(entrance, delayMillis = 160, content = go) }
            }
        } else {
            BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .contentWidth()
                        .heightIn(min = maxHeight)
                        .navigationBarsPadding()
                        .padding(horizontal = 20.dp, vertical = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    EnteringSection(entrance, delayMillis = 0) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            StackedLogo()
                            Spacer(Modifier.height(28.dp))
                            HomeQuestion()
                        }
                    }

                    Spacer(Modifier.height(40.dp))

                    EnteringSection(entrance, delayMillis = 80) {
                        studio()
                    }

                    Spacer(Modifier.height(20.dp))

                    EnteringSection(entrance, delayMillis = 160) {
                        go()
                    }
                }
            }
        }
    }
    }

    if (isSignOutOpen) {
        SignOutDialog(
            onSignOut = {
                isSignOutOpen = false
                viewModel.logout()
                onLogout()
            },
            onDismiss = { isSignOutOpen = false }
        )
    }
}

/** The CloudReel mark over the wordmark, as in CR_stacked.svg: the mark keeps its gradient, the word follows the theme. */
@Composable
private fun StackedLogo(markWidth: Dp = 92.dp) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.semantics(mergeDescendants = true) { contentDescription = "CloudReel" }
    ) {
        Image(painterResource(R.drawable.cloudreel_mark), contentDescription = null, modifier = Modifier.width(markWidth))
        Spacer(Modifier.height(14.dp))
        Image(
            painterResource(R.drawable.cloudreel_wordmark),
            contentDescription = null,
            colorFilter = ColorFilter.tint(MaterialTheme.colorScheme.onBackground),
            modifier = Modifier.width(markWidth * 1.63f)
        )
    }
}

@Composable
private fun HomeQuestion() {
    Text(
        text = "What would you like to do?",
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center
    )
}

@Composable
private fun EnteringSection(entrance: MutableTransitionState<Boolean>, delayMillis: Int, content: @Composable () -> Unit) {
    AnimatedVisibility(
        visibleState = entrance,
        enter = fadeIn(tween(300, delayMillis)) + slideInVertically(tween(300, delayMillis)) { height -> height / 8 }
    ) { content() }
}

/** A softly tinted panel: a small icon, the title and a one-line caption, then the section's two full-width buttons. */
@Composable
private fun HomeSection(
    title: String,
    caption: String,
    icon: ImageVector,
    badge: Brush,
    tint: Color,
    buttons: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(20.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            // Mostly solid, so the background pattern never shows behind the text and buttons.
            .background(MaterialTheme.colorScheme.background.copy(alpha = 0.88f))
            .background(tint.copy(alpha = 0.06f))
            .border(1.dp, tint.copy(alpha = 0.14f), shape)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(32.dp).clip(CircleShape).background(badge), contentAlignment = Alignment.Center) {
                Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onBackground)
                Text(caption, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(10.dp), content = buttons)
    }
}

/** The section's main action: filled, white text. */
@Composable
private fun HomeButton(text: String, icon: ImageVector, background: Brush, onClick: () -> Unit) {
    PillButton(text, icon, contentColor = Color.White, onClick = onClick, modifier = Modifier.background(background))
}

/** The section's second action: outlined in the section colour. */
@Composable
private fun OutlinedHomeButton(text: String, icon: ImageVector, tint: Color, onClick: () -> Unit) {
    val color = tint.forTheme()
    PillButton(text, icon, contentColor = color, onClick = onClick, modifier = Modifier.border(1.dp, color.copy(alpha = 0.6f), CircleShape))
}

/** Full-width pill that shrinks a little while pressed. [modifier] brings its fill or outline. */
@Composable
private fun PillButton(text: String, icon: ImageVector, contentColor: Color, onClick: () -> Unit, modifier: Modifier) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(if (isPressed) 0.97f else 1f, label = "homeButtonScale")
    Row(
        modifier = Modifier
            .scale(pressScale)
            .fillMaxWidth()
            .height(44.dp)
            .clip(CircleShape)
            .then(modifier)
            .clickable(interactionSource = interactionSource, indication = ripple(color = contentColor), role = Role.Button, onClick = onClick)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Icon(icon, contentDescription = null, tint = contentColor, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(8.dp))
        Text(text, color = contentColor, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
