package io.github.umedzhan.devtools.core

/** Foydalanuvchiga ko'rsatiladigan xatolar. Matni UI qatlamida tarjima qilinadi. */
enum class Err {
    EMPTY_PASSWORD, WRONG_PASSWORD, BAD_FORMAT, BAD_KEY, BAD_IV, DECRYPT_FAILED, TOO_LONG, NO_CHARSET,
    BAD_BASE64, BAD_HEX, BAD_URL_ENCODING, NOT_TEXT, BAD_JSON, BAD_YAML, BAD_CSV, CSV_NEEDS_ARRAY, BAD_NUMBER, BAD_DATE, BAD_COLOR,
    BAD_REGEX, REGEX_TIMEOUT, BAD_JWT, JWT_ALG, BAD_CRON, CRON_NEVER, BAD_URL, BAD_CIDR, TOO_LARGE,
    UNKNOWN_VARIABLE, BAD_HEADER, FILE_UNREADABLE, BAD_CURL, CURL_FILE, BAD_POSTMAN, NETWORK, UNKNOWN_HOST, TIMEOUT, TLS,
}

class ToolError(val code: Err, val detail: String? = null, cause: Throwable? = null) :
    Exception("$code${detail?.let { ": $it" } ?: ""}", cause)

fun fail(code: Err, detail: String? = null, cause: Throwable? = null): Nothing = throw ToolError(code, detail, cause)
