package com.aplivit

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.window.ComposeUIViewController
import com.aplivit.di.appModule
import org.koin.core.context.startKoin

private var koinStarted = false

fun MainViewController() = run {
    if (!koinStarted) {
        koinStarted = true
        startKoin {
            modules(appModule)
        }
    }
    ComposeUIViewController {
        // ContentView.swift usa ignoresSafeArea(): sin este padding la UI se monta sobre el
        // reloj/batería y el home indicator. El fondo cubre las franjas del safe area.
        Box(Modifier.fillMaxSize().background(Color(0xFFFDFCFA)).safeDrawingPadding()) {
            App()
        }
    }
}
