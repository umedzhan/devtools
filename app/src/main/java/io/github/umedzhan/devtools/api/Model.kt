package io.github.umedzhan.devtools.api

import kotlinx.serialization.Serializable
import java.util.UUID

fun newId(): String = UUID.randomUUID().toString()

@Serializable data class Pair(val key: String = "", val value: String = "", val enabled: Boolean = true)

/** [file] bo'lsa [value] fayl URI'si, [fileName] ko'rinadigan nomi. */
@Serializable data class FormPart(val key: String = "", val value: String = "", val enabled: Boolean = true, val file: Boolean = false, val fileName: String = "")

@Serializable enum class BodyType { NONE, JSON, TEXT, FORM, MULTIPART }
@Serializable enum class AuthType { NONE, BEARER, BASIC, API_KEY }

/** BEARER: [secret] token. BASIC: [name] va [secret]. API_KEY: [name] sarlavha yoki parametr nomi. */
@Serializable data class Auth(val type: AuthType = AuthType.NONE, val name: String = "", val secret: String = "", val inQuery: Boolean = false)

@Serializable data class ApiRequest(
    val id: String = newId(),
    val name: String = "",
    val method: String = "GET",
    val url: String = "",
    val params: List<Pair> = emptyList(),
    val headers: List<Pair> = emptyList(),
    val bodyType: BodyType = BodyType.NONE,
    val body: String = "",
    val form: List<FormPart> = emptyList(),
    val auth: Auth = Auth(),
) {
    val allowsBody: Boolean get() = method != "GET" && method != "HEAD"

    companion object { val METHODS = listOf("GET", "POST", "PUT", "PATCH", "DELETE", "HEAD", "OPTIONS") }
}

@Serializable data class RequestCollection(val id: String = newId(), val name: String, val requests: List<ApiRequest> = emptyList())
@Serializable data class HistoryItem(val id: String = newId(), val time: Long, val request: ApiRequest, val status: Int? = null, val millis: Long = 0)
@Serializable data class Environment(val id: String = newId(), val name: String, val variables: List<Pair> = emptyList())

@Serializable data class ApiData(
    val collections: List<RequestCollection> = emptyList(),
    val history: List<HistoryItem> = emptyList(),
    val environments: List<Environment> = emptyList(),
    val activeEnvironment: String? = null,
    val draft: ApiRequest = ApiRequest(),
) {
    val variables: Map<String, String> get() =
        environments.firstOrNull { it.id == activeEnvironment }?.variables.orEmpty().filter { it.enabled && it.key.isNotBlank() }.associate { it.key.trim() to it.value }
}

private val variable = Regex("\\{\\{\\s*([^{}]+?)\\s*\\}\\}")

/** Topilmagan o'zgaruvchi o'z holicha qoladi. */
fun String.substitute(vars: Map<String, String>): String = variable.replace(this) { vars[it.groupValues[1]] ?: it.value }
fun String.unresolved(): String? = variable.find(this)?.groupValues?.get(1)

fun ApiRequest.resolve(vars: Map<String, String>): ApiRequest = copy(
    url = url.substitute(vars),
    params = params.map { it.copy(key = it.key.substitute(vars), value = it.value.substitute(vars)) },
    headers = headers.map { it.copy(key = it.key.substitute(vars), value = it.value.substitute(vars)) },
    body = body.substitute(vars),
    form = form.map { if (it.file) it.copy(key = it.key.substitute(vars)) else it.copy(key = it.key.substitute(vars), value = it.value.substitute(vars)) },
    auth = auth.copy(name = auth.name.substitute(vars), secret = auth.secret.substitute(vars)),
)
