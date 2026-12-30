package com.veilleuse.ui

import android.view.WindowInsets
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.veilleuse.R
import com.veilleuse.core.Appearance
import com.veilleuse.core.LedSettings
import com.veilleuse.core.Point
import com.veilleuse.core.Screen
import com.veilleuse.core.movedBy
import com.veilleuse.overlay.LightPainter
import com.veilleuse.overlay.screenShape

/**
 * The whole screen, black, with the light where it will really be. Dragging works from anywhere, so
 * the finger doesn't cover the light. The arrows move it by a single pixel.
 */
@Composable
fun PositionScreen(settings: LedSettings, edit: Edit, onBack: () -> Unit) {
    var look by remember { mutableStateOf(settings.appearance) }
    val view = LocalView.current
    val density = LocalDensity.current.density
    val window = LocalActivity.current?.window
    DisposableEffect(window) {
        window?.insetsController?.hide(WindowInsets.Type.systemBars())
        onDispose { window?.insetsController?.show(WindowInsets.Type.systemBars()) }
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black)
            .pointerInput(Unit) {
                detectDragGestures { change, drag ->
                    change.consume()
                    val screen = Screen(size.width.toFloat(), size.height.toFloat(), density)
                    look = look.movedBy(drag.x, drag.y, screen)
                }
            }
            .drawWithCache {
                val screen = screenShape(view, size.width, size.height)
                val painter = LightPainter(look, screen)
                onDrawBehind {
                    drawIntoCanvas { painter.draw(it.nativeCanvas, listOf(settings.defaultColor), 1f, Point(0f, 0f)) }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier.padding(32.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(stringResource(R.string.position_hint), textAlign = TextAlign.Center)
            Arrows { dx, dy ->
                look = look.movedBy(dx, dy, Screen(view.width.toFloat(), view.height.toFloat(), density))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton(
                    onClick = {
                        val start = Appearance()
                        look = look.copy(
                            x = start.x,
                            y = start.y,
                            ringOffsetXDp = start.ringOffsetXDp,
                            ringOffsetYDp = start.ringOffsetYDp,
                        )
                    },
                ) { Text(stringResource(R.string.reset)) }
                Button(
                    onClick = {
                        edit { it.copy(appearance = look) }
                        onBack()
                    },
                ) { Text(stringResource(R.string.done)) }
            }
        }
    }
}

/** Calls [onMove] with one pixel to the right and down, or less than zero for the other directions. */
@Composable
private fun Arrows(onMove: (Float, Float) -> Unit) {
    @Composable
    fun Arrow(name: Int, degrees: Float, dx: Float, dy: Float) = FilledTonalIconButton(onClick = { onMove(dx, dy) }) {
        Icon(
            painterResource(R.drawable.ic_chevron),
            contentDescription = stringResource(name),
            Modifier
                .size(20.dp)
                .rotate(degrees),
        )
    }
    // Left stays left, also in languages written from right to left.
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Arrow(R.string.nudge_up, -90f, 0f, -1f)
            Row(horizontalArrangement = Arrangement.spacedBy(48.dp)) {
                Arrow(R.string.nudge_left, 180f, -1f, 0f)
                Arrow(R.string.nudge_right, 0f, 1f, 0f)
            }
            Arrow(R.string.nudge_down, 90f, 0f, 1f)
        }
    }
}
