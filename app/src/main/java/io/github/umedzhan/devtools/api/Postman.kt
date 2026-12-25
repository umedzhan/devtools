package io.github.umedzhan.devtools.api

import io.github.umedzhan.devtools.core.Err
import io.github.umedzhan.devtools.core.fail
import io.github.umedzhan.devtools.core.text.JsonTool
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/** Postman Collection v2.0/v2.1. Papkalar nomga qo'shiladi: "Users / Create". */
object Postman {
    fun import(json: String): RequestCollection {
        val root = JsonTool.parse(json).obj() ?: fail(Err.BAD_POSTMAN)
        val info = root["info"].obj()
        val items = root["item"] as? JsonArray
        if (info == null || items == null) fail(Err.BAD_POSTMAN)
        val out = mutableListOf<ApiRequest>()
        walk(items, "", root["auth"], out)
        return RequestCollection(name = info["name"].str().ifBlank { "Postman" }, requests = out)
    }

    private fun walk(items: JsonArray, prefix: String, auth: JsonElement?, out: MutableList<ApiRequest>) {
        for (e in items) {
            val o = e.obj() ?: continue
            val name = prefix + o["name"].str()
            val own = o["auth"].obj() ?: auth
            (o["item"] as? JsonArray)?.let { walk(it, "$name / ", own, out) }
            when (val r = o["request"]) {
                is JsonObject -> out += request(name, r, own)
                is JsonPrimitive -> out += ApiRequest(name = name, url = r.str())
                else -> Unit
            }
        }
    }

    private fun request(name: String, r: JsonObject, inherited: JsonElement?): ApiRequest {
        val url = r["url"]
        val raw = if (url is JsonObject) url["raw"].str() else url.str()
        val query = (url.obj()?.get("query") as? JsonArray).pairs()
        val body = r["body"].obj()
        val language = body?.get("options").obj()?.get("raw").obj()?.get("language").str()
        val text = body?.get("raw").str()
        val headers = (r["header"] as? JsonArray).pairs()
        val json = language == "json" || headers.any { it.key.equals("Content-Type", true) && "json" in it.value } || (language.isEmpty() && text.trimStart().startsWith("{"))
        val base = ApiRequest(
            name = name, method = r["method"].str().uppercase().takeIf { it in ApiRequest.METHODS } ?: "GET",
            url = if (query.isEmpty()) raw else raw.substringBefore('?'), params = query, headers = headers, auth = auth((r["auth"].obj() ?: inherited).obj()),
        )
        return when (body?.get("mode").str()) {
            "raw" -> base.copy(bodyType = if (json) BodyType.JSON else BodyType.TEXT, body = text)
            "urlencoded" -> base.copy(bodyType = BodyType.FORM, form = (body?.get("urlencoded") as? JsonArray).pairs().map { FormPart(it.key, it.value, it.enabled) })
            "formdata" -> base.copy(bodyType = BodyType.MULTIPART, form = (body?.get("formdata") as? JsonArray).orEmpty().mapNotNull { it.obj() }.map {
                // Fayl yo'li boshqa kompyuterniki: foydalanuvchi faylni qayta tanlaydi
                if (it["type"].str() == "file") FormPart(it["key"].str(), "", it.on(), file = true) else FormPart(it["key"].str(), it["value"].str(), it.on())
            })
            "graphql" -> base.copy(bodyType = BodyType.JSON, body = body?.get("graphql").obj()?.let { g ->
                JsonObject(mapOf("query" to JsonPrimitive(g["query"].str()), "variables" to (runCatching { JsonTool.parse(g["variables"].str()) }.getOrDefault(JsonObject(emptyMap()))))).toString()
            }.orEmpty())
            else -> base
        }
    }

    private fun auth(o: JsonObject?): Auth {
        val type = o?.get("type").str()
        // v2.1 da ro'yxat, v2.0 da obyekt
        val v: Map<String, String> = when (val a = o?.get(type)) {
            is JsonArray -> a.mapNotNull { it.obj() }.associate { it["key"].str() to it["value"].str() }
            is JsonObject -> a.mapValues { it.value.str() }
            else -> emptyMap()
        }
        return when (type) {
            "bearer" -> Auth(AuthType.BEARER, secret = v["token"].orEmpty())
            "basic" -> Auth(AuthType.BASIC, v["username"].orEmpty(), v["password"].orEmpty())
            "apikey" -> Auth(AuthType.API_KEY, v["key"].orEmpty(), v["value"].orEmpty(), v["in"] == "query")
            else -> Auth()
        }
    }

    private fun JsonArray?.pairs() = orEmpty().mapNotNull { it.obj() }.map { Pair(it["key"].str(), it["value"].str(), it.on()) }
    private fun JsonObject.on() = this["disabled"].str() != "true"
    private fun JsonElement?.obj() = this as? JsonObject
    private fun JsonElement?.str() = if (this is JsonPrimitive && this !is JsonNull) content else ""
}
