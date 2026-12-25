package io.github.umedzhan.devtools.ui.components

import android.content.res.Resources
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.produceState
import androidx.compose.ui.res.stringResource
import io.github.umedzhan.devtools.R
import io.github.umedzhan.devtools.core.Err
import io.github.umedzhan.devtools.core.ToolError
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

sealed interface Outcome<out T> {
    data object Idle : Outcome<Nothing>
    data object Busy : Outcome<Nothing>
    data class Ok<T>(val value: T) : Outcome<T>
    data class Failed(val error: ToolError) : Outcome<Nothing>
}

val <T> Outcome<T>.value: T? get() = (this as? Outcome.Ok)?.value
val Outcome<*>.error: ToolError? get() = (this as? Outcome.Failed)?.error

/** [block] null qaytarsa, ko'rsatadigan natija hali yo'q. */
fun <T : Any> attempt(block: () -> T?): Outcome<T> = try {
    block()?.let { Outcome.Ok(it) } ?: Outcome.Idle
} catch (e: ToolError) {
    Outcome.Failed(e)
} catch (e: StackOverflowError) {
    Outcome.Failed(ToolError(Err.TOO_LARGE, null, e))
} catch (e: OutOfMemoryError) {
    Outcome.Failed(ToolError(Err.TOO_LARGE, null, e))
}

/** Yozish davomida natijani fon oqimida yangilab turadi. */
@Composable
fun <T : Any> compute(vararg keys: Any?, block: () -> T?): Outcome<T> {
    val state: State<Outcome<T>> = produceState<Outcome<T>>(Outcome.Idle, *keys) {
        delay(120)
        value = withContext(Dispatchers.Default) { attempt(block) }
    }
    return state.value
}

private fun Err.text(): Int = when (this) {
    Err.EMPTY_PASSWORD -> R.string.e_empty_password
    Err.WRONG_PASSWORD -> R.string.e_wrong_password
    Err.BAD_FORMAT -> R.string.e_bad_format
    Err.BAD_KEY -> R.string.e_bad_key
    Err.BAD_IV -> R.string.e_bad_iv
    Err.DECRYPT_FAILED -> R.string.e_decrypt_failed
    Err.TOO_LONG -> R.string.e_too_long
    Err.NO_CHARSET -> R.string.e_no_charset
    Err.BAD_BASE64 -> R.string.e_bad_base64
    Err.BAD_HEX -> R.string.e_bad_hex
    Err.BAD_URL_ENCODING -> R.string.e_bad_url_encoding
    Err.NOT_TEXT -> R.string.e_not_text
    Err.BAD_JSON -> R.string.e_bad_json
    Err.BAD_YAML -> R.string.e_bad_yaml
    Err.BAD_CSV -> R.string.e_bad_csv
    Err.CSV_NEEDS_ARRAY -> R.string.e_csv_needs_array
    Err.BAD_NUMBER -> R.string.e_bad_number
    Err.BAD_DATE -> R.string.e_bad_date
    Err.BAD_COLOR -> R.string.e_bad_color
    Err.BAD_REGEX -> R.string.e_bad_regex
    Err.REGEX_TIMEOUT -> R.string.e_regex_timeout
    Err.BAD_JWT -> R.string.e_bad_jwt
    Err.JWT_ALG -> R.string.e_jwt_alg
    Err.BAD_CRON -> R.string.e_bad_cron
    Err.CRON_NEVER -> R.string.e_cron_never
    Err.BAD_URL -> R.string.e_bad_url
    Err.BAD_CIDR -> R.string.e_bad_cidr
    Err.TOO_LARGE -> R.string.e_too_large
    Err.UNKNOWN_VARIABLE -> R.string.e_unknown_variable
    Err.BAD_HEADER -> R.string.e_bad_header
    Err.FILE_UNREADABLE -> R.string.e_file_unreadable
    Err.BAD_CURL -> R.string.e_bad_curl
    Err.CURL_FILE -> R.string.e_curl_file
    Err.BAD_POSTMAN -> R.string.e_bad_postman
    Err.NETWORK -> R.string.e_network
    Err.UNKNOWN_HOST -> R.string.e_unknown_host
    Err.TIMEOUT -> R.string.e_timeout
    Err.TLS -> R.string.e_tls
}

@Composable
fun ToolError.text(): String = stringResource(code.text(), detail.orEmpty()).trim()
fun ToolError.text(res: Resources): String = res.getString(code.text(), detail.orEmpty()).trim()
