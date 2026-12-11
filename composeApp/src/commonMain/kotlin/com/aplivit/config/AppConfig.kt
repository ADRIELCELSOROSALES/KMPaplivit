package com.aplivit.config

/**
 * Configuración central de la app.
 *
 * Códigos de idioma: 1 = Español, 2 = Francés, 3 = Inglés
 */
object AppConfig {
    /** La variante online arranca en inglés; la offline, en español. */
    val defaultLanguageCode: Int get() = if (offlineOnly) 1 else 3
}
