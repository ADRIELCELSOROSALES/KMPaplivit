package com.aplivit.presentation.component

import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.SupervisorAccount
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val HOLD_MS = 3_000
private const val STEP_MS = 50

/**
 * Acceso para tutor/docente: hay que mantenerlo presionado 3 segundos, así un toque accidental
 * del alumno no hace nada. El anillo muestra cuánto falta y [onPressStart] lo anuncia por audio.
 *
 * El tiempo se cuenta con delay() y no con una animación: con las animaciones del sistema
 * desactivadas una animación termina al instante y se saltearía la espera.
 */
@Composable
fun TutorButton(
    onPressStart: () -> Unit,
    onUnlocked: () -> Unit,
    size: Dp = 56.dp
) {
    var progress by remember { mutableStateOf(0f) }
    val scope = rememberCoroutineScope()
    val currentOnPressStart by rememberUpdatedState(onPressStart)
    val currentOnUnlocked by rememberUpdatedState(onUnlocked)

    Box(
        Modifier
            .size(size)
            .pointerInput(Unit) {
                detectTapGestures(
                    onPress = {
                        currentOnPressStart()
                        val holding = scope.launch {
                            for (step in 1..HOLD_MS / STEP_MS) {
                                delay(STEP_MS.toLong())
                                progress = step * STEP_MS / HOLD_MS.toFloat()
                            }
                            currentOnUnlocked()
                        }
                        tryAwaitRelease()
                        holding.cancel()
                        progress = 0f
                    }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        Box(Modifier.size(size).border(1.dp, AppColors.OutlineSoft, androidx.compose.foundation.shape.CircleShape))
        CircularProgressIndicator(
            progress = { progress },
            modifier = Modifier.size(size),
            color = AppColors.FeedbackCorrect,
            strokeWidth = 5.dp
        )
        Icon(
            Icons.Filled.SupervisorAccount,
            contentDescription = "Tutor settings",
            tint = AppColors.InkDark,
            modifier = Modifier.size(size / 2)
        )
    }
}
