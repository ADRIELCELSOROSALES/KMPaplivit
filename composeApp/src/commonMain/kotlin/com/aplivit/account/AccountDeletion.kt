package com.aplivit.account

import com.aplivit.auth.SessionManager
import com.aplivit.auth.TokenStore
import com.aplivit.core.port.ConnectivityChecker
import com.aplivit.infrastructure.remote.AccountApi
import com.russhwolf.settings.Settings
import io.ktor.client.plugins.ResponseException
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext

enum class DeletionResult { SUCCESS, NO_CONNECTION, SERVER_ERROR }

/** Borrado de cuenta (App Store Review Guideline 5.1.1(v)) y reinicio de datos locales. */
class AccountDeletion(
    private val accountApi: AccountApi,
    private val connectivity: ConnectivityChecker,
    private val settings: Settings,
    private val accountState: AccountState,
    private val session: SessionManager,
    private val tokenStore: TokenStore
) {

    /**
     * Primero el servidor y, solo si confirma, todo lo local. Ante cualquier fallo no se borra
     * nada en el teléfono.
     */
    suspend fun deleteAccount(): DeletionResult {
        if (!connectivity.isConnected()) return DeletionResult.NO_CONNECTION

        return try {
            // El token se renueva ANTES de borrar: si en el medio cambió el jugador de Game Center,
            // el login nuevo es de otra persona y su cuenta no se toca.
            val owner = tokenStore.studentId()
            if (!session.isSignedIn() && !session.signIn()) return DeletionResult.SERVER_ERROR
            if (owner != null && tokenStore.studentId() != owner) return DeletionResult.SERVER_ERROR
            deleteOnServerThenLocally()
            DeletionResult.SUCCESS
        } catch (e: ResponseException) {
            DeletionResult.SERVER_ERROR
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            DeletionResult.NO_CONNECTION
        }
    }

    // No cancelable: salir de la pantalla a mitad de camino no puede dejar la cuenta borrada en
    // el servidor y viva en el teléfono.
    private suspend fun deleteOnServerThenLocally() = withContext(NonCancellable) {
        accountState.deleting = true
        try {
            accountApi.deleteMyAccount()
            resetLocalData()
            accountState.markDeleted()
        } finally {
            accountState.deleting = false
        }
    }

    /** El ▶ de "cuenta eliminada": vuelve a limpiar por si algo en vuelo escribió, y habilita el login. */
    fun startOver() {
        resetLocalData()
        accountState.acknowledge()
    }

    /**
     * Deja el dispositivo como recién instalado: sesión, id de alumno, progreso, idioma, caché,
     * intentos pendientes y estadísticas. Todo vive en el mismo [Settings].
     */
    fun resetLocalData() = settings.clear()
}
