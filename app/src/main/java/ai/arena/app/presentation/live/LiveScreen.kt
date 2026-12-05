package ai.arena.app.presentation.live

import ai.arena.app.presentation.theme.AccentBlue
import ai.arena.app.presentation.theme.AccentViolet
import ai.arena.app.presentation.theme.ErrorRed
import ai.arena.app.presentation.theme.OnAccent
import ai.arena.app.presentation.theme.PureBlack
import ai.arena.app.presentation.theme.SurfaceDark
import ai.arena.app.presentation.theme.TextPrimary
import ai.arena.app.presentation.theme.TextSecondary
import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import kotlin.math.PI
import kotlin.math.sin

@Composable
fun LiveRoute(
    viewModel: LiveViewModel,
    navController: NavHostController,
) {
    val ui by viewModel.ui.collectAsStateWithLifecycle()
    val level by viewModel.level.collectAsStateWithLifecycle()
    val partial by viewModel.partialText.collectAsStateWithLifecycle()
    val context = LocalContext.current

    var hasPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED,
        )
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasPermission = granted
        if (granted) viewModel.start()
    }

    LaunchedEffect(hasPermission) {
        if (hasPermission) viewModel.start()
    }
    DisposableEffect(Unit) {
        onDispose { viewModel.stopAll() }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(PureBlack)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Live",
                style = MaterialTheme.typography.titleLarge,
                color = TextPrimary,
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 12.dp),
            )
            IconButton(onClick = { navController.popBackStack() }) {
                Icon(
                    imageVector = Icons.Outlined.Close,
                    contentDescription = "Закрыть Live-режим",
                    tint = TextPrimary,
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.weight(1f))

            LiveOrb(
                level = level,
                active = ui.listening || ui.speaking,
                modifier = Modifier.size(220.dp),
            )

            Spacer(Modifier.height(28.dp))
            Text(
                text = if (!hasPermission) "Нужен доступ к микрофону" else ui.status,
                style = MaterialTheme.typography.labelLarge,
                color = TextSecondary,
            )
            Spacer(Modifier.height(14.dp))

            val heard = if (ui.listening && partial.isNotBlank()) partial else ui.userText
            if (heard.isNotBlank()) {
                Text(
                    text = heard,
                    style = MaterialTheme.typography.bodyLarge,
                    color = TextSecondary,
                    textAlign = TextAlign.Center,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(10.dp))
            }
            if (ui.assistantText.isNotBlank()) {
                Text(
                    text = ui.assistantText,
                    style = MaterialTheme.typography.bodyLarge,
                    color = TextPrimary,
                    textAlign = TextAlign.Center,
                    maxLines = 6,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            ui.error?.let { error ->
                Spacer(Modifier.height(10.dp))
                Text(
                    text = error,
                    style = MaterialTheme.typography.bodyMedium,
                    color = ErrorRed,
                    textAlign = TextAlign.Center,
                )
            }

            Spacer(Modifier.weight(1f))

            Box(
                modifier = Modifier
                    .padding(bottom = 40.dp)
                    .size(76.dp)
                    .clip(CircleShape)
                    .background(if (ui.listening) AccentBlue else SurfaceDark)
                    .clickable {
                        if (hasPermission) {
                            viewModel.onMicClick()
                        } else {
                            permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (ui.listening || ui.speaking) {
                        Icons.Outlined.Stop
                    } else {
                        Icons.Outlined.Mic
                    },
                    contentDescription = "Микрофон",
                    tint = if (ui.listening) OnAccent else TextPrimary,
                    modifier = Modifier.size(32.dp),
                )
            }
        }
    }
}

/** Анимированный «сгусток» из градиентных колец, реагирующий на громкость. */
@Composable
private fun LiveOrb(level: Float, active: Boolean, modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "orb")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1600, easing = LinearEasing), RepeatMode.Restart),
        label = "orbPhase",
    )
    val amplitude by animateFloatAsState(
        targetValue = if (active) 0.45f + level * 0.55f else 0.2f,
        label = "orbAmplitude",
    )
    val colors = listOf(AccentBlue, AccentViolet)

    Canvas(modifier) {
        val base = size.minDimension / 2f
        for (ring in 3 downTo 0) {
            val fraction = ring / 3f
            val wobble = if (active) 0.03f * sin((phase + fraction) * 2f * PI.toFloat()) else 0f
            val radius = base * (0.32f + fraction * 0.62f * amplitude + wobble)
            drawCircle(
                brush = Brush.linearGradient(colors),
                radius = radius,
                alpha = 0.16f + (1f - fraction) * 0.42f,
            )
        }
    }
}
