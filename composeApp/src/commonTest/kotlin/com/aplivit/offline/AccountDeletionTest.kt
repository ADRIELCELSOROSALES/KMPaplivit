package com.aplivit.offline

import com.aplivit.account.AccountDeletion
import com.aplivit.account.AccountState
import com.aplivit.account.DeletionResult
import com.aplivit.auth.PlatformGameSignIn
import com.aplivit.auth.PlatformSignInResult
import com.aplivit.auth.SessionManager
import com.aplivit.auth.TokenStore
import com.aplivit.core.port.ConnectivityChecker
import com.aplivit.infrastructure.remote.AccountApi
import com.aplivit.infrastructure.remote.AuthApi
import com.aplivit.infrastructure.remote.createApiHttpClient
import com.russhwolf.settings.MapSettings
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AccountDeletionTest {

    private val localKeys = listOf(
        "auth.jwt.v1", "auth.jwt.student.v1", "auth.account.last.v1", "es_current_level",
        "en_completed_levels", "selected_language", "offline.content.v1",
        "offline.attempt-queue.v1", "usage_total_seconds", "is_first_launch"
    )

    private fun filledSettings() = MapSettings().apply { localKeys.forEach { putString(it, "x") } }

    private fun session(
        settings: MapSettings,
        state: AccountState,
        engine: MockEngine,
        onNativeSignIn: () -> PlatformSignInResult? = { null }
    ) = SessionManager(
        authApi = AuthApi(createApiHttpClient(engine, tokenProvider = { null })),
        tokenStore = TokenStore(settings),
        platformSignIn = object : PlatformGameSignIn {
            override suspend fun signIn() = onNativeSignIn()
        },
        accountState = state
    )

    private fun deletion(
        settings: MapSettings,
        engine: MockEngine,
        connected: Boolean = true,
        state: AccountState = AccountState(settings),
        session: SessionManager = session(settings, state, engine)
    ) = AccountDeletion(
        accountApi = AccountApi(createApiHttpClient(engine, tokenProvider = { "jwt" })),
        connectivity = object : ConnectivityChecker {
            override fun isConnected() = connected
        },
        settings = settings,
        accountState = state,
        session = session,
        tokenStore = TokenStore(settings)
    )

    private fun engine(status: HttpStatusCode) = MockEngine { respond("", status) }

    @Test
    fun exito_llamaAlServidorYBorraTodoLoLocal() = runTest {
        val settings = filledSettings()
        val engine = engine(HttpStatusCode.NoContent)

        assertEquals(DeletionResult.SUCCESS, deletion(settings, engine).deleteAccount())

        val request = engine.requestHistory.single()
        assertEquals(HttpMethod.Delete, request.method)
        assertEquals("/api/me", request.url.encodedPath)
        assertEquals(setOf("account.deleted.v1"), settings.keys)
        assertTrue(AccountState(settings).deleted.value)
    }

    @Test
    fun sinRed_noLlamaNiBorraNada() = runTest {
        val settings = filledSettings()
        val engine = engine(HttpStatusCode.NoContent)

        val result = deletion(settings, engine, connected = false).deleteAccount()

        assertEquals(DeletionResult.NO_CONNECTION, result)
        assertTrue(engine.requestHistory.isEmpty())
        assertEquals(localKeys.toSet(), settings.keys)
    }

    @Test
    fun fallaDeRedEnElPedido_noBorraNada() = runTest {
        val settings = filledSettings()
        val engine = MockEngine { throw RuntimeException("sin red") }

        assertEquals(DeletionResult.NO_CONNECTION, deletion(settings, engine).deleteAccount())
        assertEquals(localKeys.toSet(), settings.keys)
    }

    @Test
    fun errorDelServidor_noBorraNada() = runTest {
        for (status in listOf(HttpStatusCode.InternalServerError, HttpStatusCode.NotFound)) {
            val settings = filledSettings()

            val result = deletion(settings, engine(status)).deleteAccount()

            assertEquals(DeletionResult.SERVER_ERROR, result)
            assertEquals(localKeys.toSet(), settings.keys)
        }
    }

    @Test
    fun reset_borraTodoSinTocarLaRed() {
        val settings = filledSettings()
        val engine = engine(HttpStatusCode.NoContent)

        deletion(settings, engine).resetLocalData()

        assertTrue(settings.keys.isEmpty())
        assertTrue(engine.requestHistory.isEmpty())
    }

    @Test
    fun cuentaBorrada_noHayLoginHastaElPlay() = runTest {
        val settings = MapSettings()
        val state = AccountState(settings)
        var nativeSignIns = 0
        val session = session(settings, state, engine(HttpStatusCode.NotFound)) { nativeSignIns++; null }

        state.markDeleted()
        assertFalse(session.signIn())
        assertEquals(0, nativeSignIns)

        deletion(settings, engine(HttpStatusCode.NoContent), state = state, session = session).startOver()
        session.signIn()
        assertEquals(1, nativeSignIns)
        assertTrue(settings.keys.isEmpty())
    }

    @Test
    fun loginEnVueloDuranteElBorrado_noGuardaToken() = runTest {
        val settings = MapSettings()
        val state = AccountState(settings)
        val login = MockEngine {
            respond(
                """{"token":"nuevo","expiresAtUtc":"2030-01-01T00:00:00Z"}""",
                headers = headersOf(HttpHeaders.ContentType, "application/json")
            )
        }
        // El borrado arranca mientras el login nativo está en curso.
        val session = session(settings, state, login) {
            state.deleting = true
            PlatformSignInResult.PlayGames("codigo")
        }

        assertFalse(session.signIn())
        assertTrue(settings.keys.isEmpty())
    }

    @Test
    fun tokenVencidoYOtroJugador_noBorraLaCuentaAjena() = runTest {
        // exp = 1 (vencido), sub = "alumno-a".
        val expired = "x.eyJleHAiOjEsInN1YiI6ImFsdW1uby1hIn0.x"
        // sub = "alumno-b".
        val otherPlayer = "x.eyJzdWIiOiJhbHVtbm8tYiJ9.x"
        val settings = MapSettings()
        TokenStore(settings).save(expired, null)
        val state = AccountState(settings)
        val login = MockEngine {
            respond(
                """{"token":"$otherPlayer","expiresAtUtc":"2030-01-01T00:00:00Z"}""",
                headers = headersOf(HttpHeaders.ContentType, "application/json")
            )
        }
        val session = session(settings, state, login) { PlatformSignInResult.PlayGames("codigo") }
        val server = engine(HttpStatusCode.NoContent)

        val result = deletion(settings, server, state = state, session = session).deleteAccount()

        assertEquals(DeletionResult.SERVER_ERROR, result)
        assertTrue(server.requestHistory.isEmpty())
    }
}
