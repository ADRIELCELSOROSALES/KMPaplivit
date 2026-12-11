package com.aplivit.account

import com.russhwolf.settings.Settings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Marca de "cuenta recién borrada". Mientras está activa no hay login automático: si lo hubiera,
 * Game Center / Play Games crearían la cuenta de nuevo en el mismo instante en que se borró.
 * Persiste entre aperturas y solo se apaga cuando alguien toca ▶.
 */
class AccountState(private val settings: Settings) {

    private val _deleted = MutableStateFlow(settings.getBoolean(KEY_DELETED, false))
    val deleted: StateFlow<Boolean> = _deleted.asStateFlow()

    /** true mientras hay un DELETE en curso. */
    var deleting = false

    /** Ni durante el borrado ni después (hasta el ▶) puede entrar un login. */
    val blocksSignIn: Boolean get() = deleting || deleted.value

    fun markDeleted() {
        settings.putBoolean(KEY_DELETED, true)
        _deleted.value = true
    }

    fun acknowledge() {
        settings.remove(KEY_DELETED)
        _deleted.value = false
    }

    private companion object {
        const val KEY_DELETED = "account.deleted.v1"
    }
}
