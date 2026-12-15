package io.github.snehalmodi.freeview.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException

/** An error with a message that can be shown to the person using the app. */
class ApiException(message: String, val badKey: Boolean = false, val unreachable: Boolean = false) : Exception(message)

/** For OMDb and TVmaze, whose field names are used exactly as they are. */
val PlainJson = Json {
    ignoreUnknownKeys = true
    coerceInputValues = true
    explicitNulls = false
}

/** Fetches and reads JSON from [url]. [service] is the name used in error messages. */
suspend inline fun <reified T> OkHttpClient.getJson(service: String, url: HttpUrl): T {
    val body = getText(service, url)
    return try {
        PlainJson.decodeFromString<T>(body)
    } catch (e: SerializationException) {
        throw ApiException("$service sent an answer the app could not read.")
    }
}

suspend fun OkHttpClient.getText(service: String, url: HttpUrl): String = withContext(Dispatchers.IO) {
    try {
        newCall(Request.Builder().url(url).build()).execute().use { response ->
            when {
                response.isSuccessful -> response.body.string()
                response.code == 401 -> throw ApiException("$service did not accept the key, or its daily limit is used up.")
                response.code == 404 -> throw ApiException("$service has no page for this title.")
                response.code == 429 -> throw ApiException("Too many requests. Wait a few seconds and try again.")
                else -> throw ApiException("$service is not working right now (error ${response.code}). Try again later.")
            }
        }
    } catch (e: IOException) {
        throw ApiException("Could not reach $service. Check your internet and try again.", unreachable = true)
    }
}
