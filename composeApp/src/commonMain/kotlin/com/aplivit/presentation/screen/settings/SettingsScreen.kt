package com.aplivit.presentation.screen.settings

import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import com.aplivit.account.AccountDeletion
import com.aplivit.account.DeletionResult
import com.aplivit.config.offlineOnly
import kotlinx.coroutines.launch
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.remember
import com.aplivit.core.domain.model.AppLanguage
import com.aplivit.core.port.ProgressRepository
import com.aplivit.core.port.SpeechSynthesizer
import com.aplivit.presentation.component.AppColors
import com.aplivit.shared.stringsFor
import org.koin.compose.koinInject

private val languageFlags = mapOf(
    AppLanguage.SPANISH to "🇦🇷",
    AppLanguage.ENGLISH to "🇺🇸",
    AppLanguage.FRENCH to "🇫🇷"
)

@Composable
fun SettingsScreen(onBack: () -> Unit, onRestart: () -> Unit) {
    val accountDeletion: AccountDeletion = koinInject()
    val scope = rememberCoroutineScope()
    var eraseStep by remember { mutableStateOf<EraseStep>(EraseStep.Idle) }
    val repo: ProgressRepository = koinInject()
    val tts: SpeechSynthesizer = koinInject()
    val contentRepository: com.aplivit.core.port.ContentRepository = koinInject()
    val vm: SettingsViewModel = remember { SettingsViewModel(repo, tts, contentRepository) }
    val state by vm.state.collectAsState()

    val strings = stringsFor(state.selectedLanguage)

    LaunchedEffect(Unit) {
        tts.speakAndWait(strings.settings)
    }

    val eraseLabel = if (offlineOnly) strings.resetProgress else strings.deleteAccount

    if (eraseStep == EraseStep.Idle) Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        IconButton(onClick = onBack, modifier = Modifier.align(Alignment.Start).size(56.dp)) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = strings.back, tint = AppColors.InkDark)
        }
        Text(
            text = strings.settings,
            fontSize = 28.sp,
            fontWeight = FontWeight.ExtraBold,
            color = AppColors.InkDark,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
        Text(
            text = strings.selectLanguage,
            fontSize = 16.sp,
            color = AppColors.InkDark.copy(alpha = 0.5f),
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )

        AppLanguage.entries.forEach { language ->
            val isSelected = language == state.selectedLanguage
            LanguageCard(
                language = language,
                flag = languageFlags[language] ?: "",
                isSelected = isSelected,
                onClick = {
                    vm.selectLanguage(language)
                    if (isSelected) onBack() else onRestart()
                }
            )
        }

        // Separado de los idiomas para que no se toque sin querer.
        OutlinedButton(
            onClick = { tts.stop(); eraseStep = EraseStep.Confirm },
            modifier = Modifier.padding(top = 32.dp).fillMaxWidth().height(72.dp),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFC62828))
        ) {
            Icon(Icons.Filled.Delete, contentDescription = null, modifier = Modifier.size(32.dp))
            Text(text = "  $eraseLabel", fontSize = 20.sp)
        }
    }

    EraseDataOverlay(
        step = eraseStep,
        question = if (offlineOnly) strings.resetProgressQuestion else strings.deleteAccountQuestion,
        strings = strings,
        tts = tts,
        onConfirm = {
            if (offlineOnly) {
                accountDeletion.resetLocalData()
                onRestart()
            } else {
                eraseStep = EraseStep.Working
                scope.launch {
                    val result = accountDeletion.deleteAccount()
                    // En éxito no hay nada que hacer acá: App muestra "cuenta eliminada".
                    if (result != DeletionResult.SUCCESS) eraseStep = EraseStep.Failed(result)
                }
            }
        },
        onDismiss = { eraseStep = EraseStep.Idle }
    )
}

@Composable
private fun LanguageCard(
    language: AppLanguage,
    flag: String,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val borderColor = if (isSelected) AppColors.FeedbackCorrect else Color.Transparent
    val borderWidth = if (isSelected) 3.dp else 0.dp

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .height(80.dp)
            .border(borderWidth, borderColor, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isSelected) AppColors.OutlineSoft else AppColors.BgWhite
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(text = flag, fontSize = 32.sp)
            Text(
                text = "  ${language.displayName}",
                fontSize = 22.sp,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                color = AppColors.InkDark
            )
        }
    }
}
