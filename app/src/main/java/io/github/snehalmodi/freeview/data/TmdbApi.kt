package io.github.snehalmodi.freeview.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.util.Locale

class TmdbApi(
    private val baseUrls: List<String>,
    private val key: () -> String,
    private val client: OkHttpClient,
    private val region: String = Locale.getDefault().country.ifEmpty { "IN" },
) {
    val regionName: String = Locale.Builder().setRegion(region).build().displayCountry

    suspend fun trending(): Page = get("trending/all/week")
    suspend fun popular(type: String): Page = get("$type/popular", "region" to region)
    suspend fun topRated(type: String): Page = get("$type/top_rated")

    suspend fun madeInRegion(type: String): Page =
        get("discover/$type", "with_origin_country" to region, "sort_by" to "popularity.desc")

    suspend fun genres(type: String): List<Genre> = get<GenreList>("genre/$type/list").genres

    suspend fun byGenre(type: String, genreId: Int, page: Int): Page = get(
        "discover/$type",
        "with_genres" to "$genreId",
        "sort_by" to "popularity.desc",
        "include_adult" to "false",
        "page" to "$page",
    )

    /** TMDB's combined search also returns people, which this app does not show. */
    suspend fun search(query: String, page: Int): Page {
        val found = get<Page>("search/multi", "query" to query, "include_adult" to "false", "page" to "$page")
        return found.copy(results = found.results.filter { it.mediaType == MOVIE || it.mediaType == TV })
    }

    suspend fun details(type: String, id: Int): Details = get(
        "$type/$id",
        "append_to_response" to "credits,videos,recommendations,external_ids,watch/providers",
        // Without this, Indian films with no English trailer would show none at all.
        "include_video_language" to "en,hi,gu,ta,te,ml,kn,mr,bn,pa,null",
    )

    suspend fun season(seriesId: Int, number: Int): SeasonDetails = get("tv/$seriesId/season/$number")

    /** The providers for the phone's country. */
    fun providersFor(details: Details): CountryProviders? = details.watchProviders.results[region]

    private suspend inline fun <reified T> get(path: String, vararg params: Pair<String, String>): T {
        val body = fetch(path, params.toList())
        return try {
            AppJson.decodeFromString<T>(body)
        } catch (e: SerializationException) {
            throw ApiException("TMDB sent an answer the app could not read.")
        }
    }

    private suspend fun fetch(path: String, params: List<Pair<String, String>>): String = withContext(Dispatchers.IO) {
        if (key().isEmpty()) throw ApiException("This needs a TMDB key.", badKey = true)
        // Some networks fail to reach TMDB's first address, so its second one is tried too.
        for (base in baseUrls) {
            try {
                return@withContext fetchFrom(base, path, params)
            } catch (e: IOException) {
                continue
            }
        }
        throw ApiException(
            "Could not reach TMDB. Check your internet, or try another network. Some Indian networks block TMDB. Search still works without it.",
            unreachable = true,
        )
    }

    private fun fetchFrom(base: String, path: String, params: List<Pair<String, String>>): String {
        val url = base.toHttpUrl().newBuilder().addPathSegments(path)
        params.forEach { (name, value) -> url.addQueryParameter(name, value) }
        val request = Request.Builder()
        val key = key()
        // TMDB gives two kinds of key. The long "read access token" goes in a header, the short one in the address.
        if (key.length > 40) request.header("Authorization", "Bearer $key") else url.addQueryParameter("api_key", key)

        client.newCall(request.url(url.build()).build()).execute().use { response ->
            return when {
                response.isSuccessful -> response.body.string()
                response.code == 401 -> throw ApiException("TMDB did not accept the key. Check it and enter it again.", badKey = true)
                response.code == 404 -> throw ApiException("TMDB has no page for this title.")
                response.code == 429 -> throw ApiException("Too many requests. Wait a few seconds and try again.")
                else -> throw ApiException("TMDB is not working right now (error ${response.code}). Try again later.")
            }
        }
    }

    companion object {
        val OFFICIAL_URLS = listOf("https://api.themoviedb.org/3/", "https://api.tmdb.org/3/")
    }
}
