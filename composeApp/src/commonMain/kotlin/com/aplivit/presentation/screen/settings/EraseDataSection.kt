package com.aplivit.presentation.screen.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aplivit.account.DeletionResult
import com.aplivit.core.port.SpeechSynthesizer
import com.aplivit.presentation.component.AppColors
import com.aplivit.shared.AppStrings

sealed interface EraseStep {
    data object Idle : EraseStep
    data object Confirm : EraseStep
    data object Working : EraseStep
    data class Failed(val reason: DeletionResult) : EraseStep
}

/** Confirmación, espera y error del borrado. Cada paso se entiende con ícono + audio. */
@Composable
fun EraseDataOverlay(
    step: EraseStep,
    question: String,
    strings: AppStrings,
    tts: SpeechSynthesizer,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val message = when (step) {
        EraseStep.Idle -> return
        EraseStep.Confirm -> question
        EraseStep.Working -> ""
        is EraseStep.Failed ->
            if (step.reason == DeletionResult.NO_CONNECTION) strings.deleteNoConnection
            else strings.deleteFailed
    }

    LaunchedEffect(step) {
        if (message.isNotEmpty()) tts.speak(message)
    }

    Column(
        modifier = Modifier.fillMaxSize().background(AppColors.BgWhite).padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(32.dp, Alignment.CenterVertically)
    ) {
        if (step == EraseStep.Working) {
            CircularProgressIndicator()
            return@Column
        }

        val icon = when {
            step == EraseStep.Confirm -> Icons.Filled.Delete
            (step as EraseStep.Failed).reason == DeletionResult.NO_CONNECTION -> Icons.Filled.CloudOff
            else -> Icons.Filled.Warning
        }
        Icon(icon, contentDescription = null, tint = AppColors.InkDark, modifier = Modifier.size(96.dp))
        Text(
            text = message,
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
            color = AppColors.InkDark,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )

        if (step == EraseStep.Confirm) {
            Row(horizontalArrangement = Arrangement.spacedBy(48.dp)) {
                BigButton(Icons.Filled.Close, "No", AppColors.InkDark) { tts.stop(); onDismiss() }
                BigButton(Icons.Filled.Check, "Yes", Color(0xFFC62828)) { tts.stop(); onConfirm() }
            }
        } else {
            BigButton(Icons.Filled.Close, "Close", AppColors.InkDark) { tts.stop(); onDismiss() }
        }
    }
}

@Composable
private fun BigButton(icon: ImageVector, label: String, color: Color, onClick: () -> Unit) {
    FilledIconButton(
        onClick = onClick,
        modifier = Modifier.size(104.dp),
        colors = IconButtonDefaults.filledIconButtonColors(containerColor = color, contentColor = Color.White)
    ) {
        Icon(icon, contentDescription = label, modifier = Modifier.size(64.dp))
    }
}
