package com.aplivit.presentation.screen.game

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aplivit.core.domain.usecase.CompleteGameUseCase
import com.aplivit.core.domain.usecase.GetLevelsUseCase
import com.aplivit.core.domain.usecase.NavigationUseCase
import com.aplivit.core.domain.usecase.UnlockNextLevelUseCase
import com.aplivit.core.domain.usecase.ValidatePronunciationUseCase
import com.aplivit.core.port.ContentRepository
import com.aplivit.core.port.ProgressRepository
import com.aplivit.core.port.SpeechRecognizer
import com.aplivit.core.port.SpeechSynthesizer
import com.aplivit.presentation.component.AppColors
import com.aplivit.presentation.component.BaseExerciseScreen
import com.aplivit.presentation.component.TutorButton
import org.koin.compose.koinInject

@Composable
fun GameScreen(
    levelId: Int,
    onCompleted: (nextLevelId: Int) -> Unit,
    onBackNavigate: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val getLevels: GetLevelsUseCase = koinInject()
    val completeGame: CompleteGameUseCase = koinInject()
    val unlockNext: UnlockNextLevelUseCase = koinInject()
    val validate: ValidatePronunciationUseCase = koinInject()
    val tts: SpeechSynthesizer = koinInject()
    val recognizer: SpeechRecognizer = koinInject()
    val repo: ProgressRepository = koinInject()
    val navUseCase: NavigationUseCase = koinInject()
    val contentRepo: ContentRepository = koinInject()
    val scope = rememberCoroutineScope()

    val vm: GameViewModel = remember(levelId) {
        GameViewModel(levelId, getLevels, completeGame, unlockNext, validate, recognizer, tts, repo)
    }
    val state by vm.state.collectAsState()

    if (state.isLoading) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }

    val level = state.level ?: run {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Box(Modifier.align(Alignment.TopCenter).padding(16.dp)) {
                TutorButton(
                    onPressStart = { tts.speak(state.strings.tutorHold) },
                    onUnlocked = { tts.stop(); onOpenSettings() }
                )
            }
            Text(
                text = state.strings.allLevelsCompleted,
                fontSize = 28.sp,
                color = AppColors.FeedbackCorrect,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(24.dp)
            )
        }
        return
    }

    // Forward is enabled when:
    // 1. The exercise was just completed in this session, OR
    // 2. This level was already completed in a previous session (reviewing)
    val alreadyUnlocked = remember(levelId) { navUseCase.canGoForward(levelId, 1) }
    val forwardEnabled = state.currentStep == GameStep.COMPLETED || alreadyUnlocked

    BaseExerciseScreen(
        onMicClick = {
            if (state.currentStep == GameStep.REPEAT) {
                if (state.isListening) vm.stopListening()
                else vm.startListening(level.word)
            }
        },
        onListenClick = {
            // No se puede escuchar y hablar a la vez: con el microfono abierto iOS deja la salida
            // en el auricular y el TTS parece mudo, y el reconocedor se escucharia a si mismo.
            if (state.isListening) vm.stopListening()
            if (state.currentStep == GameStep.AUDIO_PAIR) {
                tts.speakSyllable(level.syllables.first().text)
            } else {
                tts.speak(level.word.lowercase())
            }
        },
        onBackClick = onBackNavigate,
        onForwardClick = {
            // Solo al completar recién el nivel (no al revisar uno ya hecho): registra el intento
            // del ejercicio de backend de este nivel (progreso → backend). No-op si no está cacheado.
            if (state.currentStep == GameStep.COMPLETED) {
                scope.launch { runCatching { contentRepo.submitLevelCompleted(levelId) } }
            }
            val (nextLevel, _) = navUseCase.goForward(levelId, 1)
            onCompleted(nextLevel)
        },
        forwardEnabled = forwardEnabled,
        tutorButton = {
            TutorButton(
                onPressStart = {
                    if (state.isListening) vm.stopListening()
                    tts.speak(state.strings.tutorHold)
                },
                onUnlocked = { tts.stop(); onOpenSettings() }
            )
        }
    ) {
        when (state.currentStep) {
            GameStep.DRAG_DROP -> DragDropGameScreen(
                level = level,
                availableSyllables = state.availableSyllables,
                arrangedSyllables = state.arrangedSyllables,
                feedback = state.feedback,
                onSyllableMoved = { syllable -> vm.onSyllableMoved(syllable) },
                onResult = { correct -> vm.onDragDropCompleted(correct) }
            )
            GameStep.ORDER -> OrderGameScreen(
                level = level,
                feedback = state.feedback,
                strings = state.strings,
                onResult = { correct -> vm.onOrderCompleted(correct) }
            )
            GameStep.SELECTION -> SelectionGameScreen(
                level = level,
                feedback = state.feedback,
                strings = state.strings,
                onResult = { correct -> vm.onSelectionCompleted(correct) }
            )
            GameStep.LINK -> LinkGameScreen(
                level = level,
                feedback = state.feedback,
                strings = state.strings,
                onResult = { correct -> vm.onLinkCompleted(correct) }
            )
            GameStep.IMAGE_LINK -> ImageLinkGameScreen(
                level = level,
                feedback = state.feedback,
                strings = state.strings,
                onResult = { correct -> vm.onImageLinkCompleted(correct) }
            )
            GameStep.AUDIO_PAIR -> AudioPairGameScreen(
                level = level,
                feedback = state.feedback,
                strings = state.strings,
                onCompleted = { vm.onAudioPairCompleted() }
            )
            GameStep.REPEAT -> RepeatGameScreen(
                level = level,
                isListening = state.isListening,
                feedback = state.feedback,
                strings = state.strings,
                onStopListening = { vm.stopListening() },
                onStartListening = { vm.startListening(level.word) }
            )
            GameStep.COMPLETED -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = state.strings.levelCompleted,
                        fontSize = 32.sp,
                        color = AppColors.FeedbackCorrect,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(24.dp)
                    )
                }
            }
        }
    }
}
