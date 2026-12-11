package com.aplivit.infrastructure.remote

import com.aplivit.config.apiBaseUrl
import io.ktor.client.HttpClient
import io.ktor.client.request.delete

class AccountApi(private val client: HttpClient) {

    /** Borra en el servidor la cuenta del alumno dueño del token. Lanza si no responde 2xx. */
    suspend fun deleteMyAccount() {
        client.delete("$apiBaseUrl/api/me")
    }
}
