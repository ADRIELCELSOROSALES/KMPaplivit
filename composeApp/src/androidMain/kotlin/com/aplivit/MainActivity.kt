package com.aplivit

import android.Manifest
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.aplivit.core.port.SpeechSynthesizer
import com.aplivit.core.port.UsageTracker
import com.aplivit.di.appModule
import com.google.android.gms.games.PlayGamesSdk
import org.koin.android.ext.koin.androidContext
import org.koin.core.context.startKoin
import org.koin.java.KoinJavaComponent.getKoin

class MainActivity : ComponentActivity() {

    private var pendingMicPermissionCallback: ((Boolean) -> Unit)? = null

    private val micPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        pendingMicPermissionCallback?.invoke(isGranted)
        pendingMicPermissionCallback = null
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        AppContext.context = applicationContext
        AppContext.activity = this
        AppContext.requestMicPermission = { onResult ->
            pendingMicPermissionCallback = onResult
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }

        // Play Games v2: inicia el SDK y dispara el sign-in automático silencioso contra la cuenta
        // de Google del dispositivo. Requiere el meta-data APP_ID en el AndroidManifest. Blindado:
        // si el APP_ID aún es placeholder o falla la init, la app arranca igual y cae al fallback.
        runCatching { PlayGamesSdk.initialize(this) }

        startKoin {
            androidContext(this@MainActivity)
            modules(appModule)
        }
        setContent {
            // enableEdgeToEdge() dibuja bajo las barras del sistema: sin este padding la UI se
            // monta sobre el reloj y la navegación. El fondo cubre las franjas.
            Box(Modifier.fillMaxSize().background(Color(0xFFFDFCFA)).safeDrawingPadding()) {
                App()
            }
        }
    }

    override fun onResume() {
        super.onResume()
        getKoin().get<UsageTracker>().startSession()
    }

    override fun onPause() {
        super.onPause()
        getKoin().get<UsageTracker>().endSession()
    }

    override fun onDestroy() {
        super.onDestroy()
        if (isFinishing) {
            getKoin().get<SpeechSynthesizer>().release()
        }
    }
}
