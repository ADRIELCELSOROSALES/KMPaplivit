package com.aplivit.presentation.screen.account

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aplivit.core.domain.model.AppLanguage
import com.aplivit.core.port.SpeechSynthesizer
import com.aplivit.presentation.component.AppColors
import com.aplivit.shared.stringsFor

/** Pantalla tras borrar la cuenta: hasta que no se toque ▶ no hay login. */
@Composable
fun AccountDeletedScreen(language: AppLanguage, tts: SpeechSynthesizer, onPlay: () -> Unit) {
    val strings = stringsFor(language)

    LaunchedEffect(Unit) {
        tts.setLanguage(language)
        tts.speak(strings.accountDeleted)
    }

    Column(
        modifier = Modifier.fillMaxSize().background(AppColors.BgWhite).padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(32.dp, Alignment.CenterVertically)
    ) {
        Icon(
            Icons.Filled.CheckCircle,
            contentDescription = null,
            tint = AppColors.FeedbackCorrect,
            modifier = Modifier.size(96.dp)
        )
        Text(
            text = strings.accountDeleted,
            fontSize = 28.sp,
            fontWeight = FontWeight.Bold,
            color = AppColors.InkDark,
            textAlign = TextAlign.Center
        )
        FilledIconButton(
            onClick = {
                tts.stop()
                onPlay()
            },
            modifier = Modifier.size(120.dp),
            colors = IconButtonDefaults.filledIconButtonColors(containerColor = AppColors.FeedbackCorrect)
        ) {
            Icon(Icons.Filled.PlayArrow, contentDescription = "Play", modifier = Modifier.size(72.dp))
        }
    }
}
